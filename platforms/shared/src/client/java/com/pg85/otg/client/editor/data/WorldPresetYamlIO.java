package com.pg85.otg.client.editor.data;

import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.loader.WorldPresetConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WorldPresetYamlIO {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetYamlIO.class);

    private WorldPresetYamlIO() {}

    public static @Nullable WorldPresetConfig load(Path yamlFile) {
        return WorldPresetConfigLoader.fromFile(yamlFile.toFile());
    }

    public static boolean save(Path yamlFile, WorldPresetConfig config) {
        String yaml = config.toYamlString();
        if (yaml == null) {
            LOG.error("toYamlString returned null for {}", yamlFile.getFileName());
            return false;
        }
        try {
            Files.createDirectories(yamlFile.getParent());
            Files.writeString(yamlFile, yaml);
            LOG.info("Saved WorldPreset YAML: {}", yamlFile.getFileName());
            return true;
        } catch (IOException e) {
            LOG.error("Failed to write WorldPreset YAML {}: {}", yamlFile.getFileName(), e.getMessage());
            return false;
        }
    }
}
