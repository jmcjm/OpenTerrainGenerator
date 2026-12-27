package io.github.jmcjm.bte.gen.noise;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TerrainNoisePipelineTest {

    private static TerrainNoisePipeline defaultPipeline() {
        var s = TerrainNoisePipeline.createNoiseSamplers(new Random(12345L));
        return new TerrainNoisePipeline(
                s.interpolation(), s.lower(), s.upper(), s.depth(),
                48,                                            // noiseSizeY (384/8)
                33.5, 0.0,                                     // surfaceSections, cellsBelowBlockZero
                0.2, -0.05,                                    // continentalScale, continentalBias
                0.46875, 0.125, 0.25,                          // baseHeightFraction, biomeHeightWeight, continentalHeightWeight
                6.0, 1.0                                       // falloffSteepness, noiseAmplitude
        );
    }

    @Test
    void columnHeightMatchesLegacyFormula() {
        TerrainNoisePipeline p = defaultPipeline();
        // Legacy: 33.5 * (2 + (h*4-1)/8) / 4  ==  33.5 * (0.46875 + 0.125*h)
        for (float h : new float[]{-1.0f, 0.0f, 0.1f, 0.5f, 1.0f, 2.0f}) {
            float legacyTransformed = (h * 4.0f - 1.0f) / 8.0f;
            double legacy = 33.5f * (2.0f + legacyTransformed) / 4.0f;
            // computeColumnHeight takes the RAW BiomeHeight (h), not the transformed value
            assertEquals(legacy, p.computeColumnHeight(h, 0.0f), 1e-3, "h=" + h);
        }
    }

    // OTG 1.12 (ChunkProviderOTG) and upstream 1.20.1 put the BiomeHeight-0 column centre at
    // 8 * (2^bits / 8 + 1) * 0.46875 blocks above block 0, whatever the world's MinY.
    @ParameterizedTest
    @CsvSource({
            "8, -64, 123.75",
            "7, -64, 63.75",
            "6, -64, 33.75",
            "5, -64, 18.75",
            "8,   0, 123.75",
            "7,   0, 63.75",
            "7, -128, 63.75",
    })
    void columnCentreSitsWhereOtgPutsIt(int bits, int minY, double expectedY) {
        var s = TerrainNoisePipeline.createNoiseSamplers(new Random(12345L));
        var p = new TerrainNoisePipeline(s.interpolation(), s.lower(), s.upper(), s.depth(),
                48, TerrainNoisePipeline.surfaceSections(1 << bits), TerrainNoisePipeline.anchorCells(minY),
                0.2, -0.05, 0.46875, 0.125, 0.25, 6.0, 1.0);
        // The noise column starts at MinY: cell c is block minY + 8c.
        assertEquals(expectedY, minY + 8.0 * p.computeColumnHeight(0.0f, 0.0f), 1e-9);
    }

    @Test
    void falloffAsymmetric() {
        TerrainNoisePipeline p = defaultPipeline();
        // Below center (y < centerHeight): positive, *4
        assertEquals((10.0 - 5) * 6.0 / 0.55 * 4.0, p.computeFalloff(10.0, 5, 0.55), 1e-9);
        // Above center: negative, no *4
        assertEquals((10.0 - 15) * 6.0 / 0.55, p.computeFalloff(10.0, 15, 0.55), 1e-9);
    }

    @Test
    void extraHeightClampsAndScalesByFactors() {
        var s = TerrainNoisePipeline.createNoiseSamplers(new Random(1L));
        // bias +10 forces the peak branch and saturates the clamp: result == peakFactor exactly
        var peakForced = new TerrainNoisePipeline(s.interpolation(), s.lower(), s.upper(), s.depth(),
                48, 33.5, 0.0, 0.2, 10.0, 0.46875, 0.125, 0.25, 6.0, 1.0);
        assertEquals(2.5, peakForced.computeExtraHeight(7, -3, 9.9, 2.5), 1e-9);
        // bias -10 forces the valley branch: result == -valleyFactor exactly
        var valleyForced = new TerrainNoisePipeline(s.interpolation(), s.lower(), s.upper(), s.depth(),
                48, 33.5, 0.0, 0.2, -10.0, 0.46875, 0.125, 0.25, 6.0, 1.0);
        assertEquals(-1.5, valleyForced.computeExtraHeight(7, -3, 1.5, 9.9), 1e-9);
    }

    // Expected values come from the 1.12 curve (TerrainNoiseComputer.getExtraHeightAt), run on the depth
    // sampler of seed 12345 with maxAverageDepth = vf - 1, maxAverageHeight = pf - 1.
    // Rows cover the plain valley branch, the fold of negative noise, the unsaturated and the saturated peak.
    @ParameterizedTest
    @CsvSource({
            "0,     0,     1.0, 1.0, -0.2379724410912446",
            "7,     -3,    0.5, 3.0, 0.09829882183129128",
            "100,   250,   2.0, 1.5, -0.5189784029071507",
            "1234,  -987,  0.5, 3.0, -0.13306668475921657",
            "3000,  3000,  2.0, 1.5, 0.1875",
            "-3000, -950,  2.0, 1.5, 0.1386076569578364",
            "-3000, -2180, 2.0, 1.5, 0.0636358584757648",
    })
    void legacyCurveMatchesThe112Function(int x, int z, double valleyFactor, double peakFactor, double expected) {
        var s = TerrainNoisePipeline.createNoiseSamplers(new Random(12345L));
        // Bias +10 would saturate the linear curve; the legacy curve must ignore it.
        var p = new TerrainNoisePipeline(s.interpolation(), s.lower(), s.upper(), s.depth(),
                48, 33.5, 0.0, 0.2, 10.0, 0.46875, 0.125, 0.25, 6.0, 1.0, null, ContinentalCurve.Legacy);
        assertEquals(expected, p.computeExtraHeight(x, z, valleyFactor, peakFactor), 1e-12);
    }

    /**
     * Terrain of existing worlds depends on every bit of these columns: a hash that changes means seams between old
     * and new chunks. Covers all three branches of the volatility selector and columns with several fractures.
     */
    @ParameterizedTest
    @CsvSource({
            "48, -46.8, 46837fb4f6e3df4d",
            "0.45, 0.5, 796d42715228b37a",
            "0.7, 0.3, fe14bfc9d97de8a1",
            "-0.1, 1.5, b11b541388c2abe5",
            "1.0, 1.0, ad2491990548108c",
    })
    void columnsStayBitForBitTheSame(double volatilityWeight1, double volatilityWeight2, String expected) {
        TerrainNoisePipeline p = defaultPipeline();
        Random random = new Random(5L);
        BlendedBiomeParams.FractureSample[] fractures = {
                new BlendedBiomeParams.FractureSample(1.2, 0.33, 0.4), new BlendedBiomeParams.FractureSample(0.5, 0.7, 0.6)};
        double[] column = new double[49];
        long hash = 7;
        for (int i = 0; i < 200; i++) {
            BlendedBiomeParams params = new BlendedBiomeParams(
                    random.nextFloat() * 2, random.nextFloat() + 0.1f, random.nextDouble() * 2, random.nextDouble() * 2,
                    1.2, i % 7 == 0 ? 0 : 1 / 3.0, volatilityWeight1, volatilityWeight2, 1.0, 1.0,
                    i % 3 == 0 ? fractures : null, null, i % 5 == 0 ? 0.7 : 1.0);
            p.generateColumn(column, random.nextInt(2_000_000) - 1_000_000, random.nextInt(20_000) - 10_000, params, new double[49], i % 11 == 0);
            for (double value : column) {
                hash = hash * 31 + Double.doubleToRawLongBits(value);
            }
        }
        assertEquals(expected, Long.toHexString(hash));
    }

    @Test
    void zeroAmplitudeColumnIsPureFalloffShape() {
        var s = TerrainNoisePipeline.createNoiseSamplers(new Random(7L));
        var p = new TerrainNoisePipeline(s.interpolation(), s.lower(), s.upper(), s.depth(),
                48, 33.5, 0.0, 0.0, -0.05, 0.46875, 0.125, 0.25, 6.0, 0.0); // continentalScale=0, noiseAmplitude=0
        BlendedBiomeParams params = new BlendedBiomeParams(
                0.1f, 0.3f, 1.0, 1.0, 1.0, 1.0, 0.45, 0.5, 1.0, 1.0);
        double[] column = new double[49];
        p.generateColumn(column, 0, 0, params, new double[49], false);
        // Solid (positive) at bottom, air (negative) at top
        assertTrue(column[0] > 0, "bottom should be solid, was " + column[0]);
        assertTrue(column[48] < 0, "top should be air, was " + column[48]);
        // disableBiomeHeight=true with zero noise and zero CHC => all zeros
        double[] flat = new double[49];
        p.generateColumn(flat, 0, 0, params, new double[49], true);
        for (double v : flat) assertEquals(0.0, v, 1e-9);
    }
}
