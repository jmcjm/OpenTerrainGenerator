package com.pg85.otg.dimensions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.util.OTGLog;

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

        // NOTE: Do NOT create dimension_type JSON - OTG already registers dimension types
        // for all presets via RegistryLoaderMixin. Creating a datapack dimension_type would
        // cause a "duplicate ID" conflict.

        Path dimPath = datapackPath.resolve("data")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve("dimension")
                .resolve(info.getName() + ".json");
        Files.createDirectories(dimPath.getParent());
        replaceFile(dimPath, generateDimensionJson(dimensionType, info.getPreset(), info.getSeed()));

        OTGLog.info("Created datapack files for dimension {}", info.getName());
    }

    public void deleteDimensionFiles(String name) throws IOException {
        Path dimPath = datapackPath.resolve("data")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve("dimension")
                .resolve(name + ".json");

        Files.deleteIfExists(dimPath);

        OTGLog.info("Deleted datapack files for dimension {}", name);
    }

    /**
     * Rewrites files in the format of older versions, with which Minecraft refuses to start: they nest the keys of the
     * biome provider in {@code biome_source} and can name a dimension type that does not exist. Runs before Minecraft
     * reads the datapacks.
     *
     * @param seeds the seeds that dimensions generate from, by name; the others generate from the seed of the world
     * @param dimensionTypeOfPreset the dimension type of a preset folder, or null when there is no such preset
     */
    public void repairDimensionFiles(Map<String, Long> seeds, UnaryOperator<String> dimensionTypeOfPreset) throws IOException {
        Path dimensions = datapackPath.resolve("data").resolve(Constants.MOD_ID_SHORT).resolve("dimension");
        if (!Files.isDirectory(dimensions)) return;
        List<Path> files;
        try (Stream<Path> list = Files.list(dimensions)) {
            files = list.filter(file -> file.getFileName().toString().endsWith(".json")).toList();
        }
        for (Path file : files) {
            try {
                repairDimensionFile(file, seeds, dimensionTypeOfPreset);
            } catch (IOException | RuntimeException e) {
                OTGLog.error("Failed to repair the datapack file {}: {}", file, e.getMessage());
            }
        }
    }

    private static void repairDimensionFile(Path file, Map<String, Long> seeds, UnaryOperator<String> dimensionTypeOfPreset) throws IOException {
        JsonNode biomeSource = new ObjectMapper().readTree(file.toFile()).path("generator").path("biome_source");
        if (!biomeSource.has("preset_name")) return;
        String preset = biomeSource.get("preset_name").asText();
        String dimensionType = dimensionTypeOfPreset.apply(preset);
        if (dimensionType == null) {
            OTGLog.error("Preset {} of the dimension in {} not found", preset, file);
            return;
        }
        String name = file.getFileName().toString().replaceFirst("\\.json$", "");
        replaceFile(file, generateDimensionJson(dimensionType, preset, seeds.get(name)));
        OTGLog.info("Repaired the datapack file {}", file);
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
