package io.github.jmcjm.bte.fabric;

import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.biome.SharedBiomePlatformAdapter;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.fabric.util.FabricModLoadedChecker;
import io.github.jmcjm.bte.util.BTELog;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class FabricEngine extends BTEEngine {
    protected FabricEngine() {
        super(
                BTELog.getLogger(),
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
            BTELog.warn("Found multiple paths for mod jar, using the first one.");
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
