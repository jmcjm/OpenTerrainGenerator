package com.pg85.otg.shared.gen;

import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.config.settings.biome.UndergroundBiomeSettings;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The material pass for biomes with an {@code UndergroundMaterialRule}, e.g. vanilla's
 * {@code minecraft:overworld/ice_cave_bands}.
 * <p>
 * Vanilla runs its dimension material rule over the whole column fill; OTG fills terrain itself and
 * never does. This pass runs on a chunk after OTG's noise fill and before noise caves are carved, so
 * the rule shares the column fill with carving as in vanilla. Only stone and deepslate, the blocks
 * vanilla's rule decides for underground, are offered to the rule; a block for which the rule returns
 * nothing stays as it is. The biome of each block is the chunk's stored per-block biome, which is
 * what F3, {@code BiomeFilter} and the rule's own {@code biome} conditions read.
 * <p>
 * The rule is referenced directly by its registry key, so a {@code biome_is minecraft:*} condition in
 * vanilla's {@code overworld/underground} sequence, which never matches an OTG biome key, is not in
 * the way. The context is built for underground use: noise thresholds, Y and biome conditions behave
 * as in vanilla, while every block counts as deep inside dry rock: stone-depth floor/ceiling and steep
 * conditions never hold, {@code water} conditions always hold (vanilla's "no water above" sentinel), and
 * {@code above_preliminary_surface} is meaningless because the world RandomState of a non-noise-based
 * generator has a zero preliminary surface.
 */
final class BiomeMaterialRules {
    private static final BiomeMaterialRules NONE = new BiomeMaterialRules(Map.of());
    /** Stone depth handed to the rule: deep enough that floor/ceiling stone-depth conditions never hold. */
    private static final int DEEP_IN_ROCK = 1024;

    private final Map<ResourceKey<Biome>, MaterialRule> rules;

    private BiomeMaterialRules(Map<ResourceKey<Biome>, MaterialRule> rules) {
        this.rules = rules;
    }

    /**
     * Resolves the {@code UndergroundMaterialRule} of each preset biome in the material rule registry.
     * A key that is not registered is reported once and ignored.
     */
    static BiomeMaterialRules create(IBiome @Nullable [] biomes, RegistryAccess registryAccess) {
        if (biomes == null) {
            return NONE;
        }
        HolderLookup.RegistryLookup<MaterialRule> registry = registryAccess.lookupOrThrow(Registries.MATERIAL_RULE);
        Map<ResourceKey<Biome>, MaterialRule> rules = new HashMap<>();
        for (IBiome biome : biomes) {
            if (!(biome instanceof SharedBiome sharedBiome)) continue;
            UndergroundBiomeSettings settings = biome.getBiomeSettings().getUndergroundSettings();
            String ruleName = settings == null ? null : settings.getUndergroundMaterialRule();
            if (ruleName == null || ruleName.isEmpty()) continue;
            ResourceKey<Biome> biomeKey = sharedBiome.getBiomeHolder().key();
            Identifier ruleId = Identifier.tryParse(ruleName);
            MaterialRule rule = ruleId == null ? null : registry.get(ResourceKey.create(Registries.MATERIAL_RULE, ruleId))
                    .map(Holder::value).orElse(null);
            if (rule == null) {
                OTGLog.error(LogCategory.CONFIGS, "Biome {}: UndergroundMaterialRule {} is not a registered material rule, ignoring it",
                        biomeKey.identifier(), ruleName);
                continue;
            }
            rules.put(biomeKey, rule);
        }
        return rules.isEmpty() ? NONE : new BiomeMaterialRules(Map.copyOf(rules));
    }

    boolean isEmpty() {
        return this.rules.isEmpty();
    }

    /**
     * Applies the rules to the stone and deepslate of a chunk whose terrain is filled.
     *
     * Vanilla's material rule tries the ore veins before the underground rule, so a block that a vein
     * will take when the chunk is carved is left alone.
     *
     * @param possibleBiomes the biomes stored in the chunk (vanilla passes them to the terrain fill)
     * @param oreVeins the preset's ore veins, or null when they are not placed
     * @param veins    the veins sampled for this chunk (the same instance carving uses), or null when none
     *                 reaches into it
     */
    void apply(ChunkAccess chunk, RandomState randomState, Set<Holder<Biome>> possibleBiomes, @Nullable OreVeinPlacer oreVeins, OreVeinPlacer.@Nullable Chunk veins) {
        if (this.rules.isEmpty()) return;
        Map<Holder<Biome>, MaterialRule> chunkRules = new IdentityHashMap<>();
        for (Holder<Biome> biome : possibleBiomes) {
            MaterialRule rule = biome.unwrapKey().map(this.rules::get).orElse(null);
            if (rule != null) {
                chunkRules.put(biome, rule);
            }
        }
        if (chunkRules.isEmpty()) return;

        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int minY = chunk.getMinY();
        int height = chunk.getHeight();
        DensityVolume volume = new DensityVolume(16, height, 16, minX, minY, minZ);
        MaterialRuleContext context = new MaterialRuleContext(randomState.materialSystem(), randomState, volume,
                function -> randomState.getSampler(function).bind(SamplerContext.EMPTY_UNCACHED), chunk, null);
        Map<Holder<Biome>, RuleEvaluator> evaluators = new IdentityHashMap<>();
        for (Map.Entry<Holder<Biome>, MaterialRule> entry : chunkRules.entrySet()) {
            evaluators.put(entry.getKey(), entry.getValue().compile(context));
        }

        int veinMinY = oreVeins == null ? 0 : oreVeins.minY();
        int veinMaxY = oreVeins == null ? -1 : oreVeins.maxY();

        LevelChunkSection[] sections = chunk.getSections();
        boolean[] sectionHasRule = new boolean[sections.length];
        boolean any = false;
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            LevelChunkSection section = sections[sectionIndex];
            sectionHasRule[sectionIndex] = !section.hasOnlyAir() && section.getBiomes().maybeHas(chunkRules::containsKey);
            any |= sectionHasRule[sectionIndex];
        }
        if (!any) return;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) {
            int worldX = minX + x;
            for (int z = 0; z < 16; z++) {
                int worldZ = minZ + z;
                boolean columnReady = false;
                for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
                    if (!sectionHasRule[sectionIndex]) continue;
                    LevelChunkSection section = sections[sectionIndex];
                    int sectionMinY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(sectionIndex));
                    for (int y = 0; y < 16; y++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!state.is(Blocks.STONE) && !state.is(Blocks.DEEPSLATE)) continue;
                        int worldY = sectionMinY + y;
                        RuleEvaluator evaluator = evaluators.get(chunk.getBiome(worldX, worldY, worldZ));
                        if (evaluator == null) continue;
                        if (veins != null && worldY >= veinMinY && worldY <= veinMaxY
                                && veins.blockAt(worldX, worldY, worldZ) != null) continue;
                        if (!columnReady) {
                            context.updateXZ(worldX, worldZ, 0, 0);
                            columnReady = true;
                        }
                        context.updateY(DEEP_IN_ROCK, DEEP_IN_ROCK, Integer.MIN_VALUE, worldY);
                        BlockState result = evaluator.tryApply(worldX, worldY, worldZ);
                        if (result != null && result != state) {
                            chunk.setBlockState(pos.set(worldX, worldY, worldZ), result);
                            if (!result.getFluidState().isEmpty()) {
                                chunk.markPosForPostProcessing(pos);
                            }
                        }
                    }
                }
            }
        }
    }
}
