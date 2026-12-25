package com.pg85.otg.test.engine;

import com.pg85.otg.OTGEngine;
import com.pg85.otg.gen.biome.layers.BiomeLayerData;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IModLoadedChecker;
import com.pg85.otg.presets.LocalDimensionPresetLoader;

import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.util.logging.LogLevel;

import java.io.File;
import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Minimal OTGEngine for headless terrain generation without Minecraft. */
public class TestOTGEngine extends OTGEngine {

    public TestOTGEngine(Path otgRootFolder) {
        super(
                new TestLogger(),
                otgRootFolder,
                mod -> false,
                new TestLocalPresetLoader(otgRootFolder)
        );
    }

    @Override
    public File getJarFileFromModLoader() {
        return null;
    }

    @Override
    public List<File> getPresetJarsFromModLoader() {
        return List.of();
    }

    @Override
    public void onStart() {
        // Skips preset unpacking; TestDimensionPresetLoader.loadPresets() loads presets from disk.
        getLogger().init(LogLevel.INFO, EnumSet.of(LogCategory.MAIN, LogCategory.CONFIGS), "");
    }

    private static class TestLocalPresetLoader extends LocalDimensionPresetLoader {
        public TestLocalPresetLoader(Path otgRootFolder) {
            super(otgRootFolder);
        }

        @Override
        public IBiome[] getGlobalIdMapping(String presetFolderName) {
            return new IBiome[0];
        }

        @Override
        public Map<String, BiomeLayerData> getPresetGenerationData() {
            return Collections.emptyMap();
        }
    }
}
