package io.github.jmcjm.bte.presets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;

class LocalDimensionPresetLoaderRetryTest {

    @Test
    void failedFirstLoadIsRetriedAndNeverLeavesAPartialList(@TempDir Path bteRoot) throws Exception {
        // Same root as the other tests of this JVM: only the first initHeadless call takes effect.
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
        Path presetsDir = bteRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER);
        for (String name : new String[] { "Alpha", "Beta", "Gamma" }) {
            Path dir = Files.createDirectories(presetsDir.resolve(name));
            Files.writeString(dir.resolve(Constants.DIMENSION_PRESET_CONFIG_FILE), "");
        }
        // An unreadable preset folder makes listFiles() return null, so reading it throws.
        File broken = presetsDir.resolve("Beta").toFile();
        broken.setReadable(false);
        assumeFalse(broken.canRead(), "the file system ignores permissions");

        LocalDimensionPresetLoader loader = new LocalDimensionPresetLoader(bteRoot);
        try {
            assertThrows(RuntimeException.class, loader::getAllDimensionPresets);
        } finally {
            broken.setReadable(true);
        }

        Set<String> names = loader.getAllDimensionPresets().stream()
                .map(DimensionPreset::getFolderName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of("Alpha", "Beta", "Gamma"), names);
    }
}
