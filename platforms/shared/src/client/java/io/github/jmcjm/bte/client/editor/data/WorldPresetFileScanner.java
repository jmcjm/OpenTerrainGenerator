package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Corrupted YAMLs come back as entries with valid=false and config=null. */
public final class WorldPresetFileScanner {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetFileScanner.class);

    private WorldPresetFileScanner() {}

    public record WorldPresetEntry(
        String displayName,
        Path path,
        @Nullable WorldPresetConfig config,
        boolean valid
    ) {}

    /** @return entries sorted by displayName (case-insensitive) */
    public static List<WorldPresetEntry> scan(Path bteRoot) {
        List<WorldPresetEntry> entries = new ArrayList<>();
        Path worldPresetsDir = bteRoot.resolve(Constants.WORLD_PRESETS_FOLDER);
        if (!Files.isDirectory(worldPresetsDir)) {
            LOG.info("No WorldPresets folder at {}", worldPresetsDir);
            return entries;
        }

        try (Stream<Path> files = Files.list(worldPresetsDir)) {
            files.filter(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                return n.endsWith(".yaml") || n.endsWith(".yml");
            }).forEach(p -> entries.add(toEntry(p)));
        } catch (IOException e) {
            LOG.error("Failed to scan WorldPresets folder: {}", e.getMessage());
        }

        entries.sort((a, b) -> a.displayName.compareToIgnoreCase(b.displayName));
        return entries;
    }

    private static WorldPresetEntry toEntry(Path yamlFile) {
        WorldPresetConfig config = WorldPresetYamlIO.load(yamlFile);
        if (config == null) {
            return new WorldPresetEntry("(invalid) " + yamlFile.getFileName(), yamlFile, null, false);
        }
        String displayName = (config.DisplayName == null || config.DisplayName.isBlank())
            ? "(no name) " + yamlFile.getFileName()
            : config.DisplayName;
        return new WorldPresetEntry(displayName, yamlFile, config, true);
    }
}
