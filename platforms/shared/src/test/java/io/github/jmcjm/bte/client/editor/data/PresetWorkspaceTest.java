package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner.BiomeEntry;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.GroupPropertyOverride;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.Source;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// One Save for edits in all tabs: the files on disk have exactly these edits, and every other byte is as before.
class PresetWorkspaceTest {

    // CRLF, a byte that is not UTF-8, a value with a bracket, a setting that is there twice, no line break at the end
    private static final String CONFIG = String.join("\r\n",
        "ConfigVersion: 3",
        "# Caf\u00e9",
        "Description: Hills (and more)",
        "WaterLevelMax: 63",
        "  waterlevelmin:   0  ",
        "WaterLevelMax: 64",
        "BiomeGroup(Hot,1, 98,Desert, Mesa)",
        "# Between",
        "BiomeGroup(Cold, 2, 50, Taiga)",
        "UnknownSetting: x");
    private static final String VALUES = """
        {
          "groups": {
            "Hot": {
              "SmoothRadius": {
                "value": "4",
                "override": true,
                "merge": false,
                "opv": false
              },
              "Inactive": {
                "value": "1",
                "override": false,
                "merge": true,
                "opv": true
              }
            },
            "Gone": {}
          },
          "somethingElse": 1
        }""";

    @TempDir
    Path preset;
    private int reloads;

    @BeforeEach
    void makePreset() throws Exception {
        write("DimensionPresetConfig.ini", CONFIG);
        write(".otg-editor.json", VALUES);
        write("Biomes/Desert.bc", "# Sand\nBiomeHeight: 0.1\nSmoothRadius: 4\n\nOre(COAL_ORE,10,5,100,0,60,STONE)\n# End\nGrass(FERN, 1, 100)\n");
        write("Biomes/Mesa.bc", "BiomeHeight: 0.5\r\nSmoothRadius: 4\r\nBiomeTags: hot\r\n");
        write("Biomes/Taiga.bc", "BiomeHeight: 0.2\nSmoothRadius: 2");
    }

