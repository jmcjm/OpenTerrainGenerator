package com.pg85.otg.client.editor.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Editor screens stay open across saves, and two screens write the same preset ini: every save must keep what the
// saves before it wrote.
class EditorSaveRoundsTest {

    private static PropertyValue property(List<PropertyValue> properties, String name) {
        return properties.stream().filter(p -> p.getDefinition().name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void presetIniKeepsEverySave(@TempDir Path dir) throws Exception {
        Path ini = dir.resolve("WorldConfig.ini");
        Files.write(ini, List.of("# Settings", "WaterLevelMax: 63", "BiomeMode: Normal", "BiomeGroup(Normal, 1, 98, Plains)"));
        List<PropertyValue> worldSettings = ConfigLoader.load(ini, Map.of()).properties();
        List<BiomeGroupData> groups = BiomeGroupParser.parse(Files.readAllLines(ini));

        property(worldSettings, "WaterLevelMax").setValue("70");
        assertTrue(ConfigWriter.save(ini, worldSettings));
        worldSettings.forEach(PropertyValue::clearDirty);

        groups.get(0).setRarity(50);
        assertTrue(ConfigWriter.saveBiomeGroups(ini, groups));

        property(worldSettings, "BiomeMode").setValue("FromImage");
        assertTrue(ConfigWriter.save(ini, worldSettings));

        assertEquals(List.of("# Settings", "WaterLevelMax: 70", "BiomeMode: FromImage", "BiomeGroup(Normal, 1, 50, Plains)"),
            Files.readAllLines(ini));
    }

    @Test
    void biomeConfigKeepsEverySave(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.write(bc, List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.3", "Grass(minecraft:short_grass, 10, 100)"));
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        List<ResourceEntry> resources = loaded.resourceQueueLines().stream().map(ResourceEntry::new).toList();

        property(loaded.properties(), "BiomeHeight").setValue("0.5");
        assertTrue(ConfigWriter.saveWithResources(bc, loaded.properties(), resources));
        loaded.properties().forEach(PropertyValue::clearDirty);

        property(loaded.properties(), "BiomeVolatility").setValue("0.7");
        assertTrue(ConfigWriter.saveWithResources(bc, loaded.properties(), resources));

        assertEquals(List.of("BiomeHeight: 0.5", "BiomeVolatility: 0.7", "Grass(minecraft:short_grass, 10, 100)"),
            Files.readAllLines(bc));
    }

    @Test
    void saveRefusesWhenTheFileIsGone(@TempDir Path dir) throws Exception {
        Path ini = dir.resolve("WorldConfig.ini");
        Files.write(ini, List.of("ConfigVersion: 2", "WaterLevelMax: 63"));
        List<PropertyValue> worldSettings = ConfigLoader.load(ini, Map.of()).properties();
        Files.delete(ini);

        property(worldSettings, "WaterLevelMax").setValue("70");

        assertFalse(ConfigWriter.save(ini, worldSettings));
        assertFalse(Files.exists(ini));
    }
}
