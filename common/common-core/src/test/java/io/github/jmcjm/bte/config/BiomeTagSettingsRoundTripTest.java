package io.github.jmcjm.bte.config;

import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.FileSettingsWriter;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.config.settings.biome.BiomeTagSettings;
import io.github.jmcjm.bte.constants.settings.ConfigMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// BiomeTags hold only what the file says: no implicit plains, no duplicates, stable over saves.
class BiomeTagSettingsRoundTripTest {

    @TempDir
    Path dir;

    private BiomeTagSettings saveRounds(Path file, int rounds) {
        BiomeTagSettings settings = null;
        for (int i = 0; i < rounds; i++) {
            SettingsMap read = FileSettingsReader.read("Biome", file.toFile());
            settings = BiomeTagSettings.getBiomeTagConfig(read, null);
            SimpleSettingsMap written = new SimpleSettingsMap("Biome", file);
            settings.writeConfig(written);
            FileSettingsWriter.writeToFile(written, file.toFile(), ConfigMode.WriteAll);
        }
        return settings;
    }

    private static String line(Path file, String key) throws Exception {
        return Files.readAllLines(file).stream().filter(l -> l.startsWith(key + ":")).findFirst().orElse(null);
    }

    @Test
    void biomeWithoutCategoryIsNotPlains() throws Exception {
        Path file = dir.resolve("Forest.bc");
        Files.write(file, List.of("BiomeTags: FOREST, HILLS"));
        BiomeTagSettings settings = saveRounds(file, 3);
        assertFalse(settings.isPlains());
        assertTrue(settings.isForest());
        assertEquals("BiomeTags: FOREST, HILLS", line(file, "BiomeTags"));
        assertEquals(null, line(file, "BiomeCategory"));
    }

    @Test
    void duplicatesCollapseAndAWrittenPlainsStays() throws Exception {
        Path file = dir.resolve("Savanna.bc");
        Files.write(file, List.of("BiomeTags: HOT, SAVANNA, PLAINS, SPARSE, plains, plains, plains"));
        BiomeTagSettings settings = saveRounds(file, 3);
        assertTrue(settings.isPlains());
        assertEquals("BiomeTags: HOT, SAVANNA, PLAINS, SPARSE", line(file, "BiomeTags"));
    }

    @Test
    void writtenCategoryKeepsItsEffectWithoutJoiningTheTags() throws Exception {
        Path file = dir.resolve("Taiga.bc");
        Files.write(file, List.of("BiomeTags: COLD, CONIFEROUS", "BiomeCategory: taiga"));
        BiomeTagSettings settings = saveRounds(file, 3);
        assertTrue(settings.isTaiga());
        assertFalse(settings.isPlains());
        assertEquals("BiomeTags: COLD, CONIFEROUS", line(file, "BiomeTags"));
        assertEquals("BiomeCategory: taiga", line(file, "BiomeCategory"));
    }
}
