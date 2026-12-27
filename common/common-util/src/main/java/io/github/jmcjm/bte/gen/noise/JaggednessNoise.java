package io.github.jmcjm.bte.gen.noise;

import java.util.Random;

/**
 * Ridged high-frequency 2D noise for the biome Jaggedness setting, the BTE analogue of
 * vanilla's peak jaggedness. Seeded from the world seed with its own Random so it does not
 * perturb the terrain sampler sequence.
 */
public final class JaggednessNoise {
    private static final long SEED_SALT = 0x4A61676765644EL;
    private static final int OCTAVES = 3;
    // Per noise cell (4 blocks): at JaggednessScale 1.0 the base octave has a period of about 48 blocks.
    private static final double BASE_FREQUENCY = 1.0 / 12.0;

    private final PerlinNoiseSampler[] octaves = new PerlinNoiseSampler[OCTAVES];

    public JaggednessNoise(long seed) {
        Random random = new Random(seed ^ SEED_SALT);
        for (int i = 0; i < OCTAVES; i++) {
            this.octaves[i] = new PerlinNoiseSampler(random);
        }
    }

    /**
     * Ridged value in [0, 1]: (1 - |n|)^2 of a small fractal Perlin sum, so 1 along sharp
     * crests (zero crossings of n) and lower in between.
     *
     * @param scale horizontal frequency multiplier (JaggednessScale)
     */
    public double sample(int noiseX, int noiseZ, double scale) {
        double frequency = BASE_FREQUENCY * scale;
        double amplitude = 1.0D;
        double sum = 0.0D;
        double norm = 0.0D;
        for (PerlinNoiseSampler octave : this.octaves) {
            sum += amplitude * octave.sample(noiseX * frequency, 0.0D, noiseZ * frequency, 0.0D, 0.0D);
            norm += amplitude;
            amplitude *= 0.5D;
            frequency *= 2.0D;
        }
        double ridge = 1.0D - Math.min(1.0D, Math.abs(sum / norm));
        return ridge * ridge;
    }
}
