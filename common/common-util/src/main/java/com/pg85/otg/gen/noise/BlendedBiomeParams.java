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
 * @param roughness         multiplier from the preset RoughnessMask on the 3D noise amplitude and
 *                          the Jaggedness term; exactly 1.0 when the mask is off.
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
        JaggednessSample[] jaggednessSamples,
        double roughness
) {
    public BlendedBiomeParams(
            float height, float biomeVolatility,
            double volatility1, double volatility2,
            double horizontalFracture, double verticalFracture,
            double volatilityWeight1, double volatilityWeight2,
            double valleyFactor, double peakFactor
    ) {
        this(height, biomeVolatility, volatility1, volatility2, horizontalFracture, verticalFracture,
                volatilityWeight1, volatilityWeight2, valleyFactor, peakFactor, null, null, 1.0D);
    }

    public BlendedBiomeParams(
            float height, float biomeVolatility,
            double volatility1, double volatility2,
            double horizontalFracture, double verticalFracture,
            double volatilityWeight1, double volatilityWeight2,
            double valleyFactor, double peakFactor,
            FractureSample[] fractureSamples, JaggednessSample[] jaggednessSamples
    ) {
        this(height, biomeVolatility, volatility1, volatility2, horizontalFracture, verticalFracture,
                volatilityWeight1, volatilityWeight2, valleyFactor, peakFactor, fractureSamples, jaggednessSamples, 1.0D);
    }

    public BlendedBiomeParams withRoughness(double roughness) {
        return new BlendedBiomeParams(this.height, this.biomeVolatility, this.volatility1, this.volatility2,
                this.horizontalFracture, this.verticalFracture, this.volatilityWeight1, this.volatilityWeight2,
                this.valleyFactor, this.peakFactor, this.fractureSamples, this.jaggednessSamples, roughness);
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
