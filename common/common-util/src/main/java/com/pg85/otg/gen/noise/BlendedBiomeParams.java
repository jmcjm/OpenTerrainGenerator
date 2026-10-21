package com.pg85.otg.gen.noise;

/**
 * Per-column biome terrain values, blended across the smoothing radius.
 *
 * @param fractureSamples null when every biome in the smoothing radius uses the same
 *                        fracture; the column then samples the terrain noise once with
 *                        {@code horizontalFracture}/{@code verticalFracture}. Otherwise one
 *                        entry per distinct per-biome fracture, and the column blends the
 *                        noise sampled at each fracture by its weight. Blending the noise
 *                        output instead of the frequency avoids the stretching artifacts
 *                        that a spatially varying frequency causes far from the origin.
 * @param jaggednessSamples null when no biome in the smoothing radius has Jaggedness; the
 *                          term is then skipped. Otherwise one entry per distinct
 *                          JaggednessScale, with the weight-averaged Jaggedness of those biomes.
 */
public record BlendedBiomeParams(
        float height,
        float biomeVolatility,
        double volatility1,
        double volatility2,
        double horizontalFracture,
        double verticalFracture,
        double volatilityWeight1,
        double volatilityWeight2,
        double valleyFactor,
        double peakFactor,
        FractureSample[] fractureSamples,
        JaggednessSample[] jaggednessSamples
) {
    public BlendedBiomeParams(
            float height, float biomeVolatility,
            double volatility1, double volatility2,
            double horizontalFracture, double verticalFracture,
            double volatilityWeight1, double volatilityWeight2,
            double valleyFactor, double peakFactor
    ) {
        this(height, biomeVolatility, volatility1, volatility2, horizontalFracture, verticalFracture,
                volatilityWeight1, volatilityWeight2, valleyFactor, peakFactor, null, null);
    }

    /**
     * Effective fracture of one group of biomes and its normalized blend weight.
     */
    public record FractureSample(double horizontal, double vertical, double weight) {}

    /**
     * Jaggedness noise frequency multiplier and the blended amplitude (in noise cells) at it.
     */
    public record JaggednessSample(double scale, double amplitude) {}
}
