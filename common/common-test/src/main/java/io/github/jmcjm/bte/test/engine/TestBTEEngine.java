package io.github.jmcjm.bte.test.engine;

import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;

import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;

import java.io.File;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;

/** Minimal BTEEngine for headless terrain generation without Minecraft. */
public class TestBTEEngine extends BTEEngine {

    private final CustomObjectManager objects;

    public TestBTEEngine(Path bteRootFolder) {
        super(
                new TestLogger(),
                bteRootFolder,
                mod -> false,
                new TestLocalPresetLoader(bteRootFolder)
        );
        this.objects = new CustomObjectManager(true, bteRootFolder, getPresetsDirectory(), getCustomObjectResourcesManager());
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
        public TestLocalPresetLoader(Path bteRootFolder) {
            super(bteRootFolder);
        }

        @Override
        public IBiome[] getGlobalIdMapping(String presetFolderName) {
            IBiome[] mapping = super.getGlobalIdMapping(presetFolderName);
            return mapping != null ? mapping : new IBiome[0];
        }
    }
}
