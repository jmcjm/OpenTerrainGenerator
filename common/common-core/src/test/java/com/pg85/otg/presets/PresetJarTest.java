package com.pg85.otg.presets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.loader.WorldPresetConfigLoader;
import com.pg85.otg.test.engine.TestLogger;
import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.util.logging.LogLevel;

/** Preset jars, unpacked into an OTG folder the way a start of the game does it. */
class PresetJarTest {
    private static final String BIOME = "DimensionPresets/My Preset/Biomes/Plains.bc";
    private static final String WORLD = "WorldPresets/MyWorld.yaml";

    @TempDir
    Path work;
    private Path otgFolder;
    private final List<String> problems = new ArrayList<>();

    @BeforeEach
    void createOtgFolder() throws IOException {
        this.otgFolder = Files.createDirectory(this.work.resolve("otg"));
    }

    @Test
    void theVersionOfEachPresetDecides() throws Exception {
        // installed preset, world | preset, world in the jar | preset, world afterwards | warnings
        String[][] rows = {
            { "-", "-", "0.1", "0.1", "0.1", "0.1", "0" },
            { "0.1", "0.1", "0.1", "0.1", "0.1", "0.1", "0" },
            { "0.2", "0.2", "0.1", "0.1", "0.2", "0.2", "0" },
            { "0.1", "0.2", "0.2", "0.1", "0.2", "0.2", "0" },
            { "0.2", "0.1", "0.1", "0.2", "0.2", "0.2", "0" },
            { "0.9", "0.9", "1.0", "1.0", "1.0", "1.0", "2" },
            { "1.0", "1.0", "0.99", "0.99", "1.0", "1.0", "0" },
            { "-", "-", "-", "0.1", "-", "0.1", "0" },
            { "-", "0.1", "-", "0.2", "-", "0.2", "0" },
            { "0.1", "none", "0.2", "0.2", "0.2", "none", "1" },
        };
        for (String[] row : rows) {
            this.otgFolder = Files.createTempDirectory(this.work, "otg");
            start(jar("installed.jar", row[0], row[1]));
            start(jar("new.jar", row[2], row[3]));
            assertEquals(List.of(row[4], row[5], row[6]), List.of(installed(BIOME), installed(WORLD), "" + this.problems.size()),
                    () -> String.join(" ", row) + this.problems);
        }
    }

    @Test
    void anUpdateKeepsAddedFilesAndTheSameVersionKeepsEdits() throws Exception {
        start(jar("a.jar", "0.1", "0.1"));
        write(BIOME, "edited");
        write("DimensionPresets/My Preset/Biomes/Added.bc", "added");
        start(jar("a.jar", "0.1", "0.1"));
        assertEquals("edited", read(BIOME));

        start(jar("a.jar", "0.2", "0.1"));
        assertEquals("0.2", read(BIOME));
        assertEquals("added", read("DimensionPresets/My Preset/Biomes/Added.bc"));
    }

    @Test
    void aBannerIsInstalledWithItsPreset() throws Exception {
        start(file("banner.jar", jarBytes("resources/WorldPresets/MyWorld.yaml", versionLines("0.1"), "resources/WorldPresets/banners/MyWorld.png", "world",
                "resources/DimensionPresets/My Preset/DimensionPresetConfig.ini", versionLines("0.1"), "resources/DimensionPresets/My Preset/banner.png", "dimension")));
        assertEquals("world", read("WorldPresets/MyWorld.banner.png"));
        assertEquals("dimension", read("DimensionPresets/My Preset/banner.png"));
        assertEquals(List.of(), this.problems);
    }

    @Test
    void theEditorKeepsTheVersionOfAWorldPreset() throws Exception {
        start(jar("a.jar", "0.1", "1.2"));
        WorldPresetConfig config = WorldPresetConfigLoader.fromYamlString(read(WORLD)).clone();
        write(WORLD, config.toYamlString());
        start(jar("a.jar", "0.1", "1.1"));
        assertEquals(List.of(), this.problems);
        start(jar("a.jar", "0.1", "1.3"));
        assertEquals("1.3", installed(WORLD));

        config.MajorVersion = null;
        config.MinorVersion = null;
        write(WORLD, config.toYamlString());
        start(jar("a.jar", "0.1", "1.4"));
        assertEquals(1, this.problems.size(), this.problems::toString);
    }

    /** Up to 0.4 these files had no version, and OTG wrote them whenever it wrote DefaultPreset. */
    @Test
    void worldPresetsOfOTGFollowDefaultPresetUntilTheyHaveAVersion() throws Exception {
        unpack(otgJar("0.30", "none"), List.of());
        write("WorldPresets/Default.yaml", "Version: 1 # edited");
        unpack(otgJar("0.30", "0.1"), List.of());
        assertEquals("Version: 1 # edited", read("WorldPresets/Default.yaml"));

        Files.delete(this.otgFolder.resolve("WorldPresets/Default.yaml"));
        unpack(otgJar("0.30", "0.1"), List.of());
        assertFalse(Files.exists(this.otgFolder.resolve("WorldPresets/Default.yaml")));

        write("WorldPresets/Default.yaml", "Version: 1 # from 0.4");
        unpack(otgJar("0.31", "0.1"), List.of());
        assertEquals("0.1", installed("WorldPresets/Default.yaml"));
        unpack(otgJar("0.31", "0.2"), List.of());
        assertEquals("0.2", installed("WorldPresets/Default.yaml"));
        assertEquals(List.of(), this.problems);
    }

