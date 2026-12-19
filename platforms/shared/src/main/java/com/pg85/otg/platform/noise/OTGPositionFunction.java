package com.pg85.otg.platform.noise;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Runtime-only density function backed by plain Java code, for vanilla logic (the aquifer) that
 * takes its inputs as density functions while OTG computes them elsewhere. Never serialized.
 */
public final class OTGPositionFunction implements DensityFunction {

    /** The value at one block. Must be thread-safe and a pure function of the position. */
    @FunctionalInterface
    public interface PositionSampler {
        double sample(int blockX, int blockY, int blockZ);
    }

    private final PositionSampler sampler;
    private final Interval range;

    /**
     * @param sampler the value at a block
     * @param min     lowest value the sampler returns
     * @param max     highest value the sampler returns
     */
    public OTGPositionFunction(PositionSampler sampler, float min, float max) {
        this.sampler = sampler;
        this.range = Interval.encapsulating(min, max);
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        return new Sampler(this.sampler);
    }

    @Override
    public DensityFunction rewriteChildren(DfRewriteRule rule) {
        return this;
    }

    @Override
    public Interval range() {
        return this.range;
    }

    @Override
    public @Axes int domainAxes() {
        return ALL_AXES;
    }

    /**
     * The default name comes from {@link #codec()}, which this runtime-only function does not have; the
     * profiling rewrite of the density compiler (with Tracy attached) asks for it.
     */
    @Override
    public String getDebugName() {
        return "otg:position_function";
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("OTGPositionFunction is runtime-only and not serializable");
    }

    private record Sampler(PositionSampler sampler) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            return (float) this.sampler.sample(blockX, blockY, blockZ);
        }
    }
}
