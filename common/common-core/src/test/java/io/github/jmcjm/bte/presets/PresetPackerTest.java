package io.github.jmcjm.bte.presets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** The cases are shared with the test of the WorldPacker, so that both make the same jars. */
class PresetPackerTest {
    private static final Path TESTDATA = Path.of("tools/worldpacker/testdata");

    @TempDir
    Path work;

    @TestFactory
    Stream<DynamicTest> sharedCases() throws Exception {
        JsonNode shared = new ObjectMapper().readTree(TESTDATA.resolve("cases.json").toFile());
        write(shared.get("files"), StandardCharsets.UTF_8);
        write(shared.get("latin1Files"), StandardCharsets.ISO_8859_1);
        if (File.separatorChar == '/') {
            write(shared.get("filesNotOnWindows"), StandardCharsets.UTF_8);
        }
        return StreamSupport.stream(shared.get("cases").spliterator(), false)
                .map(test -> DynamicTest.dynamicTest(test.get("inputs") + " " + test.path("options"), () -> check(test)));
    }

    private void check(JsonNode test) throws Exception {
        assumeTrue(File.separatorChar == '/' || !test.path("notOnWindows").asBoolean());
        if (test.has("error")) {
            var error = assertThrows(PresetPacker.PackException.class, () -> pack(test, this.work.resolve("failed.jar")));
            assertEquals(test.get("error").asText(), error.key);
            assertEquals(false, Files.exists(this.work.resolve("failed.jar")));
            return;
        }

        List<PresetPacker.Preset> presets = pack(test, this.work.resolve("made.jar"));
        PresetPacker.Metadata metadata = PresetPacker.describe(presets, details(test));
        assertEquals(test.get("jar").asText(), metadata.fileName());
        assertEquals(test.path("name").asText(metadata.name()), metadata.name());
        assertEquals(test.path("author").asText(metadata.author()), metadata.author());
        assertEquals(texts(test.path("missing")), new TreeSet<>(PresetPacker.missing(presets)));
        try (JarFile jar = new JarFile(this.work.resolve("made.jar").toFile())) {
            for (JsonNode name : test.path("has")) {
                assertNotNull(jar.getEntry(name.asText()), name::asText);
            }
            assertEquals(0, jar.stream().filter(entry -> entry.getName().contains(".git") || entry.getName().contains("Thumbs.db")).count());
            if (test.path("golden").asBoolean()) {
                checkGolden(jar);
            }
        }
        byte[] first = Files.readAllBytes(this.work.resolve("made.jar"));
        pack(test, this.work.resolve("made.jar"));
        assertArrayEquals(first, Files.readAllBytes(this.work.resolve("made.jar")));
    }

    private static void checkGolden(JarFile jar) throws Exception {
        for (Path golden : files(TESTDATA.resolve("golden"))) {
            var entry = jar.stream().filter(file -> Path.of(file.getName()).getFileName().equals(golden.getFileName())).findFirst().orElseThrow();
            byte[] content = jar.getInputStream(entry).readAllBytes();
            assertEquals(Files.readString(golden, StandardCharsets.ISO_8859_1), new String(content, StandardCharsets.ISO_8859_1), entry::getName);
        }
    }

    @Test
    void tellsWhichPresetsNeedANewVersion() throws Exception {
        Path biome = this.work.resolve("Mine/Biomes/Plains.bc");
        Files.createDirectories(biome.getParent());
        Files.writeString(biome, "one");
        Files.writeString(this.work.resolve("Mine/WorldConfig.ini"), "MinorVersion: 1");
        Files.writeString(this.work.resolve("My.yaml"), "DisplayName: My\nMinorVersion: 1\n");
        Path jars = this.work.resolve("jars");
        assertEquals(List.of(), changed(jars));

        List<PresetPacker.Preset> presets = readMine();
        PresetPacker.pack(presets, NO_DETAILS, jars.resolve(PresetPacker.describe(presets, NO_DETAILS).fileName()));
        assertEquals(List.of(), changed(jars));

        Files.writeString(biome, "two");
        // Lower than in the jar, the same in other words, and higher.
        for (String version : List.of("MinorVersion: 0", "minorversion: 5\n  MinorVersion : 01")) {
            Files.writeString(this.work.resolve("Mine/WorldConfig.ini"), version);
            assertEquals(List.of("Mine 0.2"), changed(jars), version);
        }
        Files.writeString(this.work.resolve("Mine/WorldConfig.ini"), "MinorVersion: 2");
        assertEquals(List.of(), changed(jars));
        Files.writeString(this.work.resolve("My.yaml"), "DisplayName: My other\n\"MinorVersion\": 1 # since 26.4\n");
        assertEquals(List.of("My.yaml 0.2"), changed(jars));

        Files.writeString(jars.resolve("mine-9.9.jar"), "damaged");
        Files.setLastModifiedTime(jars.resolve("mine-9.9.jar"), FileTime.from(Instant.now().plusSeconds(60)));
        presets = readMine();
        var comparison = PresetPacker.compareWithLastJar(presets, PresetPacker.describe(presets, NO_DETAILS), jars);
        assertEquals(List.of("mine-9.9.jar"), comparison.unreadableJars());
        assertEquals(1, comparison.outdated().size());
    }

