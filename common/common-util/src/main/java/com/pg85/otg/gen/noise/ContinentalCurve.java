package com.pg85.otg.gen.noise;

/**
 * Shape of the continental extra-height curve (preset setting {@code ContinentalCurve}).
 */
public enum ContinentalCurve {
    /**
     * The current curve: biased depth noise, clamped to [-1, 1], times ValleyFactor/PeakFactor.
     * Almost linear over the noise range, so the surface follows a gentle slope nearly everywhere.
     */
    LINEAR("Linear"),
    /**
     * The OTG 1.12 curve (pre-1.21 noiseHeight): saturates over large areas, which leaves wide flat
     * plateaus, and lifts the surface far less than it lowers it. ContinentalBias has no effect.
     */
    LEGACY("Legacy");

    private final String configName;

    ContinentalCurve(String configName) {
        this.configName = configName;
    }

    // Written to config files by EnumSetting; reading is case-insensitive.
    @Override
    public String toString() {
        return this.configName;
    }
}
