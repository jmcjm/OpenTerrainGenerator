package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FrozenOcean and OceanFreezingTemperature, from preset files on disk to the oceans of the generated map. */
class FrozenOceanTest {
    private static final int SIZE = 512;

    @TempDir
    Path root;

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @Test
    void coldBiomesFreezeTheOceanAroundThem() throws IOException {
        Map<String, Integer> cold = oceans("Cold", true, 0.15, 0.1);
        Map<String, Integer> mild = oceans("Mild", true, 0.15, 0.8);
        Map<String, Integer> raisedLimit = oceans("RaisedLimit", true, 0.8, 0.8);
        Map<String, Integer> off = oceans("Off", false, 0.15, 0.1);

        // With mild land only the ocean temperature noise freezes the sea.
        assertTrue(cold.get("Frozen") > 1.5 * mild.get("Frozen"), cold + " / " + mild);
        assertEquals(cold, raisedLimit, "OceanFreezingTemperature decides which biomes are cold");
        assertNull(off.get("Frozen"), "FrozenOcean: false leaves no frozen ocean: " + off);

        // The map keeps its shape: only the kind of ocean changes.
        assertEquals(cold.get("Land"), mild.get("Land"));
        assertEquals(cold.get("Land"), off.get("Land"));
    }

    private Map<String, Integer> oceans(String presetName, boolean frozenOcean, double freezingTemperature, double landTemperature) throws IOException {
        Path presetDir = this.root.resolve("DimensionPresets").resolve(presetName);
        Path biomeDir = presetDir.resolve("Biomes");
        Files.createDirectories(biomeDir);
        for (String name : new String[] {"Ocean", "Frozen", "Chilly", "Land"}) {
            Files.writeString(biomeDir.resolve(name + ".bc"), "ConfigVersion: 3\nBiomeSize: 6\nBiomeRarity: 100\nIsleInBiome: \n"
                    + "BiomeTemperature: " + (name.equals("Land") ? landTemperature : 0.5) + "\n");
        }
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\n"
                + "SettingsMode: WriteDisable\n"
                + "BiomeMode: Normal\n"
                + "GenerationDepth: 10\n"
                + "OldLandRarity: true\n"
                + "LandRarity: 99\n"
                + "LandSize: 2\n"
                + "LandFuzzy: 4\n"
                + "OceanBiomeSize: 6\n"
                + "RiversEnabled: false\n"
                + "DefaultOceanBiome: Ocean\n"
                + "DefaultWarmOceanBiome: Ocean\n"
                + "DefaultLukewarmOceanBiome: Ocean\n"
                + "DefaultColdOceanBiome: Chilly\n"
                + "DefaultFrozenOceanBiome: Frozen\n"
                + "FrozenOcean: " + frozenOcean + "\n"
                + "OceanFreezingTemperature: " + freezingTemperature + "\n"
                + "BiomeGroup(Land, 3, 100, Land)\n");
        PresetLayers layers = PresetLayers.load(presetDir, 123456789L);
        Map<String, Integer> cells = new TreeMap<>();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                cells.merge(layers.biomeAt(x * 4, z * 4), 1, Integer::sum);
            }
        }
        return cells;
    }
}
