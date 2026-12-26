package com.pg85.otg.client.editor.data;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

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

    private static List<ResourceEntry> resources(ConfigLoader.LoadResult loaded) {
        return new ArrayList<>(loaded.resourceQueueLines().stream().map(ResourceEntry::new).toList());
    }

    private static List<ResourceEntry> save(Path bc, List<PropertyValue> properties, List<ResourceEntry> resources) {
        assertTrue(ConfigWriter.saveWithResources(bc, properties, resources));
        properties.forEach(PropertyValue::clearDirty);
        return new ArrayList<>(ConfigLoader.loadResources(bc));
    }

    // The value has brackets like a resource, but the colon comes first.
    @ParameterizedTest
    @ValueSource(strings = {"BiomeHeight: 0.1\n", "BiomeHeight: 0.1\nReplacedBlocks: (SAND,DIRT,0,255)\n"})
    void propertyWithBracketsOutlivesTheNextSave(String before, @TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.writeString(bc, before);
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of("ReplacedBlocks",
            new PropertyDefinition("ReplacedBlocks", PropertyType.STRING, PropertyCategory.UNCATEGORIZED, "None", null, null, null, null)));

        property(loaded.properties(), "ReplacedBlocks").setValue("(GRASS_BLOCK,DIRT,0,255)");
        List<ResourceEntry> resources = save(bc, loaded.properties(), resources(loaded));
        property(loaded.properties(), "BiomeHeight").setValue("0.5");
        save(bc, loaded.properties(), resources);

        assertEquals(List.of("BiomeHeight: 0.5", "ReplacedBlocks: (GRASS_BLOCK,DIRT,0,255)"),
            Files.readAllLines(bc).stream().filter(line -> line.contains(":")).toList());
    }

    // OTG uses the last line of a key. Earlier versions of the editor wrote some values a second time.
    @Test
    void editGoesToTheLastLineOfADoubleKey(@TempDir Path dir) throws Exception {
        Path ini = dir.resolve("WorldConfig.ini");
        Files.write(ini, List.of("Description: Old (a)", "Author: Me", "Description: New (b)"));
        List<PropertyValue> settings = ConfigLoader.load(ini, Map.of()).properties();

        property(settings, "Description").setValue("Third (c)");
        assertTrue(ConfigWriter.save(ini, settings));
        assertEquals(List.of("Description: Old (a)", "Author: Me", "Description: Third (c)"), Files.readAllLines(ini));

        assertTrue(DimensionPresetOperations.patchIniSettings(ini, Map.of("Description", "Fourth (d)")));
        assertEquals(List.of("Description: Old (a)", "Author: Me", "Description: Fourth (d)"), Files.readAllLines(ini));
    }

    @Test
    void lineTheEditorDoesNotKnowStays(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.write(bc, List.of("Ore(a,1)", "Grass(b,2)"));
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        Files.write(bc, List.of("Ore(a,1)", "Vines(1,2,3,4)", "Grass(b,2)"));

        List<ResourceEntry> resources = resources(loaded);
        save(bc, loaded.properties(), ResourceEntry.without(resources, resources.get(1)));

        assertEquals(List.of("Ore(a,1)", "Vines(1,2,3,4)"), Files.readAllLines(bc));
    }

    @Test
    void commentedAndEmptiedLinesAreWrittenOnce(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.write(bc, List.of("Ore(a,1)", "Ore(b,2)", "Ore(c,3)"));
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        List<ResourceEntry> resources = resources(loaded);
        resources.get(0).setLine("#Ore(a,1)");
        resources.get(1).setLine("");

        for (int round = 0; round < 3; round++) resources = save(bc, loaded.properties(), resources);

        assertEquals(List.of("#Ore(a,1)", "Ore(c,3)"), Files.readAllLines(bc));
    }

    @Test
    void movedLineIsWrittenAtItsNewPlace(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.write(bc, List.of("# A", "Ore(a,1)", "# B", "Ore(b,2)", "# C", "Ore(c,3)"));
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        List<ResourceEntry> resources = resources(loaded);
        resources.add(resources.removeFirst());

        save(bc, loaded.properties(), resources);

        assertEquals(List.of("# A", "# B", "Ore(b,2)", "# C", "Ore(c,3)", "Ore(a,1)"), Files.readAllLines(bc));
    }

    @Test
    void lineAddedAfterTheLastOneTakesTheLineEndOfTheFile(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        Files.writeString(bc, "Ore(a,1)\r\nOre(b,2)");
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        List<ResourceEntry> resources = resources(loaded);
        resources.add(ResourceEntry.added("Ore(c,3)"));

        save(bc, loaded.properties(), resources);

        assertEquals("Ore(a,1)\r\nOre(b,2)\r\nOre(c,3)", Files.readString(bc));
    }

    // Real presets have biomes with more than 20,000 resource lines.
    @Test
    void saveOfAHugeBiomeNeedsLittleMemory(@TempDir Path dir) throws Exception {
        Path bc = dir.resolve("Plains.bc");
        List<String> lines = IntStream.range(0, 100_000).mapToObj(i -> "Ore(block" + i + ", 1)").collect(Collectors.toCollection(ArrayList::new));
        Files.write(bc, lines);
        ConfigLoader.LoadResult loaded = ConfigLoader.load(bc, Map.of());
        List<ResourceEntry> resources = resources(loaded);
        resources.get(50_000).setLine("Ore(changed,1)");
        save(bc, loaded.properties(), ResourceEntry.without(resources, resources.get(99_999)));

        lines.set(50_000, "Ore(changed,1)");
        lines.removeLast();
        assertEquals(lines, Files.readAllLines(bc));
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
