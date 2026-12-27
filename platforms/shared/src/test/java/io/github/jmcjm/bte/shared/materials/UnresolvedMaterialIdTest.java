package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.preset.BlockSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.bo3.BO3Loader;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.bo4.BO4Loader;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.exceptions.AmbiguousMaterialException;
import io.github.jmcjm.bte.exceptions.UnknownMaterialException;
import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.gen.resource.GrassResource;
import io.github.jmcjm.bte.gen.resource.OreResource;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.shared.portals.WorldPresetPortalResolver;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// A block id that does not resolve (minecraft:grass, or a block of a mod that is not installed) is skipped where
// it stands, never placed or saved as another block, and its text survives every write-back.
class UnresolvedMaterialIdTest {

    private static final String MISSING = "othermod:moss_block";

    private final ILogger previousLogger = BTELog.getLogger();

    @TempDir
    Path dir;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    @AfterEach
    void restoreLogger() {
        BTELog.setLogger(previousLogger);
    }

    private static LocalMaterialData material(String id) throws Exception {
        return new SharedMaterialReader().readMaterial(id);
    }

    @Test
    void unknownIdIsRefusedAndAirStaysAir() throws Exception {
        assertThrows(UnknownMaterialException.class, () -> material(MISSING));
        assertThrows(UnknownMaterialException.class, () -> material("minecraft:no_such_block"));
        assertThrows(AmbiguousMaterialException.class, () -> material("minecraft:grass"));
        for (String air : List.of("AIR", "air", "minecraft:air", "0")) {
            assertSame(Blocks.AIR, ((SharedMaterialData) material(air)).getState().getBlock(), air);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"minecraft:grass", MISSING})
    void resourceThatPlacesTheIdIsRefused(String id) {
        assertThrows(UnresolvedMaterialException.class,
            () -> new GrassResource(null, List.of(id, "NotGrouped", "10", "100.0", "minecraft:grass_block")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"minecraft:grass", MISSING})
    void sourceListEntryIsSkippedAndWrittenBack(String id) throws Exception {
        OreResource ore = new OreResource(null,
            List.of("minecraft:stone", "5", "25", "100.0", "60", "65", id, "minecraft:dirt"));
        assertTrue(ore.toString().endsWith("," + id + ",minecraft:dirt)"), ore.toString());

        MaterialSet set = new MaterialSet();
        set.parseAndAdd(id);
        set.parseAndAdd("minecraft:dirt");
        assertTrue(set.contains(material("minecraft:dirt")));
        assertFalse(set.contains(material("minecraft:grass_block")));
        assertFalse(set.contains(material("minecraft:air")));
        assertEquals(id + ",minecraft:dirt", set.rotate().toString());
    }

    // Chained instructions depend on their order, so a skipped one is written back where it stood.
    @Test
    void replacedBlocksInstructionIsSkippedAndWrittenBackInPlace() throws Exception {
        String setting = "(minecraft:stone,minecraft:dirt),(minecraft:dirt," + MISSING + "),(minecraft:gravel,minecraft:sand)";
        ReplaceBlockMatrix matrix = new ReplaceBlockMatrix(setting);
        assertEquals(2, matrix.getInstructions().size());
        assertEquals(setting, matrix.toString());
    }

    // Settings fall back for generation (a list setting loses only the bad entry) and are written back as written,
    // through the loaders that run on every preset load. A line the author deletes or changes stays that way.
    @Test
    void settingsKeepTheirTextThroughTheLoaders() throws Exception {
        Path preset = dir.resolve("Preset");
        Path ini = preset.resolve(Constants.DIMENSION_PRESET_CONFIG_FILE);
        Path bc = preset.resolve(Constants.BIOMES_FOLDER).resolve("Plains.bc");
        Files.createDirectories(bc.getParent());
        List<String> iniLines = List.of(
            "WaterBlock: othermod:water",
            "DefaultStoneBlock: minecraft:grass",
            "PortalBlocks: " + MISSING + ", minecraft:obsidian");
        List<String> bcLines = List.of(
            "SurfaceBlock: minecraft:grass",
            "GroundBlock: " + MISSING,
            "SurfaceAndGroundControl: minecraft:sand,minecraft:sandstone,-0.5," + MISSING + ",minecraft:dirt,1.0",
            "ReplacedBlocks: (minecraft:stone,minecraft:dirt),(minecraft:dirt," + MISSING + ")",
            "Grass(" + MISSING + ",NotGrouped,10,100.0,minecraft:grass_block)");
        Files.write(ini, iniLines);
        Files.write(bc, bcLines);

        String previousIni = null;
        String previousBc = null;
        for (int round = 0; round < 3; round++) {
            DimensionPresetConfig config = loadPreset(preset);
            assertSame(BlockSettings.WATER_BLOCK.getDefaultValue(), config.getBlockSettings().getWaterBlock());
            assertEquals(1, config.getPortalSettings().getPortalBlocks().size());

            String iniText = Files.readString(ini);
            String bcText = Files.readString(bc);
            assertHasLines(iniText, iniLines, "round " + round);
            assertHasLines(bcText, bcLines, "round " + round);
            if (previousIni != null) {
                assertEquals(previousIni, iniText);
                assertEquals(previousBc, bcText);
            }
            previousIni = iniText;
            previousBc = bcText;
        }

        replaceLine(ini, "WaterBlock:", null);
        replaceLine(ini, "PortalBlocks:", "PortalBlocks: othermod:portal");
        replaceLine(bc, "GroundBlock:", null);
        replaceLine(bc, "SurfaceBlock:", "SurfaceBlock: minecraft:sand");
        replaceLine(bc, "SurfaceAndGroundControl:", "SurfaceAndGroundControl: othermod:sand,minecraft:sandstone,-0.5");
        for (int round = 0; round < 2; round++) {
            loadPreset(preset);
            String iniText = Files.readString(ini);
            String bcText = Files.readString(bc);
            assertHasLines(iniText, List.of("WaterBlock: minecraft:water", "PortalBlocks: othermod:portal",
                "DefaultStoneBlock: minecraft:grass"), "after edit");
            assertHasLines(bcText, List.of("GroundBlock: minecraft:dirt", "SurfaceBlock: minecraft:sand",
                "SurfaceAndGroundControl: othermod:sand,minecraft:sandstone,-0.5"), "after edit");
            assertFalse(iniText.contains("othermod:water"), iniText);
            assertFalse(bcText.contains("GroundBlock: " + MISSING), bcText);
            assertFalse(bcText.contains("minecraft:dirt,1.0"), bcText);
        }
    }

    private static DimensionPresetConfig loadPreset(Path preset) {
        DimensionPresetConfig config = DimensionPresetConfigLoader.loadPresetConfig(preset);
        BiomeConfigLoader.loadBiomeConfigs(preset, config);
        return config;
    }

    private static void assertHasLines(String text, List<String> lines, String when) {
        for (String line : lines) {
            assertTrue(text.lines().anyMatch(line::equals), when + " lost " + line + "\n" + text);
        }
    }

    private static void replaceLine(Path file, String prefix, String replacement) throws Exception {
        List<String> lines = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            if (!line.startsWith(prefix)) {
                lines.add(line);
            } else if (replacement != null) {
                lines.add(replacement);
            }
        }
        Files.write(file, lines);
    }

