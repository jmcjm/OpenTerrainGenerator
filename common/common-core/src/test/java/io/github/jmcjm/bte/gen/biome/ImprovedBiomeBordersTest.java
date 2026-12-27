package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ImprovedBiomeBorders, from preset files on disk to the cells of the biome map. */
class ImprovedBiomeBordersTest {

    private static final int SIZE = 128;

    @TempDir
    Path root;

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @ParameterizedTest(name = "[{0}]")
    @CsvSource({
            "'', false",
            "ImprovedBiomeBorders: false, false",
            "ImprovedBiomeBorders: true, true",
    })
    void aCornerContactGivesABorderOnlyWithTheSetting(String line, boolean borderAtCorners) throws IOException {
        PresetLayers plain = load("Plain", "", "");
        PresetLayers bordered = load("Bordered", "Inner", line);

        int corners = 0;
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                String biome = plain.biomeAt(x, z);
                String expected = biome;
                if (biome.equals("Inner")) {
                    if (differs(plain, x, z - 1) || differs(plain, x, z + 1) || differs(plain, x - 1, z) || differs(plain, x + 1, z)) {
                        expected = "Edge";
                    } else if (differs(plain, x - 1, z - 1) || differs(plain, x + 1, z - 1)
                            || differs(plain, x - 1, z + 1) || differs(plain, x + 1, z + 1)) {
                        corners++;
                        expected = borderAtCorners ? "Edge" : "Inner";
                    }
                }
                assertEquals(expected, bordered.biomeAt(x, z), "cell " + x + ", " + z);
            }
        }
        assertTrue(corners > 0, "the map has no corner contact");
    }

    private static boolean differs(PresetLayers layers, int x, int z) {
        return !layers.biomeAt(x, z).equals("Inner");
    }

    /** The border layer is the last one that changes the map, so its cells can be read off the result. */
    private PresetLayers load(String name, String borderInBiomes, String line) throws IOException {
        Path presetDir = this.root.resolve("DimensionPresets").resolve(name);
        Path biomeDir = Files.createDirectories(presetDir.resolve("Biomes"));
        for (String biome : new String[] {"Ocean", "Inner", "Outer"}) {
            Files.writeString(biomeDir.resolve(biome + ".bc"), "ConfigVersion: 3\nBiomeSize: 4\nBiomeRarity: 100\n");
        }
        Files.writeString(biomeDir.resolve("Edge.bc"), "ConfigVersion: 3\nBorderInBiomes: " + borderInBiomes + "\nBiomeSizeWhenBorder: 8\n");
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\n"
                + "SettingsMode: WriteDisable\n"
                + "GenerationDepth: 8\n"
                + "LandRarity: 100\n"
                + "LandSize: 0\n"
                + "LandFuzzy: 0\n"
                + "RiversEnabled: false\n"
                + "DefaultOceanBiome: Ocean\n"
                + "IsleBiomes:\n"
                + "BorderBiomes: Edge\n"
                + line + "\n"
                + "BiomeGroup(Land, 0, 100, Inner, Outer)\n");
        return PresetLayers.load(presetDir, 1L);
    }
}
