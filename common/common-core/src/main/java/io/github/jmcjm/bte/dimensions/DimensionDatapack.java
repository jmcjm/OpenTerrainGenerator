package io.github.jmcjm.bte.dimensions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.util.BTELog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public class DimensionDatapack {
    private static final String PACK_MCMETA = """
            {
              "pack": {
                "pack_format": 15,
                "description": "OTG Dynamic Dimensions"
              }
            }
            """;

    /** Ends the name of a dimension file whose preset is not installed: Minecraft only reads names that end in .json. */
    private static final String MISSING_PRESET = ".missing-preset";

    private final Path datapackPath;

    public DimensionDatapack(Path worldDatapacksPath) {
        this.datapackPath = worldDatapacksPath.resolve(Constants.MOD_ID_SHORT);
    }

    public void ensurePackMcmeta() throws IOException {
        Path packMcmeta = datapackPath.resolve("pack.mcmeta");
        if (!Files.exists(packMcmeta)) {
            Files.createDirectories(datapackPath);
            Files.writeString(packMcmeta, PACK_MCMETA);
        }
    }

    /** @param dimensionType a dimension type that is registered when the world loads */
    public void createDimensionFiles(DimensionInfo info, String dimensionType) throws IOException {
        ensurePackMcmeta();

        // NOTE: Do NOT create dimension_type JSON - BTE already registers dimension types
        // for all presets via RegistryLoaderMixin. Creating a datapack dimension_type would
        // cause a "duplicate ID" conflict.

        Path dimPath = datapackPath.resolve("data")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve("dimension")
                .resolve(info.getName() + ".json");
        Files.createDirectories(dimPath.getParent());
        replaceFile(dimPath, generateDimensionJson(dimensionType, info.getPreset(), info.getSeed()));

        BTELog.info("Created datapack files for dimension {}", info.getName());
    }

    public void deleteDimensionFiles(String name) throws IOException {
        Path dimPath = datapackPath.resolve("data")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve("dimension")
                .resolve(name + ".json");

        Files.deleteIfExists(dimPath);
        Files.deleteIfExists(dimPath.resolveSibling(dimPath.getFileName() + MISSING_PRESET));

        BTELog.info("Deleted datapack files for dimension {}", name);
    }

    /**
     * Repairs files with which Minecraft refuses to start. Runs before Minecraft reads the datapacks.
     * <ul>
     * <li>The format of older versions, which nests the keys of the biome provider in {@code biome_source} and can name
     * a dimension type that does not exist, is rewritten.</li>
     * <li>A file whose preset is not installed is renamed, and gets its name back when the preset is there again.</li>
     * </ul>
     *
     * @param seeds the seeds that dimensions generate from, by name; the others generate from the seed of the world
     * @param dimensionTypeOfPreset the dimension type of a preset folder, or null when there is no such preset
     */
    public void repairDimensionFiles(Map<String, Long> seeds, UnaryOperator<String> dimensionTypeOfPreset) throws IOException {
        Path dimensions = datapackPath.resolve("data").resolve(Constants.MOD_ID_SHORT).resolve("dimension");
        if (!Files.isDirectory(dimensions)) return;
        List<Path> files;
        try (Stream<Path> list = Files.list(dimensions)) {
            files = list.filter(file -> file.getFileName().toString().matches(".*\\.json(\\" + MISSING_PRESET + ")?")).toList();
        }
        for (Path file : files) {
            try {
                repairDimensionFile(file, seeds, dimensionTypeOfPreset);
            } catch (IOException | RuntimeException e) {
                BTELog.error("Failed to repair the datapack file {}: {}", file, e.getMessage());
            }
        }
    }

    private static void repairDimensionFile(Path file, Map<String, Long> seeds, UnaryOperator<String> dimensionTypeOfPreset) throws IOException {
        JsonNode generator = new ObjectMapper().readTree(file.toFile()).path("generator");
        boolean oldFormat = generator.path("biome_source").has("preset_name");
        JsonNode presetName = (oldFormat ? generator.path("biome_source") : generator).path("preset_name");
        if (presetName.isMissingNode()) return;
        String preset = presetName.asText();
        String dimensionType = dimensionTypeOfPreset.apply(preset);
        String name = file.getFileName().toString().replaceFirst("\\.json.*$", "");
        Path expected = file.resolveSibling(name + ".json" + (dimensionType == null ? MISSING_PRESET : ""));
        if (!file.equals(expected)) {
            if (Files.exists(expected)) return;
            Files.move(file, expected);
            file = expected;
        }
        if (dimensionType == null || !oldFormat) return;
        replaceFile(file, generateDimensionJson(dimensionType, preset, seeds.get(name)));
        BTELog.info("Repaired the datapack file {}", file);
    }

    /** Writes a file that a crash never leaves half written: Minecraft does not start with a broken dimension file. */
    static void replaceFile(Path file, String content) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, content);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /** @param seed the seed the dimension generates from, or null for the seed of the world */
    private static String generateDimensionJson(String dimensionType, String preset, Long seed) {
        // Format must match the CODEC of the chunk generators: the keys of the biome provider, preset_name and seed,
        // are not nested. That seed has no effect.
        return String.format("""
                {
                  "type": "%s",
                  "generator": {
                    "type": "%s:%s",
                    "preset_name": "%s",
                    "seed": 0,%s
                    "settings": "minecraft:overworld"
                  }
                }
                """,
                dimensionType,
                Constants.MOD_ID_SHORT, Constants.MOD_ID_SHORT,
                preset,
                seed == null ? "" : "\n    \"dimension_seed\": " + seed + ","
        );
    }
}
