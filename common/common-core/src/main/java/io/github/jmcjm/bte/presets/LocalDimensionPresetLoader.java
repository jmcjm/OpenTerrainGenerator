package io.github.jmcjm.bte.presets;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeResourcesManager;
import io.github.jmcjm.bte.config.biome.BiomeTemplate;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.logging.LogCategory;

/**
 * Base class for preset loading. Loads presets from disk and provides
 * global ID mapping and generation data. Subclassed by SharedDimensionPresetBiomeLoader
 * in the shared platform module for MC-dependent biome registration.
 *
 * Not abstract — can be used directly for testing or headless operation.
 */
public class LocalDimensionPresetLoader {
    protected final File presetsDir;
    // Replaced whole after a load succeeds, so a reader never sees a half-filled map.
    protected volatile Map<String, DimensionPreset> presets = new HashMap<>();
    protected volatile Map<String, String> aliasMap = new HashMap<>();
    private Map<String, IBiome[]> globalIdMapping = new java.util.concurrent.ConcurrentHashMap<>();
    private Map<String, BiomeLayerData> presetGenerationData = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, DimensionPreset> guests = new java.util.concurrent.ConcurrentHashMap<>();
    private volatile boolean loaded;

    public LocalDimensionPresetLoader(Path bteRootFolder) {
        this.presetsDir = getPresetsDir(bteRootFolder).toFile();
    }

    private static Path getPresetsDir(Path bteRootFolder) {
        return Paths.get(bteRootFolder.toString(), File.separator + Constants.DIMENSION_PRESETS_FOLDER);
    }

    public IMaterialReader getMaterialReader() {
        return BTEMaterialReader.get();
    }


    // Presets are read on first use, not at mod start: their block ids resolve only against a complete block registry,
    // and other mods register their blocks after BTE starts (NeoForge after every mod constructor, Fabric in mod order).
    // The first use is the data pack registry load, which both loaders run after block registration.
    protected void ensureLoaded() {
        if (!this.loaded) {
            synchronized (this) {
                if (!this.loaded) {
                    loadDimensionPresetsFromDisk();
                }
            }
        }
    }

    public DimensionPreset getDimensionPresetByShortNameOrFolderName(String name) {
        ensureLoaded();
        // Example: preset is stored as "Biome Bundle v7", but also accepts "Biome Bundle"
        if (aliasMap.containsKey(name)) {
            return this.presets.get(aliasMap.get(name));
        }
        return this.presets.get(name);
    }

    public DimensionPreset getDimensionPresetByFolderName(String name) {
        ensureLoaded();
        DimensionPreset guest = this.guests.get(name);
        return guest != null ? guest : this.presets.get(name);
    }

    /**
     * Lets a chunk generator find a preset that no world uses, such as one with unsaved changes, under a name of its
     * own. It is in no list of presets and no registry.
     */
    public void addGuest(String name, DimensionPreset preset, IBiome[] biomesById, BiomeLayerData generationData) {
        this.guests.put(name, preset);
        putGlobalIdMapping(name, biomesById);
        putPresetGenerationData(name, generationData);
    }

    public void removeGuest(String name) {
        this.guests.remove(name);
        removeBiomeData(name);
    }

    public ArrayList<DimensionPreset> getAllDimensionPresets() {
        ensureLoaded();
        return new ArrayList<DimensionPreset>(presets.values());
    }

    public Set<String> getAllDimensionPresetFolderNames() {
        ensureLoaded();
        return presets.keySet();
    }

    public String getDefaultDimensionPresetFolderName() {
        ensureLoaded();
        return this.presets.keySet().isEmpty() ? Constants.DEFAULT_PRESET_NAME
                : this.presets.containsKey(Constants.DEFAULT_PRESET_NAME)
                ? Constants.DEFAULT_PRESET_NAME
                : (String) this.presets.keySet().toArray()[0];
    }