    @Test
    void theNewerOfTwoJarsWithTheSamePresetWins() throws Exception {
        start(jar("a.jar", "0.3", "0.2"), jar("b.jar", "0.2", "0.3"));
        assertEquals("0.3", installed(BIOME));
        assertEquals("0.3", installed(WORLD));
        assertEquals(2, this.problems.size(), this.problems::toString);
    }

    @Test
    void badJarsLeaveTheInstalledPresetAloneAndDoNotStopTheOthers() throws Exception {
        start(jar("a.jar", "0.1", "0.1"));

        byte[] whole = Files.readAllBytes(jar("a.jar", "0.2", "0.2").toPath());
        byte[] damaged = jarBytes("resources/DimensionPresets/My Preset/DimensionPresetConfig.ini", "MinorVersion: 9", "resources/" + BIOME, "x".repeat(50));
        damaged[new String(damaged, StandardCharsets.ISO_8859_1).indexOf("x".repeat(50))] = 'y';
        byte[][] bad = {
            Arrays.copyOf(whole, whole.length / 2),
            damaged,
            jarBytes("resources/DimensionPresets/Evil/DimensionPresetConfig.ini", "", "resources/DimensionPresets/Evil/../../../evil.txt", "evil"),
            jarBytes("resources/DimensionPresets/Huge/DimensionPresetConfig.ini", "#".repeat(2_000_000)),
            // Windows would unpack this over OTG's own preset.
            jarBytes("resources/DimensionPresets/DefaultPreset./DimensionPresetConfig.ini", "MinorVersion: 99"),
            jarBytes("resources/WorldPresets/Broken.yaml", "Overworld: [\n"),
        };
        List<File> jars = new ArrayList<>();
        for (byte[] content : bad) {
            jars.add(file("bad" + jars.size() + ".jar", content));
        }
        jars.add(file("good.jar", jarBytes("resources/DimensionPresets/Good/WorldConfig.ini", "MinorVersion: 1")));

        start(jars.toArray(File[]::new));
        assertEquals("0.1", installed(BIOME));
        assertFalse(Files.exists(this.work.resolve("evil.txt")));
        assertEquals("MinorVersion: 1", read("DimensionPresets/Good/WorldConfig.ini"));
        assertEquals(bad.length, this.problems.size(), this.problems::toString);
        try (Stream<Path> files = Files.list(this.otgFolder)) {
            assertEquals(List.of("DimensionPresets", "WorldPresets"), files.map(file -> file.getFileName().toString()).sorted().toList());
        }
    }

    private void start(File... jars) {
        unpack(null, List.of(jars));
    }

    private void unpack(File otgJar, List<File> jars) {
        this.problems.clear();
        TestLogger logger = new TestLogger() {
            @Override
            public void log(LogLevel level, LogCategory category, String message) {
                super.log(level, category, message);
                if (level.ordinal() >= LogLevel.WARN.ordinal()) {
                    PresetJarTest.this.problems.add(message);
                }
            }
        };
        new PresetUnpacker(this.otgFolder, logger).unpack(otgJar, jars);
    }

    /** The content of a biome is the version of its preset, that of a WorldPreset is in the file. */
    private String installed(String path) throws IOException {
        if (!Files.exists(this.otgFolder.resolve(path))) {
            return "-";
        }
        if (path.equals(BIOME)) {
            return read(path);
        }
        WorldPresetConfig config = WorldPresetConfigLoader.fromYamlString(read(path));
        return config.MajorVersion == null ? "none" : config.MajorVersion + "." + config.MinorVersion;
    }

    private String read(String path) throws IOException {
        return Files.readString(this.otgFolder.resolve(path));
    }

    private void write(String path, String text) throws IOException {
        Path file = this.otgFolder.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private File jar(String name, String presetVersion, String worldVersion) throws IOException {
        return file(name, content("My Preset", presetVersion, "MyWorld.yaml", worldVersion));
    }

    private File otgJar(String presetVersion, String worldVersion) throws IOException {
        return file("otg.jar", content("DefaultPreset", presetVersion, "Default.yaml", worldVersion));
    }

    /** @param worldVersion "-" for no WorldPreset, "none" for one without a version */
    private static byte[] content(String preset, String presetVersion, String world, String worldVersion) throws IOException {
        List<String> files = new ArrayList<>();
        if (!presetVersion.equals("-")) {
            files.addAll(List.of("resources/DimensionPresets/" + preset + "/DimensionPresetConfig.ini", versionLines(presetVersion),
                    "resources/DimensionPresets/" + preset + "/Biomes/Plains.bc", presetVersion));
        }
        if (!worldVersion.equals("-")) {
            files.addAll(List.of("resources/WorldPresets/" + world, "Version: 1\n" + (worldVersion.equals("none") ? "" : versionLines(worldVersion))));
        }
        return jarBytes(files.toArray(String[]::new));
    }

    // Minor before major: their order in the file must not matter.
    private static String versionLines(String version) {
        String[] numbers = version.split("\\.");
        return "MinorVersion: " + numbers[1] + "\nMajorVersion: " + numbers[0] + "\n";
    }

    private File file(String name, byte[] content) throws IOException {
        Path file = this.work.resolve(name);
        Files.write(file, content);
        return file.toFile();
    }

    private static byte[] jarBytes(String... namesAndTexts) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (JarOutputStream jar = new JarOutputStream(bytes)) {
            jar.setLevel(0);
            for (int i = 0; i < namesAndTexts.length; i += 2) {
                jar.putNextEntry(new JarEntry(namesAndTexts[i]));
                jar.write(namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
                jar.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