    /** Version 1.3 in configs as authors have them. Without a result the author has to change the file. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "refused", value = {
            "a.ini  | # c~DisplayName: ü~Author: x~        | # c~DisplayName: ü~MajorVersion: 1~MinorVersion: 3~Author: x~",
            "a.ini  | # c~Author: x                        | # c~Author: x~MajorVersion: 1~MinorVersion: 3~",
            "a.ini  | MajorVersion: 1~MinorVersion: 1~X: 1~  minorversion:2~# MinorVersion: 9~ | MajorVersion: 1~MinorVersion: 1~X: 1~  minorversion: 3~# MinorVersion: 9~",
            "a.yaml | ^DisplayName: A~End: {}~             | ^DisplayName: A~MajorVersion: 1~MinorVersion: 3~End: {}~",
            "a.yaml | ^MajorVersion: 1~MinorVersion: 2 # each release~DisplayName: A | ^MajorVersion: 1~MinorVersion: 3 # each release~DisplayName: A",
            "a.yaml | ---~\"DisplayName\": A~\"MinorVersion\": \"2\"~ | ---~\"DisplayName\": A~MajorVersion: 1~\"MinorVersion\": \"3\"~",
            "a.yaml | End:~  MinorVersion: 9~DisplayName: A~ | End:~  MinorVersion: 9~DisplayName: A~MajorVersion: 1~MinorVersion: 3~",
            "a.yaml | {DisplayName: A, MinorVersion: 2}~   | refused",
            "a.yaml | DisplayName: >~  A~End: {}~          | refused",
            "a.yaml | DisplayName: A~MinorVersion: 0x2~    | refused",
    })
    void writesOnlyTheVersion(String file, String config, String expected) throws Exception {
        for (String lineEnd : List.of("\n", "\r\n")) {
            Path path = file.endsWith(".ini") ? this.work.resolve("Mine/WorldConfig.ini") : this.work.resolve(file);
            Files.createDirectories(path.getParent());
            Files.writeString(path, config.replace("^", "\uFEFF").replace("~", lineEnd));
            PresetPacker.Preset preset = PresetPacker.read(file.endsWith(".ini") ? path.getParent() : path);
            if (expected == null) {
                assertEquals("write_version", assertThrows(PresetPacker.PackException.class, () -> PresetPacker.withVersion(preset, 1, 3)).key);
            } else {
                assertEquals(expected.replace("^", "\uFEFF").replace("~", lineEnd),
                        new String(PresetPacker.withVersion(preset, 1, 3), StandardCharsets.UTF_8));
            }
        }
    }

    private static final PresetPacker.Details NO_DETAILS = new PresetPacker.Details(null, null, null, null, null, List.of());

    private List<PresetPacker.Preset> readMine() throws Exception {
        return List.of(PresetPacker.read(this.work.resolve("Mine")), PresetPacker.read(this.work.resolve("My.yaml")));
    }

    private List<String> changed(Path jars) throws Exception {
        List<PresetPacker.Preset> presets = readMine();
        return PresetPacker.compareWithLastJar(presets, PresetPacker.describe(presets, NO_DETAILS), jars).outdated().stream()
                .map(outdated -> outdated.preset().fileName() + " " + outdated.major() + "." + outdated.minor()).toList();
    }

    private List<PresetPacker.Preset> pack(JsonNode test, Path jar) throws Exception {
        List<PresetPacker.Preset> presets = new ArrayList<>();
        for (JsonNode input : test.get("inputs")) {
            if (!input.asText().endsWith(".png") && !input.asText().endsWith(".json")) {
                presets.add(PresetPacker.read(this.work.resolve(input.asText())));
            }
        }
        PresetPacker.pack(presets, details(test), jar);
        return presets;
    }

    private PresetPacker.Details details(JsonNode test) {
        List<Path> inputs = StreamSupport.stream(test.get("inputs").spliterator(), false).map(input -> this.work.resolve(input.asText())).toList();
        JsonNode options = test.path("options");
        return new PresetPacker.Details(options.path("name").asText(), options.path("version").asText(), options.path("id").asText(), options.path("author").asText(),
                inputs.stream().filter(file -> file.toString().endsWith(".png")).findFirst().orElse(null),
                inputs.stream().filter(file -> file.toString().endsWith(".json")).toList());
    }

    private void write(JsonNode files, Charset charset) throws Exception {
        for (var file : files.properties()) {
            Path path = this.work.resolve(file.getKey());
            Files.createDirectories(path.getParent());
            Files.write(path, file.getValue().asText().getBytes(charset));
        }
    }

    private static Set<String> texts(JsonNode array) {
        Set<String> texts = new TreeSet<>();
        array.forEach(text -> texts.add(text.asText()));
        return texts;
    }

    private static List<Path> files(Path folder) throws Exception {
        try (Stream<Path> files = Files.list(folder)) {
            return files.toList();
        }
    }
}
