package io.github.jmcjm.bte.gen.noise;

import java.util.Arrays;
import java.util.Random;

/**
 * Low-frequency 2D mask for the preset RoughnessMask settings, the BTE analogue of vanilla's
 * erosion noise switching roughness on and off: large smooth areas with rough zones in between.
 * Seeded from the world seed with its own Random so it does not perturb any other noise.
 * <p>
 * The coverage and transition settings are shares of the map, not raw noise values: the
 * constructor samples the noise on a fixed grid and stores the noise values at the matching
 * quantiles, so the share of rough terrain does not depend on the noise distribution.
 */
public final class RoughnessMask {
    private static final long SEED_SALT = 0x526F7567684D61L;
    private static final int OCTAVES = 3;
    private static final int CALIBRATION_GRID = 64;
    // Calibration sample spacing in base-octave lattice units; not a simple fraction, so the
    // samples do not line up with the lattice.
    private static final double CALIBRATION_STEP = 0.7548776662;
    private static final int NOISE_CELL_BLOCKS = 4;

    private final PerlinNoiseSampler[] octaves = new PerlinNoiseSampler[OCTAVES];
    private final double frequency;
    private final double floor;
    private final double lower;
    private final double upper;

    /**
     * @param scale      typical width of a rough or smooth zone in blocks (base octave period)
     * @param floor      roughness multiplier in fully smooth zones, in [0, 1]
     * @param coverage   share of the map that is rough, in [0, 1]
     * @param transition share of the map taken by the soft transition between the two, in (0, 1]
     */
    public RoughnessMask(long seed, double scale, double floor, double coverage, double transition) {
        Random random = new Random(seed ^ SEED_SALT);
        for (int i = 0; i < OCTAVES; i++) {
            this.octaves[i] = new PerlinNoiseSampler(random);
        }
        this.frequency = NOISE_CELL_BLOCKS / scale;
        this.floor = floor;

        double[] values = new double[CALIBRATION_GRID * CALIBRATION_GRID];
        for (int i = 0; i < CALIBRATION_GRID; i++) {
            for (int j = 0; j < CALIBRATION_GRID; j++) {
                values[i * CALIBRATION_GRID + j] = sampleRaw(i * CALIBRATION_STEP, j * CALIBRATION_STEP);
            }
        }
        Arrays.sort(values);
        double lowerValue = quantile(values, 1.0D - coverage - transition / 2.0D);
        double upperValue = quantile(values, 1.0D - coverage + transition / 2.0D);
        this.lower = lowerValue;
        this.upper = Math.max(upperValue, Math.nextUp(lowerValue));
    }

    /**
     * The mask for a preset, or null when it is off (RoughnessMaskFloor 1.0): the generator then
     * neither creates nor samples it.
     */
    public static RoughnessMask createIfEnabled(long seed, double scale, double floor, double coverage, double transition) {
        return floor < 1.0D ? new RoughnessMask(seed, scale, floor, coverage, transition) : null;
    }

    /**
     * Roughness multiplier for a noise column: 1 in rough zones, RoughnessMaskFloor in smooth zones,
     * smoothstep in between.
     *
     * @param strength blended BiomeRoughnessMask of the column; 0 ignores the mask, 1 applies it fully
     */
    public double multiplier(int noiseX, int noiseZ, double strength) {
        double n = sampleRaw(noiseX * this.frequency, noiseZ * this.frequency);
        double t = Math.max(0.0D, Math.min(1.0D, (n - this.lower) / (this.upper - this.lower)));
        double rough = t * t * (3.0D - 2.0D * t);
        // A blended strength can round slightly above 1, which would push the multiplier below the floor.
        return 1.0D - Math.min(1.0D, strength) * (1.0D - this.floor) * (1.0D - rough);
    }

    // Fractal Perlin sum normalized to about [-1, 1]; x and z are in base-octave lattice units.
    private double sampleRaw(double x, double z) {
        double amplitude = 1.0D;
        double scale = 1.0D;
        double sum = 0.0D;
        double norm = 0.0D;
        for (PerlinNoiseSampler octave : this.octaves) {
            sum += amplitude * octave.sample(x * scale, 0.0D, z * scale, 0.0D, 0.0D);
            norm += amplitude;
            amplitude *= 0.5D;
            scale *= 2.0D;
        }
        return sum / norm;
    }

    private static double quantile(double[] sorted, double p) {
        double position = Math.max(0.0D, Math.min(1.0D, p)) * (sorted.length - 1);
        int index = (int) position;
        if (index >= sorted.length - 1) {
            return sorted[sorted.length - 1];
        }
        double fraction = position - index;
        return sorted[index] + (sorted[index + 1] - sorted[index]) * fraction;
    }
}
