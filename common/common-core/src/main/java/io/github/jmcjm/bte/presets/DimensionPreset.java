package io.github.jmcjm.bte.presets;

import java.nio.file.Path;
import java.util.*;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeTemplate;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.util.biome.BTEBiomeID;
import lombok.Getter;

/**
 * Represents a BTE dimension preset, with all its world and biome configs,
 * stored in /config/BetterTerrainEngine/DimensionPresets/\<PresetName\>/.
 */
public class DimensionPreset {
    @Getter
    private final Path folder;
    @Getter
    private final String folderName;
    @Getter
    private final String registryName;

    // Note: Since we're not using Supplier<>, we need to be careful about any classes fetching
    // and caching our worldconfig/biomeconfigs etc, or they won't update when reloaded from disk.
    // BiomeGen and ChunkGen cache some settings during a session, so they'll only update on world exit/rejoin.
    @Getter
    private DimensionPresetConfig config;

    private final List<BiomeConfig> biomeConfigList;

    private final List<BiomeTemplate> biomeTemplateList;

    private HashMap<BTEBiomeID, BiomeConfig> biomeConfigs = new HashMap<>();
    private HashMap<String, BiomeTemplate> biomeTemplates = new HashMap<>();

    private HashSet<BTEBiomeID> biomeIDS = new HashSet<>();
    @Getter
    private int majorVersion;
    @Getter
    private String author;
    @Getter
    private String description;

    public DimensionPreset(Path folder, DimensionPresetConfig config, List<BiomeConfig> biomeConfigList, List<BiomeTemplate> biomeTemplateList) {
        this.folder = folder;
        this.folderName = folder.toFile().getName();
        this.registryName = config.getPresetInfo().getRegistryName();
        this.config = config;
        this.author = config.getPresetInfo().getAuthor();
        this.description = config.getPresetInfo().getDescription();
        this.majorVersion = config.getPresetInfo().getMajorVersion();
        this.biomeTemplateList = biomeTemplateList;
        this.biomeConfigList = biomeConfigList;

        this.biomeConfigList.forEach(bc -> {
            BTEBiomeID biomeID = bc.getBTEBiomeID();
            biomeIDS.add(biomeID);
            biomeConfigs.put(biomeID, bc);
        });

        this.biomeTemplateList.forEach(bt -> {
            biomeTemplates.put(bt.getConfigName(), bt);
        });
    }

    public void update(DimensionPreset preset) {
        this.config = preset.config;
        this.biomeConfigs = preset.biomeConfigs;
        this.biomeTemplates = preset.biomeTemplates;
        this.biomeIDS = preset.biomeIDS;
        this.author = preset.author;
        this.description = preset.description;
        this.majorVersion = preset.majorVersion;
    }

    public BiomeSettings getBiomeConfig(String biomeName) {
        BTEBiomeID biomeID = getBiomeID(biomeName);
        return this.biomeConfigs.get(biomeID);
    }

    public BTEBiomeID getBiomeID(String biomeName) {
        for (BTEBiomeID biomeID : this.biomeIDS) {
            if (biomeID.biomeName().equals(biomeName)) {
                return biomeID;
            }
        }
        return null;
    }


    public ArrayList<BiomeConfig> getBiomeConfigList() {
        return new ArrayList<>(this.biomeConfigList);
    }

    public ArrayList<BiomeTemplate> getBiomeTemplateList() {
        return new ArrayList<>(this.biomeTemplateList);
    }

    @Override
    public String toString() {
        return this.folderName;
    }

    public List<String> getDimensionNames() {
        return getConfig().getDimensionSettings().getDefaultDimensions()
                .stream()
                .map(
                        string -> string.equalsIgnoreCase("this")
                                ? Constants.MOD_ID_SHORT + ':' + getRegistryName()
                                : string)
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList();
    }
}
