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
        FractureSample[] fractureSamples
) {
    public BlendedBiomeParams(
            float height, float biomeVolatility,
            double volatility1, double volatility2,
            double horizontalFracture, double verticalFracture,
            double volatilityWeight1, double volatilityWeight2,
            double valleyFactor, double peakFactor
    ) {
        this(height, biomeVolatility, volatility1, volatility2, horizontalFracture, verticalFracture,
                volatilityWeight1, volatilityWeight2, valleyFactor, peakFactor, null);
    }

    /**
     * Effective fracture of one group of biomes and its normalized blend weight.
     */
    public record FractureSample(double horizontal, double vertical, double weight) {}
}