    // 48f25fd05: a BO3 line that fails to parse survives repeated saves, once, with one INVALID comment.
    @Test
    void bo3LinesThatFailToParseSurviveSaveRounds() throws Exception {
        Path file = dir.resolve("Obj.bo3");
        List<String> badLines = List.of(
            "Block(0,1,0," + MISSING + ")",
            "Block(0,2,0,minecraft:grass)",
            "RandomBlock(0,3,0,minecraft:stone,50," + MISSING + ",100)");
        List<String> lines = new ArrayList<>(List.of(
            "SettingsMode: WriteAll",
            "SourceBlocks: minecraft:air," + MISSING,
            "Block(0,0,0,minecraft:stone)",
            "BlockCheck(0,-1,0,minecraft:dirt," + MISSING + ")"));
        lines.addAll(badLines);
        Files.write(file, lines);

        CustomObjectResourcesManager functions = new CustomObjectResourcesManager();
        new BO3Loader(functions);
        String previous = null;
        for (int round = 0; round < 3; round++) {
            assertTrue(new BO3("Obj", file.toFile()).onEnable("Test", dir, null, BTEMaterialReader.get(), functions, null));

            String text = Files.readString(file);
            for (String bad : badLines) {
                assertEquals(1, text.lines().filter(bad::equals).count(), "round " + round + ": " + bad + "\n" + text);
            }
            assertEquals(badLines.size(), text.lines().filter(l -> l.startsWith("## INVALID")).count(), text);
            assertTrue(text.contains("B(0,0,0,minecraft:stone)"), text);
            assertTrue(text.lines().anyMatch(l -> l.startsWith("SourceBlocks:") && l.contains(MISSING)), text);
            assertTrue(text.contains("BlockCheck(0,-1,0,minecraft:dirt," + MISSING + ")"), text);
            if (previous != null && round > 1) {
                assertEquals(previous, text);
            }
            previous = text;
        }

        replaceLine(file, "SourceBlocks:", null);
        replaceLine(file, "BlockCheck(", "BlockCheck(0,-1,0,othermod:dirt)");
        for (int round = 0; round < 2; round++) {
            assertTrue(new BO3("Obj", file.toFile()).onEnable("Test", dir, null, BTEMaterialReader.get(), functions, null));
            String text = Files.readString(file);
            assertFalse(text.contains("minecraft:air," + MISSING), text);
            assertHasLines(text, List.of("BlockCheck(0,-1,0,othermod:dirt)"), "after edit");
            assertFalse(text.contains("BlockCheck(0,-1,0,minecraft:dirt"), text);
        }
    }

