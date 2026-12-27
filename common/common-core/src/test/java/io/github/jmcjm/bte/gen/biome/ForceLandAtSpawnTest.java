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

/**
 * ForceLandAtSpawn, from preset files on disk to the biome of the cell at 0,0. The land settings are
 * those of a preset with open sea (one land cell in two); on these world seeds the origin was sea.
 */
class ForceLandAtSpawnTest {

    @TempDir
    Path root;

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @ParameterizedTest(name = "seed {0}, OldGroupRarity {1}, group rarity {2}")
    @CsvSource({
            // The land bit of the origin was cleared again while the coast was fuzzed.
            "-7368194302500908788, false, 90",
            "123456789, false, 90",
            // 10 of 100: the group roll also left the origin without a group, which generates as the default ocean.
            "123456789, true, 10",
    })
    void theOriginIsLandOnlyWhenTheFlagIsSet(long worldSeed, boolean oldGroupRarity, int groupRarity) throws IOException {
        assertEquals("Land", biomeAtOrigin(worldSeed, oldGroupRarity, groupRarity, true));
        assertEquals("Ocean", biomeAtOrigin(worldSeed, oldGroupRarity, groupRarity, false));
    }

    private String biomeAtOrigin(long worldSeed, boolean oldGroupRarity, int groupRarity, boolean forceLandAtSpawn) throws IOException {
        Path presetDir = root.resolve("DimensionPresets").resolve("Force" + forceLandAtSpawn);
        Path biomeDir = presetDir.resolve("Biomes");
        Files.createDirectories(biomeDir);
        for (String name : new String[] {"Ocean", "Land"}) {
            Files.writeString(biomeDir.resolve(name + ".bc"), "ConfigVersion: 3\nBiomeSize: 6\nBiomeRarity: 100\n");
        }
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\n"
                + "SettingsMode: WriteDisable\n"
                + "BiomeMode: Normal\n"
                + "GenerationDepth: 13\n"
                + "OldLandRarity: true\n"
                + "LandRarity: 99\n"
                + "LandSize: 2\n"
                + "LandFuzzy: 4\n"
                + "OceanBiomeSize: 6\n"
                + "RiversEnabled: false\n"
                + "DefaultOceanBiome: Ocean\n"
                + "OldGroupRarity: " + oldGroupRarity + "\n"
                + "ForceLandAtSpawn: " + forceLandAtSpawn + "\n"
                + "BiomeGroup(Land, 5, " + groupRarity + ", Land)\n");
        return PresetLayers.load(presetDir, worldSeed).biomeAt(0, 0);
    }
}
