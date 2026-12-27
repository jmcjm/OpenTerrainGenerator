package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.interfaces.IClimateSampler;

import java.util.function.ToIntBiFunction;

/** BTE-specific biome provider methods, implemented by BTEFabricBiomeProvider and BTENeoForgeBiomeProvider. */
public interface IBTEBiomeProvider {
    String getPresetFolderName();
    void setSeed(long seed);
    void setSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator);
    void setSolidSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator, int ceilingY);
    /** Climate noise for the underground climate gates; set it before {@link #setSeed}, which builds the resolver. */
    void setClimateSampler(IClimateSampler climateSampler);
}