    @Test
    void bo4SettingsAndLinesSurviveSaveRounds() throws Exception {
        Path file = dir.resolve("Obj.bo4");
        List<String> keptLines = List.of(
            "ReplaceAbove: " + MISSING,
            "SmoothingSurfaceBlock: minecraft:grass",
            "Block(0,1,0," + MISSING + ")",
            "RandomBlock(0,2,0,minecraft:stone,50," + MISSING + ",100)");
        List<String> lines = new ArrayList<>(List.of("SettingsMode: WriteAll", "Block(0,0,0,minecraft:stone)"));
        lines.addAll(keptLines);
        Files.write(file, lines);

        CustomObjectResourcesManager functions = new CustomObjectResourcesManager();
        new BO4Loader(functions);
        String previous = null;
        for (int round = 0; round < 3; round++) {
            saveBo4(file, functions);
            String text = Files.readString(file);
            assertHasLines(text, keptLines, "round " + round);
            if (previous != null && round > 1) {
                assertEquals(previous, text);
            }
            previous = text;
        }

        replaceLine(file, "ReplaceAbove:", null);
        replaceLine(file, "SmoothingSurfaceBlock:", "SmoothingSurfaceBlock: othermod:moss");
        for (int round = 0; round < 2; round++) {
            saveBo4(file, functions);
            String text = Files.readString(file);
            assertFalse(text.contains("ReplaceAbove: " + MISSING), text);
            assertHasLines(text, List.of("SmoothingSurfaceBlock: othermod:moss"), "after edit");
        }
    }

    private void saveBo4(Path file, CustomObjectResourcesManager functions) {
        assertTrue(new BO4("Obj", file.toFile(), null).onEnable("Test", dir, null, BTEMaterialReader.get(), functions, null));
    }

    private List<String> captureWarningsAndErrors() {
        List<String> messages = new ArrayList<>();
        BTELog.setLogger(new ILogger() {
            @Override public void init(LogLevel level, EnumSet<LogCategory> categories, String presets) { }
            @Override public void log(LogLevel level, LogCategory category, String message) {
                if (level == LogLevel.ERROR || level == LogLevel.WARN) messages.add(message);
            }
            @Override public boolean isEnabled(LogLevel level, LogCategory category) { return category == LogCategory.MAIN; }
            @Override public boolean canLogForPreset(String presetFolderName) { return true; }
        });
        return messages;
    }

    // Portal blocks of a WorldPreset are read once when it loads, not on every block a player uses.
    @Test
    void worldPresetPortalBlocksAreReadOnceUnderTheirFile() {
        ConfigReadLocation.resetReports();
        List<String> messages = captureWarningsAndErrors();
        WorldPresetConfig config = new WorldPresetConfig();
        WorldPresetConfig.BTEDimension dimension = new WorldPresetConfig.BTEDimension("Preset", 0);
        dimension.PortalBlocks = "othermod:portal, minecraft:obsidian";
        WorldPresetConfig.BTEDimension unresolved = new WorldPresetConfig.BTEDimension("Other", 0);
        unresolved.PortalBlocks = "othermod:portal";
        config.Dimensions = List.of(dimension, unresolved);

        var blocks = WorldPresetPortalResolver.readPortalBlocks(config, Path.of("Portals.yaml"), new SharedMaterialReader());

        assertEquals(List.of("minecraft:obsidian"), blocks.get(dimension).stream().map(LocalMaterialData::getName).toList());
        assertFalse(blocks.containsKey(unresolved));
        assertEquals(1, messages.size(), messages.toString());
        assertTrue(messages.get(0).contains("othermod:portal in Portals.yaml"), messages.get(0));
    }

    @Test
    void loggedOncePerFileAndIdWithLineAndAdvice() throws Exception {
        List<String> errors = captureWarningsAndErrors();

        SharedMaterialReader reader = new SharedMaterialReader();
        for (String file : List.of("LogA.bc", "LogA.bc", "LogB.bo3")) {
            for (String id : List.of("minecraft:grass", "Minecraft:Grass", MISSING)) {
                Object previous = ConfigReadLocation.enter(file, 12);
                try {
                    assertThrows(UnresolvedMaterialException.class, () -> reader.readMaterial(id));
                } finally {
                    ConfigReadLocation.restore(previous);
                }
            }
        }

        assertEquals(4, errors.size(), errors.toString());
        assertTrue(errors.get(0).contains("Ambiguous block id minecraft:grass in LogA.bc on line 12"), errors.get(0));
        assertTrue(errors.get(0).contains("minecraft:short_grass for the plant or minecraft:grass_block for the block"), errors.get(0));
        assertTrue(errors.get(1).contains("Unknown block id " + MISSING + " in LogA.bc on line 12"), errors.get(1));
        assertTrue(errors.get(2).contains("LogB.bo3"), errors.get(2));
    }
}
