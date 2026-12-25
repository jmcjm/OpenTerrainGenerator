package com.pg85.otg.fabric;

import com.pg85.otg.OTGEngine;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.shared.biome.SharedBiomePlatformAdapter;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.shared.materials.SharedMaterials;
import com.pg85.otg.fabric.util.FabricModLoadedChecker;
import com.pg85.otg.util.OTGLog;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FabricEngine extends OTGEngine {
    protected FabricEngine() {
        super(
                OTGLog.getLogger(),
                FabricLoader.getInstance().getConfigDir().resolve(Constants.MOD_ID),
                new FabricModLoadedChecker(),
                new SharedDimensionPresetBiomeLoader(FabricLoader.getInstance().getConfigDir().resolve(Constants.MOD_ID), new SharedBiomePlatformAdapter())
        );
    }

    @Override
    public void onStart() {
        SharedMaterials.init();
        super.onStart();
    }

    @Override
    public File getJarFileFromModLoader() {
        // get the jar file of the mod from fabric itself
        List<File> jarFiles = new ArrayList<>();
        FabricLoader.getInstance().getModContainer(Constants.MOD_ID_SHORT).ifPresent(modContainer -> {
            for (var path : modContainer.getOrigin().getPaths()) {
                jarFiles.add(path.toFile());
            }
        });
        if (jarFiles.size() > 1) {
            OTGLog.warn("Found multiple paths for mod jar, using the first one.");
        }
        return jarFiles.get(0);
    }

    @Override
    public List<File> getPresetJarsFromModLoader() {
        Set<File> jars = new LinkedHashSet<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            // A mod inside another jar has no file of its own.
            if (mod.getOrigin().getKind() == ModOrigin.Kind.PATH && mod.getMetadata().getDependencies().stream()
                    .anyMatch(dependency -> dependency.getModId().equals(Constants.MOD_ID_SHORT) && dependency.getKind().isPositive())) {
                mod.getOrigin().getPaths().stream().map(Path::toFile).filter(File::isFile).forEach(jars::add);
            }
        }
        return List.copyOf(jars);
    }
}
