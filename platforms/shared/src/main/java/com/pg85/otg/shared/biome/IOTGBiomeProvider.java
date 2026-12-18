package com.pg85.otg.shared.biome;

import com.pg85.otg.interfaces.IClimateSampler;

import java.util.function.ToIntBiFunction;

/**
 * Interface for OTG-specific biome provider methods shared across platforms.
 * Both OTGFabricBiomeProvider and OTGNeoForgeBiomeProvider implement this.
 */
public interface IOTGBiomeProvider {
    String getPresetFolderName();
    void setSeed(long seed);
    void setSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator);
    void setSolidSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator, int ceilingY);
    /** Climate noise for the underground climate gates; set it before {@link #setSeed}, which builds the resolver. */
    void setClimateSampler(IClimateSampler climateSampler);
}
