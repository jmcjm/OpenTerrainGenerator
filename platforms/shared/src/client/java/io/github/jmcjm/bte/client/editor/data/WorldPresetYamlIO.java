package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

public final class WorldPresetYamlIO {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetYamlIO.class);

    private WorldPresetYamlIO() {}

    public static @Nullable WorldPresetConfig load(Path yamlFile) {
        return WorldPresetConfigLoader.fromFile(yamlFile.toFile());
    }

    /**
     * Writes what differs between the two into the file, and leaves the rest of it as it is.
     *
     * @param origins for each dimension of {@code after} its place in {@code before}, or -1 for a new one
     */
    public static void save(Path file, WorldPresetConfig before, WorldPresetConfig after, List<Integer> origins) throws IOException {
        ConfigWriter.writeReplacing(file, WorldPresetText.edit(Files.readString(file), before, after, origins).getBytes(StandardCharsets.UTF_8));
    }

    /** The origins when no dimension was added or removed. */
    public static List<Integer> places(WorldPresetConfig config) {
        return config.Dimensions == null ? List.of() : IntStream.range(0, config.Dimensions.size()).boxed().toList();
    }

    /** Makes a new file, from the text of {@code source} if there is one. */
    public static boolean create(Path file, @Nullable Path source, WorldPresetConfig config) {
        try {
            WorldPresetConfig copied = source == null ? null : load(source);
            String yaml = copied == null ? WorldPresetText.write(config) : WorldPresetText.edit(Files.readString(source), copied, config, places(config));
            Files.createDirectories(file.getParent());
            ConfigWriter.writeReplacing(file, yaml.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException e) {
            LOG.error("Could not make {}", file, e);
            return false;
        }
    }
}
