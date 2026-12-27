package io.github.jmcjm.bte.dimensions;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.jmcjm.bte.util.BTELog;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class BTEWorldStorage {
    private static final String STORAGE_FILE = "otg_world_data.json";
    private static final String LEGACY_FILE = "otg_dimensions.json";
    /** Since version 3 a dimension generates from its stored seed; before, from the seed of the world. */
    private static final int VERSION = 3;
    private static final ObjectMapper mapper = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    @Data
    @NoArgsConstructor
    public static class StorageData {
        @JsonProperty("version")
        private int version = VERSION;

        @JsonProperty("dimensions")
        private Map<String, DimensionInfo> dimensions = new LinkedHashMap<>();

        @JsonProperty("gameRules")
        private Map<String, Map<String, Object>> gameRules = new LinkedHashMap<>();

        @JsonProperty("worldPreset")
        private String worldPreset;

        @JsonProperty("portals")
        private Map<String, List<String>> portals = new LinkedHashMap<>();
    }

    private final Path worldPath;
    private StorageData data;

    public BTEWorldStorage(Path worldPath) {
        this.worldPath = worldPath;
        this.data = new StorageData();
    }

    /**
     * The stored seeds by dimension name, before the world is loaded; empty before version 3. An older version of OTG
     * that opens the world rewrites the datapack files without them, but keeps the version and the seeds here.
     */
    public static Map<String, Long> readSeeds(Path worldPath) {
        Path storagePath = worldPath.resolve(STORAGE_FILE);
        Map<String, Long> seeds = new HashMap<>();
        if (!Files.exists(storagePath)) return seeds;
        try {
            StorageData stored = mapper.readValue(Files.readString(storagePath), StorageData.class);
            if (stored.getVersion() >= VERSION) {
                stored.getDimensions().forEach((name, info) -> seeds.put(name, info.getSeed()));
            }
        } catch (IOException e) {
            BTELog.error("Failed to read the seeds in {}: {}", storagePath, e.getMessage());
        }
        return seeds;
    }

    /** @param worldSeed the seed of the world, which dimensions from before version 3 generate from */
    public void load(long worldSeed) {
        Path storagePath = worldPath.resolve(STORAGE_FILE);
        Path legacyPath = worldPath.resolve(LEGACY_FILE);

        if (Files.exists(storagePath)) {
            loadCurrent(storagePath, worldSeed);
        } else if (Files.exists(legacyPath)) {
            migrateFromV1(legacyPath, worldSeed);
        } else {
            data = new StorageData();
        }
    }

    private void loadCurrent(Path storagePath, long worldSeed) {
        try {
            String json = Files.readString(storagePath);
            data = mapper.readValue(json, StorageData.class);
            if (data.getVersion() < VERSION) {
                data.getDimensions().values().forEach(info -> info.setSeed(worldSeed));
                data.setVersion(VERSION);
                save();
            }
            BTELog.info("Loaded {} OTG dimensions from storage", data.getDimensions().size());
        } catch (IOException e) {
            BTELog.error("Failed to load world storage, starting fresh: {}", e.getMessage());
            try {
                Files.move(storagePath, storagePath.resolveSibling(STORAGE_FILE + ".backup"));
            } catch (IOException ignored) {
                BTELog.error("Failed to backup corrupt storage file: {}", ignored.getMessage());
            }
            data = new StorageData();
        }
    }

    private void migrateFromV1(Path legacyPath, long worldSeed) {
        BTELog.info("Migrating from otg_dimensions.json to otg_world_data.json");
        try {
            String json = Files.readString(legacyPath);
            var legacyData = mapper.readTree(json);
            data = new StorageData();

            var dimsNode = legacyData.get("dimensions");
            if (dimsNode != null && dimsNode.isArray()) {
                for (var dimNode : dimsNode) {
                    try {
                        DimensionInfo info = mapper.treeToValue(dimNode, DimensionInfo.class);
                        info.setSeed(worldSeed);
                        data.getDimensions().put(info.getName(), info);
                    } catch (Exception e) {
                        BTELog.error("Skipping corrupt dimension entry during v1 migration: {}", e.getMessage());
                    }
                }
            }

            save();
            Files.move(legacyPath, legacyPath.resolveSibling(LEGACY_FILE + ".v1backup"));
            BTELog.info("Migration complete: {} dimensions migrated", data.getDimensions().size());
        } catch (IOException e) {
            BTELog.error("Failed to migrate v1 storage: {}", e.getMessage());
            data = new StorageData();
        }
    }

    public void save() {
        Path storagePath = worldPath.resolve(STORAGE_FILE);
        try {
            String json = mapper.writeValueAsString(data);
            DimensionDatapack.replaceFile(storagePath, json);
        } catch (IOException e) {
            BTELog.error("Failed to save world storage: {}", e.getMessage());
        }
    }

    public void addDimension(DimensionInfo info) {
        data.getDimensions().put(info.getName(), info);
        save();
    }

    public boolean removeDimension(String name) {
        boolean removed = data.getDimensions().remove(name) != null;
        if (removed) {
            save();
        }
        return removed;
    }

    public Optional<DimensionInfo> getDimension(String name) {
        return Optional.ofNullable(data.getDimensions().get(name));
    }

    public List<DimensionInfo> getAllDimensions() {
        return new ArrayList<>(data.getDimensions().values());
    }

    public boolean exists(String name) {
        return data.getDimensions().containsKey(name);
    }

    public void putGameRules(String dimensionKey, Map<String, Object> rules) {
        data.getGameRules().put(dimensionKey, new LinkedHashMap<>(rules));
        save();
    }

    public Optional<Map<String, Object>> getGameRules(String dimensionKey) {
        return Optional.ofNullable(data.getGameRules().get(dimensionKey));
    }

    public Map<String, Map<String, Object>> getAllGameRules() {
        return Collections.unmodifiableMap(data.getGameRules());
    }

    public void removeGameRules(String dimensionKey) {
        if (data.getGameRules().remove(dimensionKey) != null) {
            save();
        }
    }

    public @javax.annotation.Nullable String getWorldPreset() {
        return data.getWorldPreset();
    }

    public void setWorldPreset(String name) {
        data.setWorldPreset(name);
        save();
    }

    public Map<String, List<String>> getPortals() {
        return data.getPortals();
    }

    public void setPortals(Map<String, List<String>> portals) {
        data.setPortals(new LinkedHashMap<>(portals));
        save();
    }
}
