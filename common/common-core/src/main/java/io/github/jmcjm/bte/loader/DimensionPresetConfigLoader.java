package io.github.jmcjm.bte.loader;

import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.FileSettingsWriter;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.util.BTEMaterialReader;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class DimensionPresetConfigLoader {

    public static ArrayList<String> getAllBiomeNamesInFolderRecursive(File biomesDirectory) {
        ArrayList<String> biomes = new ArrayList<>();
        if(biomesDirectory.exists() && biomesDirectory.isDirectory())
        {
            for(File biomeConfig : biomesDirectory.listFiles())
            {
                if(biomeConfig.isFile() && biomeConfig.getName().endsWith(Constants.BiomeConfigFileExtension))
                {
                    biomes.add(biomeConfig.getName().replace(Constants.BiomeConfigFileExtension, ""));
                }
                else if(biomeConfig.isDirectory())
                {
                    biomes.addAll(getAllBiomeNamesInFolderRecursive(biomeConfig));
                }
            }
        }
        return biomes;
    }

    public static DimensionPresetConfig loadPresetConfig(Path presetDir) {

        SettingsMap presetConfigSettings = readPresetConfig(presetDir);

        DimensionPresetConfig presetConfig = createPresetConfig(presetDir, presetConfigSettings);

        writePresetConfig(presetConfig, presetDir);
        return presetConfig;
    }

    public static void writePresetConfig(DimensionPresetConfig presetConfig, Path presetDir) {
        File presetConfigFile = getPresetConfigFile(presetDir);
        FileSettingsWriter.writeToFile(presetConfig.getSettingsAsMap(), presetConfigFile, presetConfig.getPresetInfo().getSettingsMode());
    }

    public static DimensionPresetConfig createPresetConfig(Path presetDir, SettingsMap presetConfigSettings) {
        File biomesDirectory = BiomeConfigLoader.getBiomeDirectory(presetDir);

        return new DimensionPresetConfig(
                presetDir,
                presetConfigSettings,
                getAllBiomeNamesInFolderRecursive(biomesDirectory)
        );
    }

    public static SettingsMap readPresetConfig(Path presetDir) {
        File presetConfigFile = getPresetConfigFile(presetDir);
        String presetFolderName = presetDir.toFile().getName();

        if (presetConfigFile != null) {
            return FileSettingsReader.read(presetFolderName, presetConfigFile);
        }
        throw new IllegalArgumentException("Preset config file not found in directory: " + presetDir);
    }

    public static File getPresetConfigFile(Path presetDir) {
        File presetConfigFile = new File(presetDir.toString(), Constants.DIMENSION_PRESET_CONFIG_FILE);
        if (presetConfigFile.exists()) {
            return presetConfigFile;
        }
        File worldConfigFile = new File(presetDir.toString(), Constants.LEGACY_WORLD_CONFIG_FILE);
        if (worldConfigFile.exists()) {
            return worldConfigFile;
        }
        return null;
    }

    public static List<Path> findPresetDirectories(Path presetsDir) {
        List<Path> presetDirectories = new ArrayList<>();
        if (presetsDir.toFile().exists() && presetsDir.toFile().isDirectory()) {
            var files = presetsDir.toFile().listFiles();
            if (files == null) {
                return presetDirectories; // Return empty list if no files found
            }
            for (File file : files) {
                if (file.isDirectory() && getPresetConfigFile(file.toPath()) != null) {
                    presetDirectories.add(file.toPath());
                }
            }
        }
        return presetDirectories;
    }
}
