package com.pg85.otg.presets;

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

import com.pg85.otg.constants.Constants;
import com.pg85.otg.test.preset.TestDimensionPresetLoader;

class LocalDimensionPresetLoaderRetryTest {

    @Test
    void failedFirstLoadIsRetriedAndNeverLeavesAPartialList(@TempDir Path otgRoot) throws Exception {
        // Same root as the other tests of this JVM: only the first initHeadless call takes effect.
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
        Path presetsDir = otgRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER);
        for (String name : new String[] { "Alpha", "Beta", "Gamma" }) {
            Path dir = Files.createDirectories(presetsDir.resolve(name));
            Files.writeString(dir.resolve(Constants.DIMENSION_PRESET_CONFIG_FILE), "");
        }
        // An unreadable preset folder makes listFiles() return null, so reading it throws.
        File broken = presetsDir.resolve("Beta").toFile();
        broken.setReadable(false);
        assumeFalse(broken.canRead(), "the file system ignores permissions");

        LocalDimensionPresetLoader loader = new LocalDimensionPresetLoader(otgRoot);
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
