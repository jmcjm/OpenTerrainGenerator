package com.pg85.otg.gen.noise;

import com.pg85.otg.constants.Constants;
import com.pg85.otg.util.helpers.MathHelper;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Terrain-height noise pipeline: continental extra height, column center height,
 * falloff gradient and volatility-blended 3D noise. Shared by OTGChunkGenerator
 * (world gen) and the editor's BiomeHeightmapGenerator (terrain preview) so the
 * preview always matches the real generator.
 */
public record TerrainNoisePipeline(
        OctavePerlinNoiseSampler interpolationNoise,
        OctavePerlinNoiseSampler lowerNoise,
        OctavePerlinNoiseSampler upperNoise,
        OctavePerlinNoiseSampler depthNoise,
        int noiseSizeY,
        double surfaceSections,
        double cellsBelowBlockZero,
        double continentalScale,
        double continentalBias,
        double baseHeightFraction,
        double biomeHeightWeight,
        double continentalHeightWeight,
        double falloffSteepness,
        double noiseAmplitude,
        JaggednessNoise jaggednessNoise,
        ContinentalCurve continentalCurve
) {
    public TerrainNoisePipeline {
        if (continentalCurve == null) {
            continentalCurve = ContinentalCurve.Linear;
        }
    }

    // Linear continental curve.
    public TerrainNoisePipeline(
            OctavePerlinNoiseSampler interpolationNoise, OctavePerlinNoiseSampler lowerNoise,
            OctavePerlinNoiseSampler upperNoise, OctavePerlinNoiseSampler depthNoise,
            int noiseSizeY, double surfaceSections, double cellsBelowBlockZero, double continentalScale, double continentalBias,
            double baseHeightFraction, double biomeHeightWeight, double continentalHeightWeight,
            double falloffSteepness, double noiseAmplitude, JaggednessNoise jaggednessNoise
    ) {
        this(interpolationNoise, lowerNoise, upperNoise, depthNoise, noiseSizeY, surfaceSections,
                cellsBelowBlockZero, continentalScale, continentalBias, baseHeightFraction, biomeHeightWeight,
                continentalHeightWeight, falloffSteepness, noiseAmplitude, jaggednessNoise, ContinentalCurve.Linear);
    }

    // Without jaggedness noise the Jaggedness term is skipped.
    public TerrainNoisePipeline(
            OctavePerlinNoiseSampler interpolationNoise, OctavePerlinNoiseSampler lowerNoise,
            OctavePerlinNoiseSampler upperNoise, OctavePerlinNoiseSampler depthNoise,
            int noiseSizeY, double surfaceSections, double cellsBelowBlockZero, double continentalScale, double continentalBias,
            double baseHeightFraction, double biomeHeightWeight, double continentalHeightWeight,
            double falloffSteepness, double noiseAmplitude
    ) {
        this(interpolationNoise, lowerNoise, upperNoise, depthNoise, noiseSizeY, surfaceSections,
                cellsBelowBlockZero, continentalScale, continentalBias, baseHeightFraction, biomeHeightWeight,
                continentalHeightWeight, falloffSteepness, noiseAmplitude, null, ContinentalCurve.Linear);
    }

    // Vanilla Minecraft base frequency for terrain noise coordinate scaling.
    public static final double WORLD_GEN_CONSTANT = 684.412;
    private static final int INTERPOLATION_OCTAVES = 8;
    private static final int TERRAIN_OCTAVES = 16;
    /**
     * The 3D terrain noise is the legacy octave sum over 512; vanilla's base_3d_noise, the same noise, is that sum
     * over 65536. OTG's terrain density is therefore this many times vanilla's terrain density (sloped_cheese).
     */
    public static final double LEGACY_NOISE_SCALE = 128.0D;

    public record NoiseSamplers(
            OctavePerlinNoiseSampler interpolation,
            OctavePerlinNoiseSampler lower,
            OctavePerlinNoiseSampler upper,
            OctavePerlinNoiseSampler depth
    ) {}

    /**
     * Creates all 4 noise samplers in OTG's canonical order.
     * In OTGChunkGenerator.setSeed(), biomeBlocksNoiseGen follows these 4 samplers
     * and consumes the same Random. This factory must be called before biomeBlocksNoiseGen.
     */
    public static NoiseSamplers createNoiseSamplers(Random rng) {
        var interpolation = new OctavePerlinNoiseSampler(rng, IntStream.rangeClosed(-7, 0));
        var lower = new OctavePerlinNoiseSampler(rng, IntStream.rangeClosed(-15, 0));
        var upper = new OctavePerlinNoiseSampler(rng, IntStream.rangeClosed(-15, 0));
        var depth = new OctavePerlinNoiseSampler(rng, IntStream.rangeClosed(-15, 0));
        return new NoiseSamplers(interpolation, lower, upper, depth);
    }

    /**
     * Octave noise of the wanted cells of one column, normalized by its theoretical maximum (2^octaveCount - 1)
     * and clamped to [-1, 1]. Inverted amplitude pattern: later octaves contribute exponentially more.
     */
    double[] octaveColumn(
            OctavePerlinNoiseSampler sampler,
            int x, int z,
            double horizontalScale, double verticalScale,
            int octaveCount,
            boolean[] wanted
    ) {
        double[] noise = new double[this.noiseSizeY + 1];
        double[] scaledY = new double[noise.length];
        double amplitude = 1.0D;
        for (int i = 0; i < octaveCount; ++i) {
            PerlinNoiseSampler octave = sampler.getOctave(i);
            if (octave != null) {
                for (int y = 0; y < scaledY.length; y++) {
                    scaledY[y] = OctavePerlinNoiseSampler.maintainPrecision((double) y * verticalScale * amplitude);
                }
                octave.addColumn(
                        OctavePerlinNoiseSampler.maintainPrecision((double) x * horizontalScale * amplitude),
                        scaledY,
                        OctavePerlinNoiseSampler.maintainPrecision((double) z * horizontalScale * amplitude),
                        verticalScale * amplitude,
                        amplitude, wanted, noise
                );
            }
            amplitude /= 2.0D;
        }
        double theoreticalMax = Math.pow(2, octaveCount) - 1;
        for (int y = 0; y < noise.length; y++) {
            noise[y] = MathHelper.clamp(noise[y] / theoreticalMax, -1.0, 1.0);
        }
        return noise;
    }

    /**
     * Volatility-blended 3D terrain noise of one column at one fracture (horizontal/vertical noise scale). A selector
     * noise in [0, 1] picks the lower noise below VolatilityWeight1, the upper noise above VolatilityWeight2 and a mix
     * in between. The noise is [-1, 1], volatility is its amplitude per biome, noiseAmplitude scales globally.
     */
    private double[] terrainNoiseColumn(int x, int z, double horizontalScale, double verticalScale, BlendedBiomeParams params) {
        double weight1 = params.volatilityWeight1();
        double weight2 = params.volatilityWeight2();
        int size = this.noiseSizeY + 1;
        boolean[] useLower = new boolean[size];
        boolean[] useUpper = new boolean[size];
        boolean anyUpper = false;
        double[] selector = null;
        if (weight1 > 1.0D) {
            // The selector never gets there, so it need not be sampled. Most presets have weights far above 1.
            Arrays.fill(useLower, true);
        } else {
            boolean[] everywhere = new boolean[size];
            Arrays.fill(everywhere, true);
            selector = octaveColumn(this.interpolationNoise, x, z, horizontalScale / 80, verticalScale / 160, INTERPOLATION_OCTAVES, everywhere);
            for (int y = 0; y < size; y++) {
                selector[y] = MathHelper.clamp((selector[y] * 25.5 + 1.0) / 2.0, 0.0, 1.0); // 25.5 = 255/10, restores old range
                useLower[y] = selector[y] < weight1 || !(selector[y] > weight2);
                useUpper[y] = !(selector[y] < weight1);
                anyUpper |= useUpper[y];
            }
        }

        double[] lower = octaveColumn(this.lowerNoise, x, z, horizontalScale, verticalScale, TERRAIN_OCTAVES, useLower);
        double[] upper = anyUpper ? octaveColumn(this.upperNoise, x, z, horizontalScale, verticalScale, TERRAIN_OCTAVES, useUpper) : null;
        double[] noise = new double[size];
        for (int y = 0; y < size; y++) {
            double value;
            if (!useUpper[y]) {
                value = lower[y] * params.volatility1();
            } else if (!useLower[y]) {
                value = upper[y] * params.volatility2();
            } else {
                value = MathHelper.lerp(selector[y], lower[y] * params.volatility1(), upper[y] * params.volatility2());
            }
            noise[y] = value * LEGACY_NOISE_SCALE * this.noiseAmplitude;
        }
        return noise;
    }

    /** The 3D noise of a column. With several fractures around it, the noise of each is blended, not the fracture. */
    private double[] blendedTerrainNoiseColumn(int x, int z, BlendedBiomeParams params) {
        BlendedBiomeParams.FractureSample[] fractureSamples = params.fractureSamples();
        if (fractureSamples == null) {
            return terrainNoiseColumn(x, z,
                    WORLD_GEN_CONSTANT * params.horizontalFracture(), WORLD_GEN_CONSTANT * params.verticalFracture(), params);
        }
        double[] blended = new double[this.noiseSizeY + 1];
        for (BlendedBiomeParams.FractureSample sample : fractureSamples) {
            double[] noise = terrainNoiseColumn(x, z,
                    WORLD_GEN_CONSTANT * sample.horizontal(), WORLD_GEN_CONSTANT * sample.vertical(), params);
            for (int y = 0; y < blended.length; y++) {
                blended[y] += sample.weight() * noise[y];
            }
        }
        return blended;
    }

    // Continental height: large-scale vertical offset to terrain surface, then * continentalScale in centerHeight.
    public double computeExtraHeight(int x, int z, double valleyFactor, double peakFactor) {
        double sample = this.depthNoise.sample(x * 200, 10.0D, z * 200, 1.0D, 0.0D, true);
        if (this.continentalCurve == ContinentalCurve.Legacy) {
            return legacyExtraHeight(sample, valleyFactor, peakFactor);
        }
        return linearExtraHeight(sample, valleyFactor, peakFactor);
    }

    // Bias shifts the zero-crossing to control valley/peak distribution.
    // Output range: [-valleyFactor, peakFactor].
    private double linearExtraHeight(double sample, double valleyFactor, double peakFactor) {
        // Raw multi-octave sample is typically ±0.3; *3 spreads it over ~±1 so the clamps below engage.
        double noise = sample * 3.0D;
        noise += this.continentalBias;
        if (noise > 0) {
            return Math.min(noise, 1.0) * peakFactor;
        } else {
            return Math.max(noise, -1.0) * valleyFactor;
        }
    }

    /**
     * The OTG 1.12 noiseHeight curve. 1.12 offset it by MaxAverageHeight/MaxAverageDepth, which ConfigVersion 3
     * stores as PeakFactor/ValleyFactor plus one, so the factors are additive offsets here, not multipliers: with
     * ValleyFactor below 1 the lower branch can return positive values. ContinentalBias is not used.
     */
    public static double legacyExtraHeight(double sample, double valleyFactor, double peakFactor) {
        double noiseHeight = sample * 65535.0D / 8000.0D;
        if (noiseHeight < 0.0D) {
            noiseHeight = -noiseHeight * 0.3D;
        }
        noiseHeight = noiseHeight * 3.0D - 2.0D;
        if (noiseHeight < 0.0D) {
            noiseHeight /= 2.0D;
            if (noiseHeight < -1.0D) {
                noiseHeight = -1.0D;
            }
            noiseHeight -= valleyFactor - 1.0D;
            noiseHeight /= 1.4D;
            noiseHeight /= 2.0D;
        } else {
            if (noiseHeight > 1.0D) {
                noiseHeight = 1.0D;
            }
            noiseHeight += peakFactor - 1.0D;
            noiseHeight /= 8.0D;
        }
        return noiseHeight;
    }

    /** Noise cells the column formula spans, from the preset's WorldHeightScale (1 << WorldHeightScaleBits), as in OTG 1.12 and upstream. */
    public static int surfaceSections(int worldHeightScale) {
        return worldHeightScale / Constants.PIECE_Y_SIZE + 1;
    }

    /**
     * Noise cells between the bottom of the world and block 0. OTG 1.12 and upstream count the column height from
     * block 0, while 26.4's noise column starts at MinY; {@link #computeColumnHeight} adds this to stay on OTG's Y.
     */
    public static double anchorCells(int minY) {
        return -minY / (double) Constants.PIECE_Y_SIZE;
    }

    /** Column centre in noise cells from the bottom of the world (MinY); OTG's formula counts from block 0. */
    public double computeColumnHeight(float height, float extraHeight) {
        return this.cellsBelowBlockZero + this.surfaceSections * (this.baseHeightFraction + height * this.biomeHeightWeight + extraHeight * this.continentalHeightWeight);
    }

    // Ridged lift of the column center, in noise cells (8 blocks): sharp crests only where biomes ask for it.
    public double computeJaggedness(int x, int z, BlendedBiomeParams.JaggednessSample[] samples) {
        double lift = 0.0D;
        for (BlendedBiomeParams.JaggednessSample sample : samples) {
            lift += sample.amplitude() * this.jaggednessNoise.sample(x, z, sample.scale());
        }
        return lift;
    }

    // *4 when positive (below center): asymmetric — solid side steeper than air side.
    public double computeFalloff(double centerHeight, int y, double biomeVolatility) {
        double falloff = (centerHeight - y) * this.falloffSteepness / biomeVolatility;
        if (falloff > 0.0) {
            falloff *= 4.0;
        }
        return falloff;
    }

    /** Column centre in noise cells from the bottom of the world (MinY): biome height, continental extra height and jaggedness. */
    public double centerHeight(int noiseX, int noiseZ, BlendedBiomeParams params) {
        float extraHeight = (float) (computeExtraHeight(noiseX, noiseZ, params.valleyFactor(), params.peakFactor()) * this.continentalScale);
        double centerHeight = computeColumnHeight(params.height(), extraHeight);
        if (params.jaggednessSamples() != null && this.jaggednessNoise != null) {
            centerHeight += params.roughness() * computeJaggedness(noiseX, noiseZ, params.jaggednessSamples());
        }
        return centerHeight;
    }

    // *0.9+0.1 ensures biomeVolatility never reaches 0 (would divide by zero in falloff).
    private static float falloffVolatility(BlendedBiomeParams params) {
        return params.biomeVolatility() * 0.9f + 0.1f;
    }

    /** Noise cells below the column centre per unit of {@link #computeFalloff} (which is 4x steeper there). */
    public double cellsPerFalloffUnitBelowCenter(BlendedBiomeParams params) {
        return falloffVolatility(params) / (this.falloffSteepness * 4.0);
    }

    public void generateColumn(
            double[] noiseColumn,
            int noiseX, int noiseZ,
            BlendedBiomeParams params,
            double[] chc,
            boolean disableBiomeHeight
    ) {
        float biomeVolatility = falloffVolatility(params);
        double centerHeight = centerHeight(noiseX, noiseZ, params);
        // RoughnessMask: scales how far the 3D noise moves the surface from the height centre.
        double roughness = params.roughness();

        double[] terrainNoise = blendedTerrainNoiseColumn(noiseX, noiseZ, params);

        for (int y = 0; y <= this.noiseSizeY; ++y) {
            double falloff = computeFalloff(centerHeight, y, biomeVolatility);
            double noise = terrainNoise[y];
            if (roughness != 1.0D) {
                noise *= roughness;
            }

            if (!disableBiomeHeight) {
                noise += falloff;

                // Top-of-world fade: forces air in the top 4 noise cells.
                if (y > this.noiseSizeY - 4) {
                    noise = MathHelper.clampedLerp(noise, -10, ((double) y - (this.noiseSizeY - 4)) / 4.0);
                }
            }
            noise += chc[y];
            noiseColumn[y] = noise;
        }
    }
}
