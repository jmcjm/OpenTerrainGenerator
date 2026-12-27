package com.pg85.otg.test.engine;

import com.pg85.otg.OTGEngine;
import com.pg85.otg.customobject.CustomObjectManager;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IModLoadedChecker;
import com.pg85.otg.presets.LocalDimensionPresetLoader;

import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.util.logging.LogLevel;

import java.io.File;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;

/** Minimal OTGEngine for headless terrain generation without Minecraft. */
public class TestOTGEngine extends OTGEngine {

    private final CustomObjectManager objects;

    public TestOTGEngine(Path otgRootFolder) {
        super(
                new TestLogger(),
                otgRootFolder,
                mod -> false,
                new TestLocalPresetLoader(otgRootFolder)
        );
        this.objects = new CustomObjectManager(true, otgRootFolder, getPresetsDirectory(), getCustomObjectResourcesManager());
    }

    @Override
    public File getJarFileFromModLoader() {
        return null;
    }

    @Override
    public List<File> getPresetJarsFromModLoader() {
        return List.of();
    }

    /** The one of the engine is made in onStart, which this engine leaves out. */
    @Override
    public CustomObjectManager getCustomObjectManager() {
        CustomObjectManager started = super.getCustomObjectManager();
        return started != null ? started : this.objects;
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
            IBiome[] mapping = super.getGlobalIdMapping(presetFolderName);
            return mapping != null ? mapping : new IBiome[0];
        }
    }
}
