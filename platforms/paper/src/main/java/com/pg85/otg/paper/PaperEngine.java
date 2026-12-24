package com.pg85.otg.paper;

import com.pg85.otg.OTGEngine;
import com.pg85.otg.paper.biome.PaperBiome;
import com.pg85.otg.paper.util.PaperModLoadedChecker;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.shared.materials.SharedMaterials;
import com.pg85.otg.util.OTGLog;

import java.io.File;
import java.nio.file.Path;

public class PaperEngine extends OTGEngine {
    private final Path pluginJar;

    protected PaperEngine(Path otgRootFolder, Path pluginJar) {
        super(
                OTGLog.getLogger(),
                otgRootFolder,
                new PaperModLoadedChecker(),
                new SharedDimensionPresetBiomeLoader(otgRootFolder, new PaperBiome.Adapter())
        );
        this.pluginJar = pluginJar;
    }

    @Override
    public void onStart() {
        SharedMaterials.init();
        super.onStart();
    }

    @Override
    public File getJarFileFromModLoader() {
        return this.pluginJar.toFile();
    }
}
