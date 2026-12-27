package io.github.jmcjm.bte.neoforge;

import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.biome.SharedBiomePlatformAdapter;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.neoforge.util.NeoForgeModLoadedChecker;
import io.github.jmcjm.bte.util.BTELog;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;

import java.io.File;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class NeoForgeEngine extends BTEEngine {
    protected NeoForgeEngine() {
        super(
                BTELog.getLogger(),
                FMLPaths.CONFIGDIR.get().resolve(Constants.MOD_ID),
                new NeoForgeModLoadedChecker(),
                new SharedDimensionPresetBiomeLoader(FMLPaths.CONFIGDIR.get().resolve(Constants.MOD_ID), new SharedBiomePlatformAdapter())
        );
    }

    @Override
    public void onStart() {
        SharedMaterials.init();
        super.onStart();
    }

    @Override
    public File getJarFileFromModLoader() {
        List<File> jarFiles = new ArrayList<>();
        ModList.get().getModContainerById(Constants.MOD_ID_SHORT).ifPresent(modContainer -> {
            var modFile = modContainer.getModInfo().getOwningFile().getFile();
            jarFiles.add(modFile.getFilePath().toFile());
        });
        if (jarFiles.isEmpty()) {
            BTELog.warn("Could not find mod jar file");
            return null;
        }
        return jarFiles.get(0);
    }

    @Override
    public List<File> getPresetJarsFromModLoader() {
        Set<File> jars = new LinkedHashSet<>();
        for (IModInfo mod : ModList.get().getMods()) {
            Path path = mod.getOwningFile().getFile().getFilePath();
            // A mod inside another jar has no file of its own.
            if (path.getFileSystem() == FileSystems.getDefault() && Files.isRegularFile(path) && mod.getDependencies().stream()
                    .anyMatch(dependency -> dependency.getModId().equals(Constants.MOD_ID_SHORT)
                            && (dependency.getType() == IModInfo.DependencyType.REQUIRED || dependency.getType() == IModInfo.DependencyType.OPTIONAL))) {
                jars.add(path.toFile());
            }
        }
        return List.copyOf(jars);
    }
}
