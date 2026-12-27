package io.github.jmcjm.bte.test.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiome;

/** Test IBiome with a fixed base temperature that drops with height above y=64. */
public class TestBiome implements IBiome {

    private final BiomeSettings biomeSettings;
    private final float baseTemperature;

    public TestBiome(BiomeSettings biomeSettings, float baseTemperature) {
        this.biomeSettings = biomeSettings;
        this.baseTemperature = baseTemperature;
    }

    @Override
    public BiomeSettings getBiomeSettings() {
        return biomeSettings;
    }

    @Override
    public float getTemperatureAt(int x, int y, int z) {
        if (y > 64) {
            float heightPenalty = (y - 64) * 0.0016f;
            return baseTemperature - heightPenalty;
        }
        return baseTemperature;
    }
}
