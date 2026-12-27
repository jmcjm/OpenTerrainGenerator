package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.config.settings.biome.BiomeTerrainSettings;
import io.github.jmcjm.bte.config.settings.preset.TerrainSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NewBiomeConfigVersionTest {

    @Test
    void editorCreatedBiomeKeepsItsDefaultsOnFirstLoad(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("New Biome.bc");
        ConfigWriter.createFromDefaults(file, PropertyExtractor.extractBiomeDefinitions());

        SettingsMap map = FileSettingsReader.read("New Biome", file.toFile());
        BiomeTerrainSettings t = BiomeTerrainSettings.getBiomeTerrainSettings(map,
                TerrainSettings.getTerrainSettings(new SimpleSettingsMap("preset", dir.resolve("p.ini"))), 384);

        assertEquals(BiomeTerrainSettings.VOLATILITY_1.getDefaultValue(), t.getVolatility1(), 1e-9);
        assertEquals(BiomeTerrainSettings.VOLATILITY_WEIGHT_1.getDefaultValue(), t.getVolatilityWeight1(), 1e-9);
        assertEquals(BiomeTerrainSettings.PEAK_FACTOR.getDefaultValue(), t.getPeakFactor(), 1e-9);
    }
}
