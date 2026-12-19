package com.pg85.otg.test.preset;

import com.pg85.otg.OTG;
import com.pg85.otg.presets.LocalDimensionPresetLoader;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.test.engine.TestOTGEngine;
import com.pg85.otg.test.materials.TestMaterialReader;
import com.pg85.otg.test.materials.TestMaterials;
import com.pg85.otg.util.OTGMaterialReader;

import java.nio.file.Path;
import java.util.List;

/** Loads OTG presets headless, setting up TestMaterials and TestMaterialReader first. */
public class TestDimensionPresetLoader {

    private static boolean initialized = false;
    private static Path currentOtgRoot = null;

    public static void initHeadless() {
        initHeadless(null);
    }

    /** Only the first call has effect; a null otgRootFolder skips starting the engine. */
    public static void initHeadless(Path otgRootFolder) {
        if (initialized) {
            return;
        }

        TestMaterials.init();

        OTGMaterialReader.set(new TestMaterialReader());

        if (otgRootFolder != null) {
            currentOtgRoot = otgRootFolder;
            try {
                TestOTGEngine engine = new TestOTGEngine(otgRootFolder);
                OTG.startEngine(engine);
            } catch (IllegalStateException e) {
                // Engine already started - that's fine
            }
        }

        initialized = true;
    }

    public static List<DimensionPreset> loadPresets(Path otgRootFolder) {
        initHeadless(otgRootFolder);
        return LocalDimensionPresetLoader.loadDimensionPresetsFromDisk(otgRootFolder);
    }

    public static DimensionPreset loadPreset(Path otgRootFolder, String presetName) {
        List<DimensionPreset> presets = loadPresets(otgRootFolder);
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
