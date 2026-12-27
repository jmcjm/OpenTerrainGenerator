package io.github.jmcjm.bte.test.preset;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.test.engine.TestBTEEngine;
import io.github.jmcjm.bte.test.materials.TestMaterialReader;
import io.github.jmcjm.bte.test.materials.TestMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;

import java.nio.file.Path;
import java.util.List;

/** Loads BTE presets headless, setting up TestMaterials and TestMaterialReader first. */
public class TestDimensionPresetLoader {

    private static boolean initialized = false;
    private static Path currentBteRoot = null;

    public static void initHeadless() {
        initHeadless(null);
    }

    /** Only the first call has effect; a null bteRootFolder skips starting the engine. */
    public static void initHeadless(Path bteRootFolder) {
        if (initialized) {
            return;
        }

        TestMaterials.init();

        BTEMaterialReader.set(new TestMaterialReader());

        if (bteRootFolder != null) {
            currentBteRoot = bteRootFolder;
            try {
                TestBTEEngine engine = new TestBTEEngine(bteRootFolder);
                BTE.startEngine(engine);
            } catch (IllegalStateException e) {
                // Engine already started - that's fine
            }
        }

        initialized = true;
    }

    public static List<DimensionPreset> loadPresets(Path bteRootFolder) {
        initHeadless(bteRootFolder);
        return LocalDimensionPresetLoader.loadDimensionPresetsFromDisk(bteRootFolder);
    }

    public static DimensionPreset loadPreset(Path bteRootFolder, String presetName) {
        List<DimensionPreset> presets = loadPresets(bteRootFolder);
        return presets.stream()
                .filter(p -> p.getFolderName().equals(presetName) ||
                             p.getConfig().getConfigName().equals(presetName))
                .findFirst()
                .orElse(null);
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static void reset() {
        initialized = false;
    }
}