    public synchronized void loadDimensionPresetsFromDisk() {
        ConfigReadLocation.resetReports();
        HashMap<String, DimensionPreset> loadedPresets = new HashMap<>();
        HashMap<String, String> loadedAliases = new HashMap<>();

        if (this.presetsDir.exists() && this.presetsDir.isDirectory()) {
            BTELog.info(LogCategory.CONFIGS, "Loading presets from {}", this.presetsDir);
            for (File presetDir : Objects.requireNonNull(this.presetsDir.listFiles())) {
                if (presetDir.isDirectory()) {
                    for (File file : Objects.requireNonNull(presetDir.listFiles())) {
                        if (file.getName().equals(Constants.DIMENSION_PRESET_CONFIG_FILE) || file.getName().equals(Constants.LEGACY_WORLD_CONFIG_FILE)) {
                            DimensionPreset preset = loadPreset(presetDir.toPath());
                            if (loadedAliases.containsKey(preset.getRegistryName())) {
                                BTELog.error(LogCategory.MAIN,
                                        "Duplicate preset registry name found: {}. DimensionPreset {} will be ignored.",
                                        preset.getRegistryName(), preset.getFolderName());
                                continue;
                            } else {
                                loadedPresets.put(preset.getFolderName(), preset);
                                loadedAliases.put(preset.getRegistryName(), preset.getFolderName());
                            }
                            break;
                        }
                    }
                }
            }
        } else {
            BTELog.info(LogCategory.CONFIGS, "No presets found in {}", this.presetsDir);
        }

        this.presets = loadedPresets;
        this.aliasMap = loadedAliases;
        this.loaded = true;
    }

    public static DimensionPreset loadPreset(Path presetDir) {
        try (BlockFallbacks.Scope ignored = BlockFallbacks.load(presetDir).enter()) {
            return readPreset(presetDir);
        }
    }

    private static DimensionPreset readPreset(Path presetDir) {
        DimensionPresetConfig presetConfig = DimensionPresetConfigLoader.loadPresetConfig(presetDir);
        List<BiomeTemplate> biomeTemplatesImmutable = BiomeConfigLoader.loadBiomeTemplates(presetDir, presetConfig);
        List<BiomeSettings> biomeSettingsImmutable = BiomeConfigLoader.loadBiomeConfigs(presetDir, presetConfig);
        List<BiomeTemplate> biomeTemplates = new ArrayList<>(biomeTemplatesImmutable);
        List<BiomeConfig> biomeConfigs = new ArrayList<>();
        biomeSettingsImmutable.forEach(bs -> {
            if (bs instanceof BiomeTemplate bt) biomeTemplates.add(bt);
            if (bs instanceof BiomeConfig bc) biomeConfigs.add(bc);
        });

        return new DimensionPreset(presetDir, presetConfig, biomeConfigs, biomeTemplates);
    }

    public static List<DimensionPreset> loadDimensionPresetsFromDisk(Path bteRootFolder) {
        Path presetsDir = getPresetsDir(bteRootFolder);
        if (!presetsDir.toFile().exists()) {
            BTELog.info(LogCategory.CONFIGS, "No presets found in {}", presetsDir);
            return Collections.emptyList();
        }
        List<Path> presetDirectories = DimensionPresetConfigLoader.findPresetDirectories(presetsDir);
        List<DimensionPreset> presets = new ArrayList<>();
        for (Path presetDir : presetDirectories) {
            presets.add(loadPreset(presetDir));
        }
        return presets;
    }

    public IBiome[] getGlobalIdMapping(String presetFolderName) {
        return globalIdMapping.get(presetFolderName);
    }

    public Map<String, BiomeLayerData> getPresetGenerationData() {
        return this.presetGenerationData;
    }

    protected void putGlobalIdMapping(String presetFolderName, IBiome[] mapping) {
        this.globalIdMapping.put(presetFolderName, mapping);
    }

    protected void putPresetGenerationData(String presetFolderName, BiomeLayerData data) {
        this.presetGenerationData.put(presetFolderName, data);
    }

    protected void clearBiomeData() {
        this.globalIdMapping = new java.util.concurrent.ConcurrentHashMap<>();
        this.presetGenerationData = new java.util.concurrent.ConcurrentHashMap<>();
    }

    protected void removeBiomeData(String presetFolderName) {
        this.globalIdMapping.remove(presetFolderName);
        this.presetGenerationData.remove(presetFolderName);
    }

}
