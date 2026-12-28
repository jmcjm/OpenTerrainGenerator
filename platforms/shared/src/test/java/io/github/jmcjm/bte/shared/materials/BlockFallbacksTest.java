package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo2.BO2;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.bo4.BO4Data;
import io.github.jmcjm.bte.customobject.bofunctions.BlockFunction;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFile;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.gen.resource.GrassResource;
import io.github.jmcjm.bte.gen.resource.OreResource;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.CompressionUtils;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockFallbacksTest {
    private final ILogger previousLogger = BTELog.getLogger();
    private final List<String> log = new ArrayList<>();
    private final CustomObjectResourcesManager resources = new CustomObjectResourcesManager();

    @TempDir
    Path root;
    private CustomObjectManager objects;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestDimensionPresetLoader.initHeadless(Path.of(System.getProperty("bte.resourcesDir")));
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    @BeforeEach
    void captureLog() {
        ConfigReadLocation.resetReports();
        BTELog.setLogger(new ILogger() {
            @Override public void init(LogLevel level, EnumSet<LogCategory> categories, String presets) { }
            @Override public void log(LogLevel level, LogCategory category, String message) { log.add(message); }
            @Override public boolean isEnabled(LogLevel level, LogCategory category) { return category == LogCategory.MAIN; }
            @Override public boolean canLogForPreset(String presetFolderName) { return true; }
        });
        objects = new CustomObjectManager(true, root, root.resolve(Constants.DIMENSION_PRESETS_FOLDER), resources);
    }

    @AfterEach
    void restoreLogger() {
        BTELog.setLogger(previousLogger);
    }

    private Path preset(String name, String fallbacks) throws Exception {
        Path preset = root.resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(name);
        write(preset.resolve(Constants.LEGACY_WORLD_CONFIG_FILE), "SettingsMode: WriteAll\nWaterBlock: gone:water\n");
        write(preset.resolve("WorldBiomes/Plains.bc"), """
                SurfaceBlock: gone:moss
                SurfaceAndGroundControl: gone:sand:2,minecraft:dirt,1.0
                ReplacedBlocks: (minecraft:gravel,gone:moss)
                Ore(gone:ore:3,5,25,100.0,60,65,gone:rock,minecraft:dirt)
                """);
        if (fallbacks != null) {
            write(preset.resolve(Constants.FALLBACKS_FILE), fallbacks);
        }
        return preset;
    }

    private static void write(Path file, String text) throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private static String block(LocalMaterialData material) {
        return material == null ? "none" : material.getName();
    }

    /** The first rule names nothing else than the block with these data: 1.12.2 compared the text. */
    private static final String RULES = """
            #######
            <BlockFallback(gone:moss,minecraft:stone)>
            BlockFallback(gone:moss,other:moss,minecraft:grass,MOSS_BLOCK,minecraft:stone)
            BlockFallback(gone:ore,minecraft:stone)
            BlockFallback(gone:ore:3,STONE:1)
            BlockFallback(gone:sand:2, minecraft:oak_log[axis=x])
            BlockFallback(Gone:Rock,minecraft:oak_log[axis=x])
            BlockFallback(gone:water,minecraft:lava)
            BlockFallback(minecraft:gravel,minecraft:diamond_block)
            """.replace("MOSS_BLOCK", "minecraft:moss_block");

    @Test
    void presetUsesTheReplacementsAndKeepsItsText() throws Exception {
        Path folder = preset("Old", RULES);
        for (int round = 0; round < 2; round++) {
            DimensionPreset preset = LocalDimensionPresetLoader.loadPreset(folder);
            assertEquals("minecraft:lava", block(preset.getConfig().getBlockSettings().getWaterBlock()));
            BiomeConfig biome = preset.getBiomeConfigList().getFirst();
            assertEquals("minecraft:moss_block", block(biome.getSurfaceSettings().getSurfaceBlock()));
            assertEquals("minecraft:moss_block", block(biome.getSurfaceSettings().getReplacedBlocks().getInstructions().getFirst().getTo()));
            assertTrue(biome.getResourceQueue().stream().anyMatch(OreResource.class::isInstance));

            assertTrue(Files.readString(folder.resolve("WorldConfig.ini")).lines().anyMatch("WaterBlock: gone:water"::equals));
            List<String> lines = Files.readAllLines(folder.resolve("WorldBiomes/Plains.bc"));
            assertTrue(lines.contains("SurfaceBlock: gone:moss"), lines.toString());
            assertTrue(lines.contains("ReplacedBlocks: (minecraft:gravel,gone:moss)"), lines.toString());
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("SurfaceAndGroundControl: gone:sand:2,")), lines.toString());
            assertTrue(lines.stream().anyMatch(line -> line.startsWith("Ore(gone:ore:3,") && line.endsWith(",gone:rock,minecraft:dirt)")), lines.toString());
        }
        assertEquals(RULES, Files.readString(folder.resolve("Fallbacks.ini")));
        assertEquals(1, log.stream().filter(line -> line.contains("gone:moss") && line.contains("minecraft:moss_block")).count(), log.toString());
        assertTrue(log.stream().noneMatch(line -> line.contains("minecraft:gravel") || line.contains("Unknown")), log.toString());
    }

    // An entry of a block list matches what the replacement would match if the preset named it.
    @Test
    void sourceBlocksMatchTheReplacement() throws Exception {
        Path folder = preset("Old", RULES);
        MaterialSet set = new MaterialSet();
        try (BlockFallbacks.Scope ignored = BlockFallbacks.load(folder).enter()) {
            set.parseAndAdd("gone:rock");
            set.parseAndAdd("gone:moss");
        }
        SharedMaterialReader reader = new SharedMaterialReader();
        assertTrue(set.contains(reader.readMaterial("minecraft:oak_log[axis=x]")));
        assertFalse(set.contains(reader.readMaterial("minecraft:oak_log[axis=y]")));
        assertTrue(set.contains(reader.readMaterial("minecraft:moss_block")));
        assertEquals("gone:rock,gone:moss", set.toString());
    }

    // minecraft:grass is refused because it has two meanings. A rule says which one the author wants.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "minecraft:grass | BlockFallback(minecraft:grass,minecraft:short_grass) | minecraft:short_grass",
        "gone:a:3 | BlockFallback(gone:a,minecraft:stone) | none",
        "gone:a[facing=east] | BlockFallback(gone:a,minecraft:stone) | minecraft:stone",
        "gone:a | BlockFallback(gone:a[facing=east],minecraft:stone) | none",
        "gone:a[facing=east,half=top] | BlockFallback(gone:a[facing=west],minecraft:stone) | none",
        "gone:a[facing=east,half=top,lit=true] | BlockFallback(gone:a,minecraft:stone);BlockFallback(gone:a[lit=true, facing=east],minecraft:dirt);BlockFallback(gone:a[half=top],minecraft:sand) | minecraft:dirt",
        "gone:a[facing=east,half=top] | BlockFallback(gone:a[half=top],minecraft:sand);BlockFallback(gone:a[facing=east],minecraft:dirt) | minecraft:sand",
        "gone:a[facing=north, lit=true] | BlockFallback(gone:a[facing=north,lit=true],minecraft:stone) | minecraft:stone",
        "gone:a | BlockFallback(gone:a,minecraft:oak_stairs[facing=east,half=top]) | minecraft:oak_stairs[facing=east,half=top,shape=straight,waterlogged=false]",
        "gone:a:3 | BlockFallback(gone:a,minecraft:dirt);BlockFallback(gone:a:3,STONE:1) | minecraft:granite",
        "gone:a | BlockFallback(gone:a,other:b);BlockFallback(gone:a,minecraft:stone) | minecraft:stone",
        "gone:a | BlockFallback(gone:a,other:b);BlockFallback(other:b,minecraft:stone) | none",
        "gone:a | BlockFallback(gone:a,minecraft:grass) | none",
    })
    void ruleNamesABlockAsThePresetWritesIt(String written, String rule, String expected) throws Exception {
        preset("Old", rule.replace(';', '\n'));
        write(root.resolve("GlobalObjects/Thing.bo3"), "SettingsMode: WriteAll\nBlock(0,0,0," + written + ")\n");
        assertEquals(expected.equals("none") ? List.of() : List.of(expected), blocks("Thing", "Old").stream().map(LocalMaterialData::getName).toList());
        assertTrue(Files.readString(root.resolve("GlobalObjects/Thing.bo3")).contains("(0,0,0," + written + ")"));
    }

    // Both presets use the object of GlobalObjects, in either order, and each one gets its own blocks.
    @ParameterizedTest
    @ValueSource(strings = {"A,B,None", "None,B,A"})
    void globalObjectFollowsThePresetThatUsesIt(String order) throws Exception {
        preset("A", "BlockFallback(gone:moss,minecraft:stone)\n");
        preset("B", "BlockFallback(gone:moss,minecraft:dirt)\n");
        preset("None", null);
        write(root.resolve("GlobalObjects/Two.bo2"), "[META]\nversion=2.0\n[DATA]\n0,0,0:gone:moss\n0,0,1:minecraft:sand\n");
        write(root.resolve("GlobalObjects/Three.bo3"), "SettingsMode: WriteAll\nBlock(0,0,0,gone:moss)\nBlock(0,1,0,minecraft:sand)\n");
        write(root.resolve("GlobalObjects/Parent.bo4"), "SettingsMode: WriteAll\nBlock(0,0,0,gone:moss)\nBlock(0,1,0,minecraft:sand)\n");
        write(root.resolve("GlobalObjects/Four.bo4"), "SettingsMode: WriteAll\nInheritBO3: Parent\n");
        for (int round = 0; round < 2; round++) {
            for (String preset : order.split(",")) {
                List<String> expected = switch (preset) {
                    case "A" -> List.of("minecraft:sand", "minecraft:stone");
                    case "B" -> List.of("minecraft:dirt", "minecraft:sand");
                    default -> List.of("minecraft:sand");
                };
                for (String name : List.of("Two", "Three", "Four")) {
                    assertEquals(expected, blocks(name, preset).stream().map(LocalMaterialData::getName).sorted().toList(), preset + " " + name);
                }
            }
        }
        assertTrue(Files.readString(root.resolve("GlobalObjects/Three.bo3")).contains("(0,0,0,gone:moss)"));
        assertTrue(Files.readString(root.resolve("GlobalObjects/Parent.bo4")).contains("(0,0,0,gone:moss)"));
    }

    // The blocks of a .BO4Data are read when it spawns. It names gone:moss apart from the stone that replaces it.
    @Test
    void bo4DataKeepsTheTextOfThePreset() throws Exception {
        Path preset = preset("Old", "BlockFallback(gone:moss,minecraft:stone)\n");
        write(preset.resolve("WorldObjects/Hut.bo4"), "Block(0,0,0,gone:moss)\nBlock(0,1,0,minecraft:stone)\nRandomBlock(1,0,0,minecraft:stone,50,gone:moss,100)\n");
        BO4 hut = (BO4) object("Hut", "Old");
        BO4Data.generateBO4Data(hut.getConfig(), "Old", root, objects, BTEMaterialReader.get(), resources, mod -> false);

        for (String replacement : List.of("minecraft:stone", "minecraft:dirt")) {
            write(preset.resolve(Constants.FALLBACKS_FILE), "BlockFallback(gone:moss," + replacement + ")\n");
            objects.reloadCustomObjectFiles();
            List<LocalMaterialData> blocks = blocks("Hut", "Old");
            assertEquals(List.of(replacement, "minecraft:stone"), blocks.subList(0, 2).stream().map(LocalMaterialData::getName).toList());
            assertEquals(3, ((BO4) object("Hut", "Old")).getConfig().getBlockFunctions("Old", root, objects, BTEMaterialReader.get(), resources, mod -> false).length);
        }
    }

    // The author has the mod, so BTE wrote every state of the block into the file.
    @Test
    void ruleWithStatesCountsForBo4DataMadeWithTheMod() throws Exception {
        Path preset = preset("Old", "BlockFallback(minecrafd:oak_stairs[facing=east],minecraft:stone)\n");
        write(preset.resolve("WorldObjects/Hut.bo4"), "Block(0,0,0,minecraft:oak_stairs[facing=east])\n");
        BO4Data.generateBO4Data(((BO4) object("Hut", "Old")).getConfig(), "Old", root, objects, BTEMaterialReader.get(), resources, mod -> false);
        Path data = preset.resolve("WorldObjects/Hut.BO4Data");
        String text = new String(CompressionUtils.decompress(Files.readAllBytes(data)), StandardCharsets.ISO_8859_1);
        assertTrue(text.contains("minecraft:oak_stairs[facing=east,half="), text);
        Files.write(data, CompressionUtils.compress(text.replace("minecraft:oak", "minecrafd:oak").getBytes(StandardCharsets.ISO_8859_1)));
        objects.reloadCustomObjectFiles();
        assertEquals(List.of("minecraft:stone"), blocks("Hut", "Old").stream().map(LocalMaterialData::getName).toList());
    }

    // The old syntax Grass(id,data,...). A rule for the id alone does not count, so the line stays out and is kept.
    @ParameterizedTest
    @CsvSource({"gone:plant:3, true", "gone:plant, false"})
    void grassWithSeparateDataKeepsIt(String source, boolean placed) throws Exception {
        Path folder = preset("Old", "BlockFallback(" + source + ",minecraft:poppy)\n");
        write(folder.resolve("WorldBiomes/Plains.bc"), "Grass(gone:plant,3,20,100.0,minecraft:dirt)\n");
        for (int round = 0; round < 2; round++) {
            BiomeConfig biome = LocalDimensionPresetLoader.loadPreset(folder).getBiomeConfigList().getFirst();
            assertEquals(placed, biome.getResourceQueue().stream().anyMatch(GrassResource.class::isInstance));
            List<String> lines = Files.readAllLines(folder.resolve("WorldBiomes/Plains.bc"));
            assertTrue(lines.contains("Grass(gone:plant,3,20,100.0,minecraft:dirt)"), lines.toString());
        }
    }

    private CustomObject object(String name, String preset) {
        return objects.getGlobalObjects().getObjectByName(name, preset, root, objects, BTEMaterialReader.get(), resources, mod -> false);
    }

    private List<LocalMaterialData> blocks(String name, String preset) {
        CustomObject object = object(name, preset);
        CustomObjectConfigFile config = switch (object) {
            case BO2 bo2 -> bo2;
            case BO3 bo3 -> bo3.getConfig();
            case BO4 bo4 -> bo4.getConfig();
            default -> throw new AssertionError(object);
        };
        BlockFunction<?>[] blocks = config.getBlockFunctions(preset, root, objects, BTEMaterialReader.get(), resources, mod -> false);
        return Arrays.stream(blocks).map(block -> block.material).toList();
    }
}
