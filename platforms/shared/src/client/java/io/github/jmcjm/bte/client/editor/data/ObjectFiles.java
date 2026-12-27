package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.constants.Constants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** The object files of a preset. */
public final class ObjectFiles {

    private static final Logger LOG = LoggerFactory.getLogger(ObjectFiles.class);
    public static final List<String> TYPES = List.of("BO2", "BO3", "BO4");

    private ObjectFiles() {}

    /** The objects of the preset by their path in its Objects folder, and those for all presets in the folder GlobalObjects. */
    public static List<String> scan(Path presetFolder, Path bteRoot) {
        Path folder = presetFolder.resolve(Constants.OBJECTS_FOLDER);
        if (!Files.isDirectory(folder)) folder = presetFolder.resolve(Constants.LEGACY_WORLD_OBJECTS_FOLDER);
        String global = Constants.GLOBAL_OBJECTS_FOLDER;
        return Stream.concat(scan(folder).stream(), scan(bteRoot.resolve(global)).stream().map(path -> global + "/" + path)).toList();
    }

    private static List<String> scan(Path root) {
        if (!Files.isDirectory(root)) return List.of();
        try (var files = Files.walk(root)) {
            return files.filter(Files::isRegularFile).map(file -> root.relativize(file).toString().replace('\\', '/'))
                .filter(path -> TYPES.contains(type(path))).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        } catch (IOException e) {
            LOG.error("Failed to scan {}", root, e);
            return List.of();
        }
    }

    public static String type(String path) {
        return path.substring(path.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
    }
}
