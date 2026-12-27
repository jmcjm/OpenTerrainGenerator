package io.github.jmcjm.bte.config;

import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.config.settings.preset.TerrainSettings;
import io.github.jmcjm.bte.config.io.RawSettingValue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TerrainSettingsDefaultsTest {

    @Test
    void continentalDefaultsMatchUpstream() {
        SimpleSettingsMap empty = new SimpleSettingsMap("test", Path.of("test.ini"));
        TerrainSettings t = TerrainSettings.getTerrainSettings(empty);
        assertEquals(0.2, t.getContinentalScale(), 1e-9);
        assertEquals(-0.05, t.getContinentalBias(), 1e-9);
        assertEquals(0.46875, t.getBaseHeightFraction(), 1e-9);
        assertEquals(0.125, t.getBiomeHeightWeight(), 1e-9);
        assertEquals(0.25, t.getContinentalHeightWeight(), 1e-9);
        assertEquals(6.0, t.getFalloffSteepness(), 1e-9);
        assertEquals(1.0, t.getNoiseAmplitude(), 1e-9);
    }

    // Before 26.4 the writer stored 1 << bits under the ...Bits keys; 8 is the OTG 1.12 maximum.
    @ParameterizedTest
    @CsvSource({
            "7,    7",
            "8,    8",
            "9,    8",
            "512,  8",
            "256,  8",
            "4,    5",
            "1024, 8",
            "300,  8",
            "16,   8",
    })
    void heightBitsReadBitCountsAndWrittenPowersOfTwo(String written, int expectedBits) {
        SimpleSettingsMap map = new SimpleSettingsMap("test", Path.of("test.ini"));
        map.addRawSetting(RawSettingValue.create(RawSettingValue.ValueType.PLAIN_SETTING, "WorldHeightScaleBits: " + written));
        map.addRawSetting(RawSettingValue.create(RawSettingValue.ValueType.PLAIN_SETTING, "WorldHeightCapBits: " + written));
        TerrainSettings t = TerrainSettings.getTerrainSettings(map);
        assertEquals(1 << expectedBits, t.getWorldHeightScale());
        assertEquals(1 << expectedBits, t.getWorldHeightCap());
        assertEquals(String.valueOf(expectedBits), TerrainSettings.WORLD_HEIGHT_SCALE_BITS.fetch(t));
    }

    // Upstream 1.20.1 writes WorldHeightScale (the scale itself, 128 by default); the Bits key wins when both exist.
    @ParameterizedTest
    @CsvSource(value = {
            "WorldHeightScale: 128 | 7",
            "WorldHeightScale: 256 | 8",
            "WorldHeightScale: 64  | 6",
            "WorldHeightScale: 200 | 7",
            "WorldHeightScale: 16  | 5",
            "WorldHeightScale: 256, WorldHeightScaleBits: 6 | 6",
            "''                    | 7",
    }, delimiter = '|')
    void upstreamWorldHeightScaleCountsWhenBitsAreAbsent(String lines, int expectedBits) {
        SimpleSettingsMap map = new SimpleSettingsMap("test", Path.of("test.ini"));
        for (String line : lines.split(",")) {
            if (!line.isBlank()) {
                map.addRawSetting(RawSettingValue.create(RawSettingValue.ValueType.PLAIN_SETTING, line.trim()));
            }
        }
        assertEquals(1 << expectedBits, TerrainSettings.getTerrainSettings(map).getWorldHeightScale());
    }
}