    private void write(String file, String text) throws Exception {
        Path path = preset.resolve(file);
        Files.createDirectories(path.getParent());
        Files.write(path, text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private Map<String, String> files() throws Exception {
        Map<String, String> files = new TreeMap<>();
        try (var walk = Files.walk(preset)) {
            for (Path file : walk.filter(Files::isRegularFile).toList()) {
                files.put(preset.relativize(file).toString(), Files.readString(file, StandardCharsets.ISO_8859_1));
            }
        }
        return files;
    }

    private static BiomeEntry biome(PresetWorkspace workspace, String name) {
        return workspace.getBiomes().stream().filter(biome -> biome.name().equals(name)).findFirst().orElseThrow();
    }

    private static PropertyValue property(List<PropertyValue> properties, String name) {
        return properties.stream().filter(property -> property.getDefinition().name().equals(name)).findFirst().orElseThrow();
    }

    private static BiomeGroupData group(PresetWorkspace workspace, String name) {
        return workspace.getGroups().stream().filter(group -> group.getName().equals(name)).findFirst().orElseThrow();
    }

    private static String replace(String text, String old, String now) {
        assertTrue(text.contains(old), old);
        return text.replace(old, now);
    }

    @Test
    void oneSaveWritesTheEditsOfAllTabsAndNothingElse() throws Exception {
        Map<String, String> expected = files();
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        assertEquals(List.of(), workspace.changes());

        assertEquals("Hills (and more)", property(workspace.getSettings(), "Description").getValue());
        property(workspace.getSettings(), "WaterLevelMax").setValue("70");
        property(workspace.getSettings(), "WaterLevelMin").setValue("-10");
        group(workspace, "Cold").setRarity(51);
        workspace.addGroup("New").getBiomes().add("Taiga");
        workspace.setGroupValue(group(workspace, "Hot"), "SmoothRadius", new GroupPropertyOverride("6", true, false, false));
        BiomeDocument desert = workspace.open(biome(workspace, "Desert"));
        property(desert.getProperties(), "BiomeHeight").setValue("0.3");
        BiomeDocument taiga = workspace.open(biome(workspace, "Taiga"));
        taiga.setResources(List.of(ResourceEntry.added("Grass(FERN, 2, 50)")));
        // Looking at a biome, also twice, keeps what was edited before.
        workspace.open(biome(workspace, "Mesa"));
        assertEquals("0.3", property(workspace.open(biome(workspace, "Desert")).getProperties(), "BiomeHeight").getValue());
        // The last one is Mesa, which follows its group.
        assertEquals(List.of("SETTINGS ", "BIOMES Desert", "BIOMES Taiga", "GROUPS Hot", "GROUPS Cold", "GROUPS New", "GROUPS "),
            workspace.changes().stream().map(change -> change.part() + " " + change.name()).toList());

        assertEquals(List.of(), workspace.save());
        assertEquals(List.of(), workspace.changes());

        expected.compute("DimensionPresetConfig.ini", (name, text) -> replace(replace(replace(text, "WaterLevelMax: 64", "WaterLevelMax: 70"),
            "  waterlevelmin:   0  ", "  waterlevelmin: -10  "), "BiomeGroup(Cold, 2, 50, Taiga)\r\n", "BiomeGroup(Cold, 2, 51, Taiga)\r\nBiomeGroup(New, 0, 100, Taiga)\r\n"));
        expected.compute(".otg-editor.json", (name, text) -> replace(text, "\"value\": \"4\"", "\"value\": \"6\""));
        expected.compute("Biomes/Desert.bc", (name, text) -> replace(replace(text, "0.1", "0.3"), "SmoothRadius: 4", "SmoothRadius: 6"));
        // Not open in the editor, but in the group: it gets the new value too.
        expected.compute("Biomes/Mesa.bc", (name, text) -> replace(text, "SmoothRadius: 4", "SmoothRadius: 6"));
        expected.compute("Biomes/Taiga.bc", (name, text) -> text + "\n\nGrass(FERN, 2, 50)");
        Map<String, String> written = files();
        assertEquals(expected.keySet(), written.keySet());
        expected.forEach((file, text) -> assertEquals(text, written.get(file), file));
    }

    @Test
    void severalSavesInARowKeepWhatTheOnesBeforeWrote() throws Exception {
        write("Biomes/Taiga.bc", "ReplacedBlocks: (GRASS,DIRT,0,255)\nBiomeHeight: 0.2\nGrass(FERN, 1, 100)\n");
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument taiga = workspace.open(biome(workspace, "Taiga"));
        property(taiga.getProperties(), "ReplacedBlocks").setValue("(SAND,DIRT,0,64),(GRASS,DIRT,0,255)");
        assertEquals(List.of(), workspace.save());
        property(workspace.open(biome(workspace, "Taiga")).getProperties(), "BiomeHeight").setValue("0.4");
        assertEquals(List.of(), workspace.save());
        property(workspace.getSettings(), "WaterLevelMax").setValue("70");
        group(workspace, "Hot").getBiomes().add("Taiga");
        assertEquals(List.of(), workspace.save());
        assertEquals("ReplacedBlocks: (SAND,DIRT,0,64),(GRASS,DIRT,0,255)\nBiomeHeight: 0.4\nGrass(FERN, 1, 100)\n\n# Added by OTG Editor\nSmoothRadius: 4\n",
            files().get("Biomes/Taiga.bc"));
    }

    @Test
    void whatCannotBeWrittenStaysUnsavedAndIsNamed() throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument desert = workspace.open(biome(workspace, "Desert"));
        property(desert.getProperties(), "BiomeHeight").setValue("0.3");
        desert.setResources(ResourceEntry.without(desert.getResources(), desert.getResources().getFirst()));
        property(workspace.open(biome(workspace, "Taiga")).getProperties(), "BiomeHeight").setValue("0.4");
        workspace.setGroupValue(group(workspace, "Hot"), "SmoothRadius", new GroupPropertyOverride("6", true, false, false));
        String mesa = files().get("Biomes/Mesa.bc");
        Files.move(preset.resolve("Biomes/Desert.bc"), preset.resolve("Desert.away"));
        Files.delete(preset.resolve("Biomes/Mesa.bc"));

        assertEquals(List.of("Biomes/Desert.bc", "Biomes/Mesa.bc"), workspace.save().stream().map(PresetWorkspace.Failure::file).sorted().toList());
        assertTrue(files().get("Biomes/Taiga.bc").contains("BiomeHeight: 0.4"));
        // The value of the group is saved, but Mesa does not have it yet.
        assertEquals(List.of("Desert", ""), workspace.changes().stream().map(PresetWorkspace.Change::name).toList());

        // A reload may write the lines of Desert anew, and the deletion would not find its line any more.
        assertEquals(0, reloads);

        Files.move(preset.resolve("Desert.away"), preset.resolve("Biomes/Desert.bc"));
        write("Biomes/Mesa.bc", mesa);
        assertEquals(List.of(), workspace.save());
        assertEquals(1, reloads);
        assertFalse(files().get("Biomes/Desert.bc").contains("Ore("));
        assertEquals(List.of(), workspace.changes());
        assertTrue(files().get("Biomes/Desert.bc").contains("BiomeHeight: 0.3\nSmoothRadius: 6"));
        assertEquals(replace(mesa, "SmoothRadius: 4", "SmoothRadius: 6"), files().get("Biomes/Mesa.bc"));
    }

    // The groups are in the config, their values in .btstudio.json. The biomes need both.
    @ParameterizedTest
    @ValueSource(strings = { "DimensionPresetConfig.ini", ".otg-editor.json" })
    void biomesGetTheNewGroupValuesWhenTheSecondFileCanBeWrittenLater(String file) throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        group(workspace, "Hot").getBiomes().add("Taiga");
        workspace.setGroupValue(group(workspace, "Hot"), "BiomeVolatility", new GroupPropertyOverride("0.9", true, false, false));
        String text = files().get(file);
        Files.delete(preset.resolve(file));
        Files.createDirectory(preset.resolve(file));

        assertEquals(List.of(file), workspace.save().stream().map(PresetWorkspace.Failure::file).toList());
        assertFalse(files().get("Biomes/Taiga.bc").contains("0.9"));
        // Without the config only the biome that is new in the group has to wait.
        assertEquals(file.startsWith(".") ? 3 : 1, workspace.countBiomesToFollow());

        Files.delete(preset.resolve(file));
        write(file, text);
        assertEquals(List.of(), workspace.save());
        assertEquals(List.of(), workspace.changes());
        for (String biome : List.of("Desert", "Mesa", "Taiga")) assertTrue(files().get("Biomes/" + biome + ".bc").contains("BiomeVolatility: 0.9"), biome);
        assertTrue(files().get("Biomes/Taiga.bc").contains("SmoothRadius: 4"));
    }

