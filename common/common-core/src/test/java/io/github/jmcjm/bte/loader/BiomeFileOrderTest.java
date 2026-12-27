package io.github.jmcjm.bte.loader;

import io.github.jmcjm.bte.loader.BiomeConfigLoader.BiomeSettingType;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Biome ids are given out in the order of the loaded biomes, and cave biomes take their place in the world from the id. */
class BiomeFileOrderTest {

    // "Aa" and "BB" have the same hash code. A copy of the preset on another disk swapped such biomes.
    @Test
    void biomesKeepTheirOrderHoweverTheDiskListsThem(@TempDir Path biomes) throws Exception {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
        Files.writeString(biomes.resolve("Aa.bc"), "SettingsMode: WriteDisable\n");
        Files.writeString(biomes.resolve("BB.bc"), "SettingsMode: WriteDisable\nIsUndergroundBiome: true\n");
        Files.writeString(biomes.resolve("Plains.bc"), "SettingsMode: WriteDisable\n");

        assertEquals(order(biomes, Comparator.naturalOrder()), order(biomes, Comparator.reverseOrder()));
    }

    private static List<String> order(Path biomes, Comparator<File> listing) {
        File folder = new File(biomes.toString()) {
            @Override
            public File[] listFiles() {
                File[] files = super.listFiles();
                Arrays.sort(files, listing);
                return files;
            }
        };
        return List.copyOf(BiomeConfigLoader.readAllBiomeFiles(folder, BiomeSettingType.CONFIG).keySet());
    }
}
