package io.github.jmcjm.bte.gen.noise;

/**
 * Shape of the continental extra-height curve (preset setting {@code ContinentalCurve}).
 * The constant names are the config values: EnumSetting writes them through {@code toString()},
 * and the editor and the config schema list them through {@code name()}.
 */
public enum ContinentalCurve {
    /**
     * The current curve: biased depth noise, clamped to [-1, 1], times ValleyFactor/PeakFactor.
     * Almost linear over the noise range, so the surface follows a gentle slope nearly everywhere.
     */
    Linear,
    /**
     * The OTG 1.12 curve (pre-1.21 noiseHeight): saturates over large areas, which leaves wide flat
     * plateaus, and lifts the surface far less than it lowers it. ContinentalBias has no effect.
     */
    Legacy
}
