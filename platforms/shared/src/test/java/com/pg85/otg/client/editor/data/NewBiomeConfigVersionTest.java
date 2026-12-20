package com.pg85.otg.client.editor.data;

import com.pg85.otg.config.io.FileSettingsReader;
import com.pg85.otg.config.io.SettingsMap;
import com.pg85.otg.config.io.SimpleSettingsMap;
import com.pg85.otg.config.settings.biome.BiomeTerrainSettings;
import com.pg85.otg.config.settings.preset.TerrainSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NewBiomeConfigVersionTest {

    @Test
    void editorCreatedBiomeKeepsItsDefaultsOnFirstLoad(@TempDir Path dir) {
        Path file = dir.resolve("New Biome.bc");
        assertTrue(ConfigWriter.createFromDefaults(file, PropertyExtractor.extractBiomeDefinitions()));

        SettingsMap map = FileSettingsReader.read("New Biome", file.toFile());
        BiomeTerrainSettings t = BiomeTerrainSettings.getBiomeTerrainSettings(map,
                TerrainSettings.getTerrainSettings(new SimpleSettingsMap("preset", dir.resolve("p.ini"))), 384);

        assertEquals(BiomeTerrainSettings.VOLATILITY_1.getDefaultValue(), t.getVolatility1(), 1e-9);
        assertEquals(BiomeTerrainSettings.VOLATILITY_WEIGHT_1.getDefaultValue(), t.getVolatilityWeight1(), 1e-9);
        assertEquals(BiomeTerrainSettings.PEAK_FACTOR.getDefaultValue(), t.getPeakFactor(), 1e-9);
    }
}
