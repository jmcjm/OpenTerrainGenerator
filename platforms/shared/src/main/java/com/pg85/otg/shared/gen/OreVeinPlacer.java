package com.pg85.otg.shared.gen;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.OreVeinRule;
import net.minecraft.world.level.levelgen.material.rule.SequenceRule;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Places vanilla's large copper and iron ore veins into OTG terrain.
 * <p>
 * Vanilla places them through the {@link OreVeinRule}s of the dimension's material rule while it
 * builds the surface. OTG fills terrain itself and never runs that pass, so the vein rules of the
 * preset's material rule are evaluated here with the same logic: the vein density and richness
 * are sampled over the chunk (restricted to the vein's Y range), the filler gap per block, and the
 * same positional random decides between filler, ore and raw ore block.
 */
final class OreVeinPlacer {
    private static final Identifier ORE_RANDOM = Identifier.withDefaultNamespace("ore");

    private record Vein(OreVeinRule rule, int minY, int maxY) {}

    private final List<Vein> veins;
    private final int minY;
    private final int maxY;

    private OreVeinPlacer(List<Vein> veins) {
        this.veins = veins;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (Vein vein : veins) {
            min = Math.min(min, vein.minY());
            max = Math.max(max, vein.maxY());
        }
        this.minY = min;
        this.maxY = max;
    }

    /**
     * Collects the ore vein rules of a material rule sequence, in sequence order. Presets with ore
     * veins disabled have none, which yields an empty placer.
     */
    static OreVeinPlacer fromMaterialRule(MaterialRule materialRule) {
        List<Vein> veins = new ArrayList<>();
        collect(materialRule, veins);
        return new OreVeinPlacer(List.copyOf(veins));
    }

    private static void collect(MaterialRule rule, List<Vein> veins) {
        if (rule instanceof OreVeinRule oreVein) {
            veins.add(withYRange(oreVein));
        } else if (rule instanceof SequenceRule sequence) {
            for (MaterialRule child : sequence.sequence()) {
                collect(child, veins);
            }
        }
    }

    /** The vein density is negative outside its vein type's Y range, so nothing outside it has to be sampled. */
    private static Vein withYRange(OreVeinRule rule) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (OreVeinRule.VeinType type : OreVeinRule.VeinType.values()) {
            min = Math.min(min, type.minY);
            max = Math.max(max, type.maxY);
            if (type.create(rule.density(), rule.richness(), rule.fillerGap()).equals(rule)) {
                return new Vein(rule, type.minY, type.maxY);
            }
        }
        return new Vein(rule, min, max);
    }

    boolean isEmpty() {
        return this.veins.isEmpty();
    }

    int minY() {
        return this.minY;
    }

    int maxY() {
        return this.maxY;
    }

    /**
     * Samples the vein densities of one chunk column. Returns null when no vein reaches into the
     * chunk, which is the common case.
     */
    @Nullable Chunk forChunk(RandomState randomState, int minBlockX, int minBlockZ, int worldMinY, int worldMaxY) {
        List<ChunkVein> active = new ArrayList<>(this.veins.size());
        DensityBufferPool bufferPool = randomState.acquireDensityBufferPool();
        try {
            SamplerContext samplerContext = SamplerContext.builder().useBufferArena(bufferPool).enableCaches().build();
            for (Vein vein : this.veins) {
                int bottom = Math.max(vein.minY(), worldMinY);
                int top = Math.min(vein.maxY(), worldMaxY - 1);
                if (bottom > top) continue;
                DensityVolume volume = new DensityVolume(16, top - bottom + 1, 16, minBlockX, bottom, minBlockZ);
                float[] density = sample(randomState, vein.rule().density(), samplerContext, volume);
                if (!anyPositive(density)) continue;
                float[] richness = sample(randomState, vein.rule().richness(), samplerContext, volume);
                active.add(new ChunkVein(vein.rule(), volume, density, richness, randomState.getSampler(vein.rule().fillerGap())));
            }
        } finally {
            randomState.releaseDensityBufferPool(bufferPool);
        }
        return active.isEmpty() ? null : new Chunk(active, randomState.getOrCreateRandomFactory(ORE_RANDOM));
    }

    private static float[] sample(RandomState randomState, DensityFunction function, SamplerContext samplerContext, DensityVolume volume) {
        try (ScopedDensityBuffer buffer = randomState.getSampler(function).bind(samplerContext).sampleVolume(volume)) {
            float[] values = new float[volume.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = buffer.get(i);
            }
            return values;
        }
    }

    private static boolean anyPositive(float[] values) {
        for (float value : values) {
            if (value > 0.0F) return true;
        }
        return false;
    }

    private record ChunkVein(OreVeinRule rule, DensityVolume volume, float[] density, float[] richness, DensitySampler fillerGap) {}

    /** The veins of one chunk; not thread-safe, used by the thread generating that chunk. */
    static final class Chunk {
        private final List<ChunkVein> veins;
        private final PositionalRandomFactory randomFactory;

        private Chunk(List<ChunkVein> veins, PositionalRandomFactory randomFactory) {
            this.veins = veins;
            this.randomFactory = randomFactory;
        }

        /** Same decision as vanilla's OreVeinRule evaluator; the first vein that places a block wins. */
        @Nullable BlockState blockAt(int blockX, int blockY, int blockZ) {
            for (ChunkVein vein : this.veins) {
                int index = vein.volume().indexOfBlock(blockX, blockY, blockZ);
                if (index == -1) continue;
                float density = vein.density()[index];
                if (density <= 0.0F) continue;
                RandomSource random = this.randomFactory.at(blockX, blockY, blockZ);
                if (random.nextFloat() > density) continue;
                OreVeinRule rule = vein.rule();
                if (random.nextFloat() < vein.richness()[index]
                        && vein.fillerGap().sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, blockY, blockZ) < 0.0F) {
                    return random.nextFloat() < rule.rawOreChance() ? rule.rawOreBlock() : rule.oreBlock();
                }
                return rule.fillerBlock();
            }
            return null;
        }
    }
}