    // The old editor wrote a new group value only into the biomes that were saved after it.
    @Test
    void aFileWithoutTheValueOfItsGroupIsShownAsItIsAndWaitsForSave() throws Exception {
        write("Biomes/Mesa.bc", "BiomeHeight: 0.5\nSmoothRadius: 8\nBiomeTags: hot\n");
        Map<String, String> expected = files();
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> {});
        assertEquals(1, workspace.countBiomesToFollow());
        // The user did not change anything, so nobody asks when he leaves.
        assertEquals(List.of(), workspace.changes());
        BiomeDocument mesa = workspace.open(biome(workspace, "Mesa"));
        var resolved = workspace.resolve(mesa, property(mesa.getProperties(), "SmoothRadius"));
        assertEquals("8", resolved.inFile());
        assertEquals("4", resolved.value());
        assertTrue(workspace.editedLines(mesa).contains("SmoothRadius: 8"));

        assertEquals(List.of(), workspace.save());
        assertEquals(0, workspace.countBiomesToFollow());
        expected.compute("Biomes/Mesa.bc", (name, text) -> replace(text, "SmoothRadius: 8", "SmoothRadius: 4"));
        assertEquals(expected, files());
    }

    // SmoothRadius goes up to 32; BTE writes that number on the reload after a Save.
    @ParameterizedTest
    @CsvSource({ "SmoothRadius, 45, 32", "BiomeHeight, 1, 1.0", "BiomeTags, 'hot,dry', 'hot, dry'" })
    void aValueThatBteWritesInItsOwnFormIsNotADifference(String setting, String group, String file) throws Exception {
        write("Biomes/Mesa.bc", setting + ": " + file + "\n");
        write("Biomes/Desert.bc", setting + ": " + file + "\n");
        write(".otg-editor.json", "{\"groups\": {\"Hot\": {\"%s\": {\"value\": \"%s\", \"override\": true}}}}".formatted(setting, group));
        assertEquals(0, new PresetWorkspace(preset, () -> {}).countBiomesToFollow());
    }

    private String radius(String biome) throws Exception {
        return files().get("Biomes/" + biome + ".bc").lines().filter(line -> line.startsWith("SmoothRadius: ")).findFirst().orElse("SmoothRadius: ").substring(14);
    }

    /** As BTE does with SmoothRadius: at most 32. BiomeHeight stands for a limit that the editor does not know. */
    private void reloadWithLimits() {
        reloads++;
        try (var biomes = Files.list(preset.resolve("Biomes"))) {
            for (Path file : biomes.toList()) {
                String text = Files.readString(file, StandardCharsets.ISO_8859_1);
                Files.writeString(file, text.replaceAll("SmoothRadius: (3[3-9]|[4-9]\\d)\\b", "SmoothRadius: 32").replaceAll("BiomeHeight: 9\\b", "BiomeHeight: 8"), StandardCharsets.ISO_8859_1);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void anOwnValueBetweenTwoSavesOfTheSameGroupValueIsReplacedAgain() throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, this::reloadWithLimits);
        BiomeGroupData hot = group(workspace, "Hot");
        workspace.setGroupValue(hot, "SmoothRadius", new GroupPropertyOverride("6", true, false, false));
        assertEquals(List.of(), workspace.save());

        for (boolean isGroupValueRemoved : new boolean[] { false, true }) {
            BiomeDocument mesa = workspace.open(biome(workspace, "Mesa"));
            PropertyDefinition definition = property(mesa.getProperties(), "SmoothRadius").getDefinition();
            if (isGroupValueRemoved) workspace.setGroupValue(hot, "SmoothRadius", null);
            else workspace.setSource(mesa, definition, Source.OWN);
            property(mesa.getProperties(), "SmoothRadius").setValue("9");
            assertEquals(List.of(), workspace.save());
            assertEquals("9", radius("Mesa"));
            if (isGroupValueRemoved) workspace.setGroupValue(hot, "SmoothRadius", new GroupPropertyOverride("6", true, false, false));
            else workspace.setSource(workspace.open(biome(workspace, "Mesa")), definition, Source.GROUP);
            assertEquals(1, workspace.countBiomesToFollow());
            assertEquals(List.of(), workspace.save());
            assertEquals("6", radius("Mesa"));
        }

        write("Biomes/Mesa.bc", "SmoothRadius: 7\n");
        assertEquals(List.of(), workspace.save());
        assertEquals("6", radius("Mesa"));
    }

    // What BTE made of a written value is no difference; anything else in the file is one.
    @Test
    void aLimitThatOnlyBteKnowsDoesNotWaitForSaveForever() throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, this::reloadWithLimits);
        workspace.setGroupValue(group(workspace, "Hot"), "BiomeHeight", new GroupPropertyOverride("9", true, false, false));
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains("BiomeHeight: 8"));
        assertEquals(0, workspace.countBiomesToFollow());
        write("Biomes/Mesa.bc", "BiomeHeight: 7\n");
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains("BiomeHeight: 8"));
    }

    @Test
    void afterEverySaveEachBiomeHasTheValueThatTheEditorShows() throws Exception {
        for (long seed = 0; seed < 60; seed++) {
            Random random = new Random(seed);
            makePreset();
            PresetWorkspace workspace = new PresetWorkspace(preset, this::reloadWithLimits);
            BiomeGroupData hot = group(workspace, "Hot");
            for (int step = 0; step < 40; step++) {
                String name = random.nextBoolean() ? "Mesa" : "Desert";
                BiomeDocument document = workspace.open(biome(workspace, name));
                PropertyValue radius = property(document.getProperties(), "SmoothRadius");
                String value = String.valueOf(1 + random.nextInt(40));
                switch (random.nextInt(5)) {
                    case 0 -> workspace.setGroupValue(hot, "SmoothRadius", random.nextInt(4) == 0 ? null : new GroupPropertyOverride(value, true, false, false));
                    case 1 -> workspace.setSource(document, radius.getDefinition(), Source.GROUP);
                    case 2 -> {
                        workspace.setSource(document, radius.getDefinition(), Source.OWN);
                        radius.setValue(value);
                    }
                    case 3 -> {
                        if (workspace.changes().isEmpty()) write("Biomes/" + name + ".bc", "SmoothRadius: " + value + "\n");
                    }
                    default -> {
                        Map<String, String> shown = new TreeMap<>();
                        for (String each : List.of("Mesa", "Desert")) {
                            BiomeDocument open = workspace.open(biome(workspace, each));
                            shown.put(each, workspace.resolve(open, property(open.getProperties(), "SmoothRadius")).value());
                        }
                        assertEquals(List.of(), workspace.save());
                        for (var entry : shown.entrySet()) {
                            assertEquals(Math.min(32, Integer.parseInt(entry.getValue())), Integer.parseInt(radius(entry.getKey())), "seed " + seed + ", step " + step + ", " + entry.getKey());
                        }
                        assertEquals(0, workspace.countBiomesToFollow());
                        assertEquals(List.of(), workspace.changes());
                    }
                }
            }
        }
    }

    @Test
    void anOwnValueSurvivesASaveThatCannotWriteTheChoice() throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument mesa = workspace.open(biome(workspace, "Mesa"));
        workspace.setSource(mesa, property(mesa.getProperties(), "SmoothRadius").getDefinition(), Source.OWN);
        property(mesa.getProperties(), "SmoothRadius").setValue("9");
        property(mesa.getProperties(), "BiomeHeight").setValue("0.7");
        write(".otg-editor.json", "damaged");

        assertEquals(List.of(".otg-editor.json"), workspace.save().stream().map(PresetWorkspace.Failure::file).toList());
        assertEquals("BiomeHeight: 0.7\r\nSmoothRadius: 4\r\nBiomeTags: hot\r\n", files().get("Biomes/Mesa.bc"));
        assertEquals("9", property(workspace.open(biome(workspace, "Mesa")).getProperties(), "SmoothRadius").getValue());
        assertEquals(List.of("Mesa"), workspace.changes().stream().map(PresetWorkspace.Change::name).toList());

        write(".otg-editor.json", VALUES);
        assertEquals(List.of(), workspace.save());
        assertEquals("BiomeHeight: 0.7\r\nSmoothRadius: 9\r\nBiomeTags: hot\r\n", files().get("Biomes/Mesa.bc"));
        assertEquals(List.of(), workspace.changes());
    }

    // Always (OPV) beats the groups that come later, also for a list to which they would add.
    @ParameterizedTest
    @CsvSource({ "SmoothRadius, 6, 7, false, 6", "SmoothRadius, 6, 7, true, 7", "BiomeTags, wet, cold, false, wet" })
    void alwaysBeatsTheOtherGroups(String setting, String first, String second, boolean isSecondAlways, String value) throws Exception {
        write("DimensionPresetConfig.ini", "BiomeGroup(Hot, 1, 98, Mesa)\nBiomeGroup(Late, 1, 98, Mesa)\n");
        write(".otg-editor.json", """
            {"groups": {"Hot": {"%1$s": {"value": "%2$s", "override": true, "merge": false, "opv": true}},
                "Late": {"%1$s": {"value": "%3$s", "override": true, "merge": %4$s, "opv": %4$s}}}}""".formatted(setting, first, second, isSecondAlways));
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> {});
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains(setting + ": " + value + "\r\n"), files().get("Biomes/Mesa.bc"));
    }

    @Test
    void nothingOfADeletedBiomeOrGroupStays() throws Exception {
        write(".otg-editor.json", VALUES.replace("\"somethingElse\"", "\"biomes\": {\"Mesa\": {\"SmoothRadius\": \"own\"}}, \"somethingElse\""));
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> {});
        workspace.deleteBiome(biome(workspace, "Mesa"));
        assertFalse(files().get(".otg-editor.json").contains("Mesa"));

        workspace.deleteGroup(group(workspace, "Hot"));
        String values = files().get(".otg-editor.json");
        write(".otg-editor.json", "damaged");
        assertEquals(1, workspace.save().size());
        assertEquals(List.of("Hot"), workspace.changes().stream().map(PresetWorkspace.Change::name).toList());
        write(".otg-editor.json", values);
        assertEquals(List.of(), workspace.save());
        assertEquals(List.of(), workspace.changes());
        assertFalse(files().get(".otg-editor.json").contains("Hot"));
    }

    @Test
    void theOldNameOfASettingIsReadAndReplaced() throws Exception {
        write("DimensionPresetConfig.ini", "# A\nShortPresetName: old\nRegistryName: unused\n");
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> {});
        assertEquals("old", property(workspace.getSettings(), "RegistryName").getValue());
        property(workspace.getSettings(), "RegistryName").setValue("new");
        assertEquals(List.of(), workspace.save());
        assertEquals("# A\nRegistryName: new\nRegistryName: new\n", files().get("DimensionPresetConfig.ini"));
    }

    @Test
    void aDamagedValuesFileIsLeftAlone() throws Exception {
        write(".otg-editor.json", "{ \"groups\": {");
        Map<String, String> expected = files();
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        workspace.setGroupValue(group(workspace, "Hot"), "SmoothRadius", new GroupPropertyOverride("6", true, false, false));

        assertEquals(List.of(".otg-editor.json"), workspace.save().stream().map(PresetWorkspace.Failure::file).toList());
        assertEquals(expected, files());
        assertEquals(2, workspace.changes().size());
    }

    // A file from before the Own / Group button has no choice for the biome (source "-"): it goes on working as it did.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "false | false | -     | GROUP | hot, dry",
        "true  | false | -     | BOTH  | own, hot, dry",
        "false | true  | -     | GROUP | hot, dry",
        "true  | true  | -     | GROUP | hot, dry",
        "true  | false | GROUP | GROUP | hot, dry",
        "true  | false | OWN   | OWN   | own",
        "false | false | BOTH  | BOTH  | own, hot, dry",
        "false | true  | OWN   | OWN   | own",
    })
    void everyStateOfAGroupValueIsReadShownAndSaved(boolean merge, boolean opv, String choice, Source source, String value) throws Exception {
        write("Biomes/Mesa.bc", "BiomeTags: own\n");
        write(".otg-editor.json", """
            {"groups": {"Hot": {"BiomeTags": {"value": "hot, dry", "override": true, "merge": %s, "opv": %s}}}%s}"""
            .formatted(merge, opv, choice.equals("-") ? "" : ", \"biomes\": {\"Mesa\": {\"BiomeTags\": \"" + choice.toLowerCase() + "\"}}"));
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument mesa = workspace.open(biome(workspace, "Mesa"));
        PropertyValue tags = property(mesa.getProperties(), "BiomeTags");

        assertEquals(source, workspace.resolve(mesa, tags).source());
        assertEquals(value, workspace.resolve(mesa, tags).value());

        // There and back again leaves no trace.
        for (Source other : Source.values()) workspace.setSource(mesa, tags.getDefinition(), other);
        workspace.setSource(mesa, tags.getDefinition(), source);
        assertEquals(value, workspace.resolve(mesa, tags).value());
        assertEquals(List.of(), workspace.changes());

        // The next Save writes the value, and a second one does not add the list again.
        property(mesa.getProperties(), "BiomeHeight").setValue("0.7");
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").startsWith("BiomeTags: " + value + "\n"));
        PresetWorkspace later = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument again = later.open(biome(later, "Mesa"));
        assertEquals(source, later.resolve(again, property(again.getProperties(), "BiomeTags")).source());
        assertEquals(value, later.resolve(again, property(again.getProperties(), "BiomeTags")).value());
    }

    @Test
    void aGroupAddsToAListThatTheBiomeDoesNotHave() throws Exception {
        write("Biomes/Mesa.bc", "BiomeHeight: 0.5\n");
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        workspace.setGroupValue(group(workspace, "Hot"), "BiomeTags", new GroupPropertyOverride("hot, dry", true, true, false));
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains("\nBiomeTags: hot, dry\n"));
    }

    @Test
    void choosingAnotherSourceIsAnEditOfTheBiome() throws Exception {
        PresetWorkspace workspace = new PresetWorkspace(preset, () -> reloads++);
        BiomeDocument mesa = workspace.open(biome(workspace, "Mesa"));
        PropertyValue radius = property(mesa.getProperties(), "SmoothRadius");
        workspace.setSource(mesa, radius.getDefinition(), Source.OWN);
        radius.setValue("9");
        assertEquals(List.of("Mesa"), workspace.changes().stream().map(PresetWorkspace.Change::name).toList());
        assertEquals(List.of(), workspace.save());
        assertEquals("BiomeHeight: 0.5\r\nSmoothRadius: 9\r\nBiomeTags: hot\r\n", files().get("Biomes/Mesa.bc"));

        // The own value stays when the group changes, and gives way when the biome goes back to it.
        workspace.setGroupValue(group(workspace, "Hot"), "SmoothRadius", new GroupPropertyOverride("6", true, false, false));
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains("SmoothRadius: 9"));
        workspace.setSource(workspace.open(biome(workspace, "Mesa")), radius.getDefinition(), Source.GROUP);
        assertEquals(List.of(), workspace.save());
        assertTrue(files().get("Biomes/Mesa.bc").contains("SmoothRadius: 6"));
        assertTrue(!files().get(".otg-editor.json").contains("biomes"));
    }
}
