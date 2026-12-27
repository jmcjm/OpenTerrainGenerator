package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Addition;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Kind;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Line;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Target;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource.NamedObject;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// An edit changes its own line in the file and nothing else, and worldgen then reads the same objects as the editor shows.
class BiomeObjectsTest {

    // Comments between the lines, two sections of lines, spaces, CRLF and no line break at the end
    private static final String BIOME = String.join("\r\n",
        "ConfigVersion: 3",
        "# Resources",
        "  CustomObject(Rock, Bush,Log)  ",
        "# Trees",
        "Tree(10, Oak1, 20, Birch, 100, minecraft:dirt, true, 3)",
        "Ore(minecraft:coal_ore,10,5,100,0,60,minecraft:stone)",
        "",
        "# Structures",
        "CustomStructure(Tower,0.5)",
        "BiomeHeight: 0.1",
        "# Saplings",
        "Sapling(Oak,Oak1,50,Oak2,100)",
        "# The end");

    @TempDir
    Path preset;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Rock  | '  CustomObject(Rock, Bush,Log)  '                       | '  CustomObject(Bush,Log)  '",
        "Bush  | 'CustomObject(Rock, Bush,Log)'                           | 'CustomObject(Rock,Log)'",
        "Log   | 'CustomObject(Rock, Bush,Log)'                           | 'CustomObject(Rock, Bush)'",
        "Birch | 'Tree(10, Oak1, 20, Birch, 100, minecraft:dirt, true, 3)' | 'Tree(10, Oak1, 20, minecraft:dirt, true, 3)'",
        "Oak2  | 'Sapling(Oak,Oak1,50,Oak2,100)'                          | 'Sapling(Oak,Oak1,50)'",
        "Tower | 'CustomStructure(Tower,0.5)⏎'                          | ''",
    })
    void removeTakesOneObject(String object, String before, String after) throws Exception {
        assertEdit(lines(before), lines(after), (entries, parser) -> {
            Line line = BiomeObjects.read(entries, parser).stream()
                .filter(l -> l.objects().stream().anyMatch(o -> o.name().equals(object))).findFirst().orElseThrow();
            return BiomeObjects.remove(entries, line, named(line, object));
        });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "CUSTOM_OBJECT    | new | 'Log)  ⏎'      | 'Log)  ⏎CustomObject(New)⏎'",
        "CUSTOM_OBJECT    | old | 'Bush,Log)'       | 'Bush,Log, New)'",
        "TREE             | new | 'true, 3)⏎'    | 'true, 3)⏎Tree(4,New,30)⏎'",
        "TREE             | old | '20, Birch, 100'  | '20, New, 30, Birch, 100'",
        "CUSTOM_STRUCTURE | old | '(Tower,0.5)'     | '(Tower,0.5,New,30)'",
        "SAPLING          | old | '50,Oak2,100)'    | '50,New,30,Oak2,100)'",
        "SAPLING          | new | '50,Oak2,100)⏎' | '50,Oak2,100)⏎Sapling(All,New,30)⏎'",
    })
    void addPutsOneObject(Kind kind, String where, String before, String after) throws Exception {
        assertEdit(lines(before), lines(after), (entries, parser) -> {
            Target target = BiomeObjects.targets(entries, kind, parser).stream()
                .filter(t -> (t.entry() == null) == where.equals("new")).findFirst().orElseThrow();
            Addition addition = BiomeObjects.add(entries, kind, target, "New", "30", "4", parser);
            assertEquals(null, addition.error());
            return addition.entries();
        });
    }

    // BTE reads the objects of a BO3 preset from its last CustomStructure line only.
    @Test
    void secondStructureLineIsMarkedAndNotOffered() throws Exception {
        BiomeLineParser parser = parser();
        List<ResourceEntry> entries = Stream.of("CustomStructure(A,1)", "CustomStructure(B,1)").map(ResourceEntry::new).toList();

        assertEquals(List.of(true, false), BiomeObjects.read(entries, parser).stream().map(line -> line.unused() != null).toList());
        assertEquals(List.of(entries.get(1)), BiomeObjects.targets(entries, Kind.CUSTOM_STRUCTURE, parser).stream().map(Target::entry).toList());
    }

    // With BO4 structures chance 0 lets only the branches of a structure into the biome.
    @ParameterizedTest
    @CsvSource({"BO3, 0, false", "BO3, 0.5, true", "BO4, 0, true"})
    void onlyBo4StructuresTakeChanceZero(String type, String chance, boolean accepted) throws Exception {
        BiomeLineParser parser = parser("CustomStructureType: " + type);
        Target target = BiomeObjects.targets(List.of(), Kind.CUSTOM_STRUCTURE, parser).getFirst();

        Addition addition = BiomeObjects.add(List.of(), Kind.CUSTOM_STRUCTURE, target, "New", chance, "", parser);

        assertEquals(accepted, addition.error() == null);
    }

    @Test
    void linesBteCannotReadStayVisible() throws Exception {
        List<ResourceEntry> entries = Stream.of("Tree(5)", "CustomObject()", "Ore(broken)", "ReplacedBlocks: (GRASS,DIRT)").map(ResourceEntry::new).toList();

        List<Line> lines = BiomeObjects.read(entries, parser());

        assertEquals(List.of("Tree(5)", "CustomObject()"), lines.stream().map(line -> line.entry().getLine()).toList());
        assertTrue(lines.get(0).error() != null);
        assertEquals("UseWorld", lines.get(1).objects().getFirst().name());
    }

    private static String lines(String text) {
        return text.replace("⏎", "\r\n");
    }

    private interface Edit {
        List<ResourceEntry> apply(List<ResourceEntry> entries, BiomeLineParser parser);
    }

    private void assertEdit(String before, String after, Edit edit) throws Exception {
        assertEquals(2, (BIOME + " ").split(Pattern.quote(before)).length, "the test names one place");
        BiomeLineParser parser = parser();
        Path file = Files.createDirectories(preset.resolve("Biomes")).resolve("Hills.bc");
        Files.writeString(file, BIOME);
        ConfigLoader.LoadResult loaded = ConfigLoader.load(file, Map.of());
        List<ResourceEntry> entries = edit.apply(loaded.resourceQueueLines().stream().map(ResourceEntry::new).toList(), parser);

        ConfigWriter.saveWithResources(file, loaded.properties(), entries);

        assertEquals(BIOME.replace(before, after), Files.readString(file));
        assertEquals(shown(entries, parser), generated());
    }

    private static List<String> shown(List<ResourceEntry> entries, BiomeLineParser parser) {
        return BiomeObjects.read(entries, parser).stream().flatMap(line -> line.objects().stream())
            .map(o -> o.name() + " " + o.chance()).sorted().toList();
    }

    private List<String> generated() {
        BiomeSettings biome = BiomeConfigLoader.loadBiomeConfigs(preset, presetConfig()).getFirst();
        return Stream.concat(biome.getResourceQueue().stream(), biome.getResourceSettings().getSaplingGrowers().values().stream())
            .filter(IObjectNamingResource.class::isInstance)
            .flatMap(resource -> ((IObjectNamingResource) resource).getNamedObjects().stream())
            .map(o -> o.name() + " " + o.chance()).sorted().toList();
    }

    private static NamedObject named(Line line, String name) {
        return line.objects().stream().filter(o -> o.name().equals(name)).findFirst().orElseThrow();
    }

    private BiomeLineParser parser(String... settings) throws Exception {
        Files.writeString(preset.resolve("DimensionPresetConfig.ini"),
            "ConfigVersion: 3\nSettingsMode: WriteDisable\n" + String.join("\n", settings));
        return new BiomeLineParser("Hills", preset.resolve("Biomes/Hills.bc"), presetConfig());
    }

    private DimensionPresetConfig presetConfig() {
        return DimensionPresetConfigLoader.loadPresetConfig(preset);
    }
}
