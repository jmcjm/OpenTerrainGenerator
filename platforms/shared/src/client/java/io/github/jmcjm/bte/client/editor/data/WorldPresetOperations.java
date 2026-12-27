package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.PresetBanner;
import io.github.jmcjm.bte.shared.registry.WorldPresetRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** File names are derived from DisplayName via WorldPresetRegistrar.normalizeId(). */
public final class WorldPresetOperations {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetOperations.class);

    private WorldPresetOperations() {}

    /** Copies the YAML with a new DisplayName; returns null on failure. */
    public static Path cloneFrom(Path sourceYaml, Path bteRoot, String newDisplayName) {
        WorldPresetConfig sourceConfig = WorldPresetYamlIO.load(sourceYaml);
        if (sourceConfig == null) {
            LOG.error("Cannot clone — source YAML failed to load: {}", sourceYaml);
            return null;
        }
        WorldPresetConfig clone = sourceConfig.clone();
        clone.DisplayName = newDisplayName;
        // With the version of its source, a jar could take the player's copy for its own file and replace it.
        clone.MajorVersion = null;
        clone.MinorVersion = null;
        Path target = resolveUniquePath(bteRoot, newDisplayName);
        if (!WorldPresetYamlIO.create(target, sourceYaml, clone)) return null;
        Path banner = PresetBanner.of(sourceYaml, true);
        try {
            if (Files.exists(banner)) Files.copy(banner, PresetBanner.of(target, true), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warn("Cloned {} without its banner", sourceYaml, e);
        }
        return target;
    }

    public static boolean delete(Path yamlFile) {
        try {
            Files.deleteIfExists(yamlFile);
            Path banner = PresetBanner.of(yamlFile, true);
            // a.yaml and a.yml have the same banner.
            try (var others = Files.list(banner.toAbsolutePath().getParent())) {
                if (others.noneMatch(other -> other.toString().matches("(?i).*\\.ya?ml") && PresetBanner.of(other, true).equals(banner.toAbsolutePath()))) {
                    Files.deleteIfExists(banner);
                }
            }
            LOG.info("Deleted WorldPreset YAML: {}", yamlFile.getFileName());
            return true;
        } catch (IOException e) {
            LOG.error("Failed to delete {}: {}", yamlFile.getFileName(), e.getMessage());
            return false;
        }
    }

    public static Path resolveUniquePath(Path bteRoot, String displayName) {
        String base = WorldPresetRegistrar.normalizeId(displayName);
        if (base == null || base.isEmpty()) base = "worldpreset";
        Path dir = bteRoot.resolve(Constants.WORLD_PRESETS_FOLDER);
        Path candidate = dir.resolve(base + ".yaml");
        int counter = 1;
        while (Files.exists(candidate)) {
            candidate = dir.resolve(base + "_" + counter + ".yaml");
            counter++;
        }
        return candidate;
    }
}
