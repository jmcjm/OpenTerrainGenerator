package io.github.jmcjm.bte.config;

import io.github.jmcjm.bte.config.io.RawSettingValue;
import io.github.jmcjm.bte.config.io.RawSettingValue.ValueType;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.config.settings.biome.BiomeTerrainSettings;
import io.github.jmcjm.bte.config.settings.preset.TerrainSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PeakValleyMigrationTest {

    private static SimpleSettingsMap mapOf(String... rawLines) {
        SimpleSettingsMap map = new SimpleSettingsMap("test", Path.of("test.bc"));
        for (String line : rawLines) {
            map.addRawSetting(RawSettingValue.create(ValueType.PLAIN_SETTING, line));
        }
        return map;
    }

    private static BiomeTerrainSettings read(SimpleSettingsMap map) {
        // Mirror production order: rename legacy keys, then parse
        map.renameOldSetting("MaxAverageHeight", BiomeTerrainSettings.PEAK_FACTOR);
        map.renameOldSetting("MaxAverageDepth", BiomeTerrainSettings.VALLEY_FACTOR);
        TerrainSettings parent = TerrainSettings.getTerrainSettings(
                new SimpleSettingsMap("preset", Path.of("p.ini")));
        return BiomeTerrainSettings.getBiomeTerrainSettings(map, parent, 384);
    }

    @Test
    void v1FileWithMaxAverageGetsRenamedAndShifted() {
        // No ConfigVersion line => version 1
        BiomeTerrainSettings t = read(mapOf("MaxAverageHeight: 2.0", "MaxAverageDepth: -0.5"));
        assertEquals(3.0, t.getPeakFactor(), 1e-9);   // 2.0 + 1
        assertEquals(0.5, t.getValleyFactor(), 1e-9); // -0.5 + 1
    }

    @Test
    void v2FileWithMaxAverageZeroBecomesNeutral() {
        BiomeTerrainSettings t = read(mapOf("ConfigVersion: 2", "MaxAverageHeight: 0.0", "MaxAverageDepth: 0.0"));
        assertEquals(1.0, t.getPeakFactor(), 1e-9);   // 0.0 + 1 => neutral multiplier
        assertEquals(1.0, t.getValleyFactor(), 1e-9);
    }

    @Test
    void v3FileReadsPeakValleyVerbatim() {
        BiomeTerrainSettings t = read(mapOf("ConfigVersion: 3", "PeakFactor: 2.5", "ValleyFactor: 0.25"));
        assertEquals(2.5, t.getPeakFactor(), 1e-9);
        assertEquals(0.25, t.getValleyFactor(), 1e-9);
    }

    @Test
    void absentSettingsGetDefaultOne() {
        BiomeTerrainSettings t = read(mapOf("ConfigVersion: 3"));
        assertEquals(1.0, t.getPeakFactor(), 1e-9);
        assertEquals(1.0, t.getValleyFactor(), 1e-9);
    }

    @Test
    void v1FileWithoutVolatilityKeysKeepsNewDefaults() {
        BiomeTerrainSettings t = read(mapOf("MaxAverageHeight: 2.0"));
        assertEquals(1.0, t.getVolatility1(), 1e-9);
        assertEquals(1.0, t.getVolatility2(), 1e-9);
        assertEquals(0.45, t.getVolatilityWeight1(), 1e-9);
        assertEquals(0.5, t.getVolatilityWeight2(), 1e-9);
    }

    // Expected values are OTG 1.12's BiomeConfig conversion of the raw version-1 values.
    @ParameterizedTest
    @CsvSource({
            "5.0,  0.5,  0.5,  6.0,                0.0,  0.0",
            "-0.5, 2.5,  2.45, 0.6666666666666666, 48.0, -46.8",
            "-1.0, 0.45, 0.5,  0.5,                -1.2, 0.0",
            "-2.0, 0.3,  0.4,  0.3333333333333333, -4.8, 2.4",
            "0.1,  0.5,  0.45, 1.1,                0.0,  1.2",
    })
    void v1FileWithExplicitVolatilityGetsThe112Conversion(double volatility, double weight1, double weight2,
            double expectedVolatility, double expectedWeight1, double expectedWeight2) {
        BiomeTerrainSettings t = read(mapOf("Volatility1: " + volatility, "Volatility2: " + volatility,
                "VolatilityWeight1: " + weight1, "VolatilityWeight2: " + weight2));
        assertEquals(expectedVolatility, t.getVolatility1(), 1e-9);
        assertEquals(expectedVolatility, t.getVolatility2(), 1e-9);
        assertEquals(expectedWeight1, t.getVolatilityWeight1(), 1e-9);
        assertEquals(expectedWeight2, t.getVolatilityWeight2(), 1e-9);
    }
}
