package com.pg85.otg.shared.gen;

import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.config.settings.biome.UndergroundBiomeSettings;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.shared.platform.GameInternals;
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
 * {@code minecraft:overworld/ice_cave_bands}. OTG fills terrain itself, so vanilla's dimension
 * material rule never runs; this pass runs after the noise fill and before noise caves are carved,
 * as in vanilla. Only stone and deepslate are offered to the rule; a block it returns nothing for stays.
 * <p>
 * The rule is referenced by its registry key because vanilla's {@code overworld/underground} sequence
 * gates it on {@code biome_is minecraft:*}, which never matches an OTG biome. Every block counts as deep
 * inside dry rock: stone-depth floor/ceiling and steep conditions never hold, {@code water} conditions
 * always hold, and {@code above_preliminary_surface} is meaningless (zero preliminary surface outside
 * noise-based generators).
 */
final class BiomeMaterialRules {
    private static final BiomeMaterialRules NONE = new BiomeMaterialRules(Map.of());
    private static final int DEEP_IN_ROCK = 1024;

    private final Map<ResourceKey<Biome>, MaterialRule> rules;

    private BiomeMaterialRules(Map<ResourceKey<Biome>, MaterialRule> rules) {
        this.rules = rules;
    }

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
     * Vanilla's material rule tries the ore veins before the underground rule, so a block that a vein
     * will take when the chunk is carved is left alone.
     *
     * @param veins the veins sampled for this chunk (the same instance carving uses)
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
        MaterialRuleContext context = GameInternals.materialRuleContext(randomState, volume,
                function -> randomState.getSampler(function).bind(SamplerContext.EMPTY_UNCACHED), chunk);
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
