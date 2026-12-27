package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.interfaces.IClimateSampler;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.data.worldgen.TerrainProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.op.SplineFunction;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Vanilla's overworld climate parameters, seeded from the BTE seed, for underground biome placement.
 *
 * <p>Each parameter is built like vanilla's {@code overworld/temperature}, {@code vegetation},
 * {@code continents}, {@code erosion} and {@code ridges} density functions, and {@code offset} from the last
 * three, with the noise parameters from the noise registry so data packs apply. The noises come from a
 * {@link RandomState} of its own, so the values exist independently of the world's RandomState and of modern
 * caves.</p>
 *
 * <p>Vanilla caches the shift per quart column; BTE samples quart-aligned columns only, where the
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
    private final DensitySampler offset;

    private VanillaClimateSampler(DensitySampler temperature, DensitySampler humidity, DensitySampler continentalness,
                                  DensitySampler erosion, DensitySampler weirdness, DensitySampler offset) {
        this.temperature = temperature;
        this.humidity = humidity;
        this.continentalness = continentalness;
        this.erosion = erosion;
        this.weirdness = weirdness;
        this.offset = offset;
    }

    /**
     * @param noises          the noise registry (the world RandomState's)
     * @param bteSeed         the BTE seed both underground resolvers use
     * @param legacyRandom    the dimension's {@code legacy_random_source} setting, as vanilla's RandomState takes it
     * @param verticalAnchors the world's vertical anchors (unused by these 2D functions; required by RandomState)
     */
    public static VanillaClimateSampler create(HolderGetter<NormalNoise> noises, long bteSeed, boolean legacyRandom,
                                               VerticalAnchor.Context verticalAnchors) {
        DensityFunction zero = DensityFunctions.zero();
        NoiseRouter emptyRouter = new NoiseRouter(zero, zero, zero, zero, zero, zero, zero, zero);
        RandomState randomState = new RandomState(noises, bteSeed, legacyRandom, emptyRouter, verticalAnchors);

        Holder<NormalNoise> offset = noises.getOrThrow(Noises.SHIFT);
        DensityFunction shiftX = DensityFunctions.shiftA(offset);
        DensityFunction shiftZ = DensityFunctions.shiftB(offset);
        DensityFunction continents = shifted(noises, Noises.CONTINENTALNESS, shiftX, shiftZ);
        DensityFunction erosion = shifted(noises, Noises.EROSION, shiftX, shiftZ);
        DensityFunction ridges = shifted(noises, Noises.RIDGE, shiftX, shiftZ);
        // NoiseRouterData's overworld offset without world blending (there is no old terrain to blend into here).
        DensityFunction offsetFunction = DensityFunctions.add(DensityFunctions.constant(NoiseRouterData.GLOBAL_OFFSET),
                DensityFunctions.spline(TerrainProvider.overworldOffset(new SplineFunction.Coordinate(continents),
                        new SplineFunction.Coordinate(erosion),
                        new SplineFunction.Coordinate(NoiseRouterData.peaksAndValleys(ridges)), false)));
        return new VanillaClimateSampler(
                randomState.getSampler(shifted(noises, Noises.TEMPERATURE, shiftX, shiftZ)),
                randomState.getSampler(shifted(noises, Noises.VEGETATION, shiftX, shiftZ)),
                randomState.getSampler(continents),
                randomState.getSampler(erosion),
                randomState.getSampler(ridges),
                randomState.getSampler(offsetFunction));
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

    @Override
    public double offset(int blockX, int blockZ) {
        return this.offset.sampleValue(SamplerContext.EMPTY_UNCACHED, blockX, 0, blockZ);
    }
}
