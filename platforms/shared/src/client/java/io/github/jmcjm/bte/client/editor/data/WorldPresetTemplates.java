package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** What a new world preset can be a copy of, read from the WorldPresets/ folder that BTEEngine unpacks from the jar on first start. */
public final class WorldPresetTemplates {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetTemplates.class);

    public record Template(String label, Path sourcePath) {}

    private WorldPresetTemplates() {}

    /** Returns "Blank" as first entry, then all shipped YAMLs from WorldPresets/. */
    public static List<Template> listTemplates() {
        List<Template> result = new ArrayList<>();
        result.add(new Template("Blank", null));

        Path bteRoot = BTE.getEngine().getBTERootFolder();
        Path worldPresetsDir = bteRoot.resolve(Constants.WORLD_PRESETS_FOLDER);
        if (!Files.isDirectory(worldPresetsDir)) {
            return result;
        }

        try (Stream<Path> files = Files.list(worldPresetsDir)) {
            files.filter(p -> {
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                return n.endsWith(".yaml") || n.endsWith(".yml");
            }).sorted().forEach(p -> {
                String stem = stripExtension(p.getFileName().toString());
                result.add(new Template(stem, p));
            });
        } catch (IOException e) {
            LOG.warn("Failed to list WorldPresets templates: {}", e.getMessage());
        }

        return result;
    }

    /** Creates a config from the given template (null sourcePath = blank). */
    public static WorldPresetConfig create(Template template) {
        if (template.sourcePath() == null) {
            return blank();
        }
        WorldPresetConfig config = WorldPresetYamlIO.load(template.sourcePath());
        if (config == null) {
            LOG.warn("Template source missing or unreadable: {}, falling back to blank",
                template.sourcePath());
            return blank();
        }
        // The new WorldPreset belongs to the player, see WorldPresetOperations.cloneFrom.
        config.MajorVersion = null;
        config.MinorVersion = null;
        return config;
    }

    public static WorldPresetConfig blank() {
        WorldPresetConfig config = new WorldPresetConfig();
        config.Version = 1;
        config.DisplayName = "";
        return config;
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
