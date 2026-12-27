package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig.BTEDimension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Save of a world preset changes the lines of the edited values; comments, unknown keys and all other lines stay.
class WorldPresetFileTest {

    private static final String WORLD = """
        # My world \uD83C\uDF0D
        ---
        Version: 1   # of the format
        DisplayName: 'Old name' # shown in the list
        Unknown: { a: 1 }

        # GameRules:
        #   KeepInventory: true
        Overworld:
          # the big one
          PresetFolderName: "Hills"
          FutureKey: [1, 2]
        Nether: # vanilla
        Dimensions:
        # Skylands, reached by a portal
        - PresetFolderName: "Sky" # needs no mod
          PortalColor: "blue"
          Other: kept
          GameRules:
            DoFireTick: false
        # The flat one
        - DimensionName: "flat"
          # a world type of the game
          NonOTGWorldType: "flat"
        - DimensionName: "no type, so OTG skips it"

        Settings:
          GenerateStructures: true
          BonusChest: false
        # The end""";

    @TempDir
    Path folder;

    private String save(String text, Consumer<WorldPresetConfig> edit) throws Exception {
        return save(text, null, edit);
    }

    /** @param origins null when the dimensions are the old ones, with new ones behind them */
    private String save(String text, List<Integer> origins, Consumer<WorldPresetConfig> edit) throws Exception {
        Path file = folder.resolve("world.yaml");
        Files.writeString(file, text);
        WorldPresetConfig before = WorldPresetYamlIO.load(file);
        WorldPresetConfig after = before.clone();
        edit.accept(after);
        List<Integer> places = new ArrayList<>(origins != null ? origins : WorldPresetYamlIO.places(after));
        if (origins == null) places.replaceAll(place -> place < before.Dimensions.size() ? place : -1);
        WorldPresetYamlIO.save(file, before, after, places);
        assertEquals(after.toYamlString(), WorldPresetYamlIO.load(file).toYamlString());
        return Files.readString(file);
    }

    private static String replace(String text, String old, String now) {
        assertTrue(text.contains(old), old);
        return text.replace(old, now);
    }

    @ParameterizedTest
    @ValueSource(strings = { "\n", "\r\n" })
    void onlyTheLinesOfEditedValuesChange(String lineEnd) throws Exception {
        String text = WORLD.replace("\n", lineEnd);
        assertEquals(text, save(text, world -> {}));

        String expected = replace(WORLD, "'Old name'", "\"New: \\\"name\\\"\"");
        expected = replace(expected, "\"Hills\"", "\"Lakes\"");
        expected = replace(expected, "Nether: # vanilla", "Nether:\n  PresetFolderName: \"Fire\" # vanilla");
        expected = replace(expected, "  PortalColor: \"blue\"\n", "");
        expected = replace(expected, "    DoFireTick: false\n", "    DoFireTick: true\n    RandomTickSpeed: 5\n");
        expected = replace(expected, "BonusChest: false", "BonusChest: true");
        assertEquals(expected.replace("\n", lineEnd), save(text, world -> {
            world.DisplayName = "New: \"name\"";
            world.Overworld.PresetFolderName = "Lakes";
            world.Nether = new BTEDimension("Fire", 0);
            world.Dimensions.getFirst().PortalColor = null;
            world.Dimensions.getFirst().GameRules.DoFireTick = true;
            world.Dimensions.getFirst().GameRules.RandomTickSpeed = 5;
            world.Settings.BonusChest = true;
        }));
    }

    // The files that come with BTE explain every setting in comments.
    @ParameterizedTest
    @ValueSource(strings = { "Default.yaml", "Example 4.yaml" })
    void filesOfBteKeepTheirComments(String name) throws Exception {
        String text = Files.readString(Path.of(System.getProperty("otg.resourcesDir"), "WorldPresets", name));
        String saved = save(text, world -> {
            world.Description = "New";
            world.End = new BTEDimension("Void", 3);
            world.Dimensions.add(new BTEDimension("Sky", 0));
            world.GameRules = new WorldPresetConfig.GameRules();
            world.GameRules.SpawnRadius = 1;
        });
        List<String> comments = text.lines().filter(line -> line.strip().startsWith("#")).toList();
        assertEquals(comments, saved.lines().filter(line -> line.strip().startsWith("#")).toList());
        assertFalse(saved.contains(": null"));
    }

