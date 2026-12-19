package com.pg85.otg.platform.noise;

import com.mojang.serialization.MapCodec;
import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IUndergroundBiomeMap;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Runtime-only density function: returns {@code presetScale * regionMultiplier} for one cave
 * type, where the multiplier comes from the current chunk's underground biome map (bound via
 * {@link OTGChunkGenerator#CURRENT_CAVE_MAP}). Outside any region / when unbound it returns
 * {@code presetScale}, so it behaves exactly like the old constant scale. Never serialized.
 */
public final class RegionScaleFunction implements DensityFunction {

    /** Config cap on per-region cave scales (must match UndergroundBiomeSettings range max). */
    public static final double MAX_CAVE_SCALE = 8.0;

    private final int caveType;
    private final double presetScale;

    public RegionScaleFunction(int caveType, double presetScale) {
        this.caveType = caveType;
        this.presetScale = presetScale;
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        return new Sampler(this.caveType, this.presetScale);
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        return Interval.encapsulating(0.0F, (float) (this.presetScale * MAX_CAVE_SCALE));
    }

    @Override
    public @Axes int domainAxes() {
        // The region map varies on every axis; claiming fewer would let the compiler slice it.
        return ALL_AXES;
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("RegionScaleFunction is runtime-only and not serializable");
    }

    /**
     * The default debug name comes from {@link #codec()}, which this runtime-only function does not have;
     * the density compiler asks for it when profiling (Tracy) rewrites the graph.
     */
    @Override
    public String getDebugName() {
        return "otg:region_scale";
    }

    /**
     * Reads the cave map on the sampling thread, which is the thread that bound it in
     * {@code populateNoise}. Never cached across chunks: callers build a fresh
     * {@link SamplerContext} per chunk.
     */
    private record Sampler(int caveType, double presetScale) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            IUndergroundBiomeMap map = OTGChunkGenerator.CURRENT_CAVE_MAP.get();
            if (map == null) return (float) this.presetScale;
            return (float) (this.presetScale * map.caveScaleAt(blockX, blockY, blockZ, this.caveType));
        }
    }
}
