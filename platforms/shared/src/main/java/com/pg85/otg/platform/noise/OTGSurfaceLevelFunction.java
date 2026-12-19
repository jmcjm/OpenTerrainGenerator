package com.pg85.otg.platform.noise;

import com.mojang.serialization.MapCodec;
import java.util.function.IntBinaryOperator;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Runtime-only density function: the surface height of OTG's terrain at a block column,
 * as given by the chunk generator. It stands in for vanilla's
 * {@code overworld/preliminary_surface_level} wherever vanilla logic (the aquifer) needs
 * the terrain height, so that logic follows OTG's terrain instead of vanilla's.
 * Never serialized.
 */
public final class OTGSurfaceLevelFunction implements DensityFunction {

    private final IntBinaryOperator surfaceLevel;
    private final Interval range;

    /**
     * @param surfaceLevel block x, block z to surface height; must be thread-safe
     * @param minY         lowest value the operator returns
     * @param maxY         highest value the operator returns
     */
    public OTGSurfaceLevelFunction(IntBinaryOperator surfaceLevel, int minY, int maxY) {
        this.surfaceLevel = surfaceLevel;
        this.range = Interval.encapsulating((float) minY, (float) maxY);
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        return new Sampler(this.surfaceLevel);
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
        return "otg:surface_level";
    }

    @Override
    public MapCodec<? extends DensityFunction> codec() {
        throw new UnsupportedOperationException("OTGSurfaceLevelFunction is runtime-only and not serializable");
    }

    private record Sampler(IntBinaryOperator surfaceLevel) implements DensitySampler {
        @Override
        public void sampleVolume(SamplerContext context, DensityBuffer outputBuffer, DensityVolume volume) {
            DensitySampler.sampleVolumeNaive(context, outputBuffer, volume, this);
        }

        @Override
        public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
            return (float) this.surfaceLevel.applyAsInt(blockX, blockZ);
        }
    }
}
