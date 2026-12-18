package com.pg85.otg.shared.biome;

import com.pg85.otg.interfaces.IClimateSampler;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Vanilla's overworld climate parameters, seeded from the OTG seed, for underground biome placement.
 *
 * <p>Each parameter is built the way vanilla's {@code minecraft:overworld/temperature},
 * {@code overworld/vegetation}, {@code overworld/continents}, {@code overworld/erosion} and
 * {@code overworld/ridges} density functions are: the noise parameters come from the noise registry
 * (so data packs and version changes apply), shifted by {@code shift_a}/{@code shift_b} of the
 * {@code minecraft:offset} noise, at an XZ scale of 0.25 and no Y dependence. The noises are instantiated
 * by a {@link RandomState} of its own, from the OTG seed with vanilla's positional scheme (a random
 * forked per noise key), so the values exist before and independently of the world's RandomState, and
 * do not depend on whether the preset uses modern caves.</p>
 *
 * <p>Vanilla caches the shift per quart column; OTG samples quart-aligned columns only, where the
 * uncached value is the same.</p>
 *
 * <p>Thread-safe: the compiled samplers are evaluated with an uncached context and keep no state.</p>
 */
public final class VanillaClimateSampler implements IClimateSampler {

    private static final double CLIMATE_XZ_SCALE = 0.25;

    private final DensitySampler temperature;
    private final DensitySampler humidity;
    private final DensitySampler continentalness;
    private final DensitySampler erosion;
    private final DensitySampler weirdness;

    private VanillaClimateSampler(DensitySampler temperature, DensitySampler humidity, DensitySampler continentalness,
                                  DensitySampler erosion, DensitySampler weirdness) {
        this.temperature = temperature;
        this.humidity = humidity;
        this.continentalness = continentalness;
        this.erosion = erosion;
        this.weirdness = weirdness;
    }

    /**
     * @param noises          the noise registry (the world RandomState's)
     * @param otgSeed         the OTG seed both underground resolvers use
     * @param legacyRandom    the dimension's {@code legacy_random_source} setting, as vanilla's RandomState takes it
     * @param verticalAnchors the world's vertical anchors (unused by these 2D functions; required by RandomState)
     */
    public static VanillaClimateSampler create(HolderGetter<NormalNoise> noises, long otgSeed, boolean legacyRandom,
                                               VerticalAnchor.Context verticalAnchors) {
        DensityFunction zero = DensityFunctions.zero();
        NoiseRouter emptyRouter = new NoiseRouter(zero, zero, zero, zero, zero, zero, zero, zero);
        RandomState randomState = new RandomState(noises, otgSeed, legacyRandom, emptyRouter, verticalAnchors);

        Holder<NormalNoise> offset = noises.getOrThrow(Noises.SHIFT);
        DensityFunction shiftX = DensityFunctions.shiftA(offset);
        DensityFunction shiftZ = DensityFunctions.shiftB(offset);
        return new VanillaClimateSampler(
                randomState.getSampler(shifted(noises, Noises.TEMPERATURE, shiftX, shiftZ)),
                randomState.getSampler(shifted(noises, Noises.VEGETATION, shiftX, shiftZ)),
                randomState.getSampler(shifted(noises, Noises.CONTINENTALNESS, shiftX, shiftZ)),
                randomState.getSampler(shifted(noises, Noises.EROSION, shiftX, shiftZ)),
                randomState.getSampler(shifted(noises, Noises.RIDGE, shiftX, shiftZ)));
    }

    private static DensityFunction shifted(HolderGetter<NormalNoise> noises, ResourceKey<NormalNoise> key,
                                           DensityFunction shiftX, DensityFunction shiftZ) {
        return DensityFunctions.shiftedNoise2d(shiftX, shiftZ, CLIMATE_XZ_SCALE, noises.getOrThrow(key));
    }

    @Override
    public double temperature(int blockX, int blockZ) {
        return this.temperature.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }

    @Override
    public double humidity(int blockX, int blockZ) {
        return this.humidity.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }

    @Override
    public double continentalness(int blockX, int blockZ) {
        return this.continentalness.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }

    @Override
    public double erosion(int blockX, int blockZ) {
        return this.erosion.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }

    @Override
    public double weirdness(int blockX, int blockZ) {
        return this.weirdness.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }
}
