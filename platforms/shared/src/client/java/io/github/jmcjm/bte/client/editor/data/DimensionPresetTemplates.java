package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * What a new preset can be a copy of: every folder under DimensionPresets/, with "Blank Minimal" (DefaultPreset, the
 * only preset guaranteed to be unpacked) first. A config is never synthesized from scratch.
 */
public final class DimensionPresetTemplates {

    private static final Logger LOG = LoggerFactory.getLogger(DimensionPresetTemplates.class);
    private static final String BLANK_LABEL = "Blank Minimal (from DefaultPreset)";

    public record Template(String label, Path sourceDir) {}

    private DimensionPresetTemplates() {}

    public static List<Template> listTemplates() {
        List<Template> result = new ArrayList<>();
        Path bteRoot = BTE.getEngine().getBTERootFolder();
        Path presetsDir = bteRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER);

        Path defaultPreset = presetsDir.resolve(Constants.DEFAULT_PRESET_NAME);
        if (Files.isDirectory(defaultPreset)) {
            result.add(new Template(BLANK_LABEL, defaultPreset));
        }

        if (!Files.isDirectory(presetsDir)) {
            return result;
        }

        try (Stream<Path> dirs = Files.list(presetsDir)) {
            dirs.filter(Files::isDirectory)
                .filter(p -> DimensionPresetConfigLoader.getPresetConfigFile(p) != null)
                .sorted()
                .forEach(p -> {
                    String name = p.getFileName().toString();
                    if (name.equals(Constants.DEFAULT_PRESET_NAME)) return;
                    result.add(new Template(name, p));
                });
        } catch (IOException e) {
            LOG.warn("Failed to list DimensionPreset templates: {}", e.getMessage());
        }

        return result;
    }
}