    @Test
    void anAddedOrRemovedDimensionLeavesTheOthersAlone() throws Exception {
        String added = "- PresetFolderName: \"Caves\"\n  Seed: 7\n";
        String lastFlat = "  NonOTGWorldType: \"flat\"\n";
        assertEquals(replace(WORLD, lastFlat, lastFlat + added), save(WORLD, world -> world.Dimensions.add(new BTEDimension("Caves", 7))));

        String sky = WORLD.substring(WORLD.indexOf("- PresetFolderName: \"Sky\""), WORLD.indexOf("# The flat one"));
        String withoutSky = replace(WORLD, sky, "");
        assertEquals(withoutSky, save(WORLD, List.of(1), world -> world.Dimensions.removeFirst()));
        // The one that stays is edited in the same Save, and one is added.
        assertEquals(replace(withoutSky, lastFlat, lastFlat + "  PortalMob: \"pig\"\n" + added), save(WORLD, List.of(1, -1), world -> {
            world.Dimensions.removeFirst();
            world.Dimensions.getFirst().PortalMob = "pig";
            world.Dimensions.add(new BTEDimension("Caves", 7));
        }));

        // A new one in the place of a removed one does not take its comments and unknown keys.
        String flat = WORLD.substring(WORLD.indexOf("- DimensionName: \"flat\""), WORLD.indexOf("- DimensionName: \"no type"));
        assertEquals(replace(WORLD, flat, added), save(WORLD, List.of(0, -1), world -> world.Dimensions.set(1, new BTEDimension("Caves", 7))));

        String one = "DisplayName: A\nDimensions:\n  # sky\n  - PresetFolderName: Sky\nLast: 1\n";
        String none = "DisplayName: A\nDimensions: []\n  # sky\nLast: 1\n";
        assertEquals(none, save(one, world -> world.Dimensions.clear()));
        assertEquals("DisplayName: A\nDimensions:\n- PresetFolderName: \"Sky\"\n  # sky\nLast: 1\n", save(none, world -> world.Dimensions.add(new BTEDimension("Sky", 0))));
    }

    @Test
    void blocksThatAreNotThereYetComeWithoutEmptyFields() throws Exception {
        assertEquals("DisplayName: A\nDimensions:\n- PresetFolderName: \"Sky\"\nGameRules:\n  KeepInventory: true", save("DisplayName: A", world -> {
            world.GameRules = new WorldPresetConfig.GameRules();
            world.GameRules.KeepInventory = true;
            world.Dimensions.add(new BTEDimension("Sky", 0));
        }));

        Path file = folder.resolve("new.yaml");
        WorldPresetConfig blank = WorldPresetTemplates.blank();
        blank.DisplayName = "B";
        assertTrue(WorldPresetYamlIO.create(file, null, blank));
        assertEquals("Version: 1\nDisplayName: \"B\"\n", Files.readString(file));
    }

    // BTE ignores a slot that has both. With only the preset changed it would go on doing so.
    @Test
    void aBlockWithAMistakeIsWrittenAnew() throws Exception {
        String text = "# A\nDisplayName: A\nNether:\n  PresetFolderName: Fire\n  NonOTGWorldType: flat\n# End\nUnknown: 1\n";
        assertEquals("# A\nDisplayName: A\nNether:\n  PresetFolderName: \"Void\"\n# End\nUnknown: 1\n",
            save(text, world -> world.Nether.PresetFolderName = "Void"));
    }

    @Test
    void aChangeOfTheFileMeanwhileIsKept() throws Exception {
        Path file = folder.resolve("world.yaml");
        Files.writeString(file, WORLD);
        WorldPresetConfig before = WorldPresetYamlIO.load(file);
        WorldPresetConfig after = before.clone();
        after.DisplayName = "New";
        Files.writeString(file, replace(WORLD, "\"Hills\"", "\"Other\""));
        WorldPresetYamlIO.save(file, before, after, WorldPresetYamlIO.places(after));
        assertEquals(replace(replace(WORLD, "\"Hills\"", "\"Other\""), "'Old name'", "\"New\""), Files.readString(file));

        // Which of the dimensions are whose cannot be told any more.
        String changed = replace(WORLD, "\"Sky\"", "\"Clouds\"");
        Files.writeString(file, changed);
        after.Dimensions.removeLast();
        assertTrue(assertThrows(IOException.class, () -> WorldPresetYamlIO.save(file, before, after, List.of(0))).getMessage().contains("outside of the editor"));
        assertEquals(changed, Files.readString(file));

        Files.writeString(file, "- damaged");
        assertThrows(IOException.class, () -> WorldPresetYamlIO.save(file, before, after, List.of(0)));
        assertEquals("- damaged", Files.readString(file));
    }

    @Test
    void aKeyThatIsThereTwiceIsNamed() throws Exception {
        String text = "DisplayName: A\nNether:\n  PresetFolderName: Fire\nNether:\n  Seed: 3\n";
        Path file = folder.resolve("twice.yaml");
        Files.writeString(file, text);
        WorldPresetConfig before = WorldPresetYamlIO.load(file);
        WorldPresetConfig after = before.clone();
        after.Nether = null;
        assertTrue(assertThrows(IOException.class, () -> WorldPresetYamlIO.save(file, before, after, List.of())).getMessage().contains("\"Nether\" is in the file twice"));
        assertEquals(text, Files.readString(file));
    }

    @Test
    void aCloneKeepsTheCommentsButNotTheVersion() throws Exception {
        Path source = Files.createDirectories(folder.resolve("WorldPresets")).resolve("a.yaml");
        Files.writeString(source, "# Mine\nMajorVersion: 1\nMinorVersion: 2\nDisplayName: A\nUnknown: 1\n");
        assertEquals("# Mine\nDisplayName: \"A (copy)\"\nUnknown: 1\n", Files.readString(WorldPresetOperations.cloneFrom(source, folder, "A (copy)")));
    }
}
