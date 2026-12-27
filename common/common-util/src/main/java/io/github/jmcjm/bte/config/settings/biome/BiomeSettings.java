package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.ConfigFile;
import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.io.IConfigFunctionProvider;
import io.github.jmcjm.bte.config.io.KeptSettingTexts;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settings.biome.generated.BiomePlacementSettings;
import io.github.jmcjm.bte.config.settings.biome.generated.BiomeStructureTagSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.interfaces.ICustomStructureGen;
import io.github.jmcjm.bte.interfaces.ISaplingSpawner;
import io.github.jmcjm.bte.util.biome.BTEBiomeID;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.minecraft.SaplingType;
import lombok.Getter;
import lombok.Setter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * BiomeSettings - represents any BiomeConfig-style config file
 * Settings are stored in, written from and read to ConfigSections.
 * Must be instantiated either as a BiomeConfig, with all config sections present
 * or as a BiomeTemplate, with any sections present.
 */
@Getter
public abstract class BiomeSettings implements ConfigFile, Cloneable {
    @Getter
    protected final Path configPath;
    protected TemplateConfig templateConfig = null;
    protected IdentitySettings identitySettings = null;
    protected MobSettings mobSettings = null;
    protected BiomePlacementConfig generationSettings = null;
    protected BiomeStructureSettings structureSettings = null;
    protected BiomeTerrainSettings terrainSettings = null;
    protected BiomeVisualSettings visualSettings = null;
    protected SurfaceSettings surfaceSettings = null;
    protected BiomeResourceSettings resourceSettings = null;
    protected UndergroundBiomeSettings undergroundSettings = null;

    protected BiomeTagSettings biomeTagSettings = null;
    protected BiomeStructureTagConfig biomeStructureTagConfig = null;

    private final String configName;
    private final KeptSettingTexts keptSettingTexts;
    @Getter
    @Setter
    protected ICustomStructureGen structureGen;

    // BTE biome registration fields - needed for both BiomeConfig and BiomeTemplate
    @Getter
    protected BTEBiomeID BTEBiomeID;
    @Setter
    @Getter
    protected IBiomeResourceLocation registryKey;

    public void setBTEBiomeId(int id) {
        this.BTEBiomeID = new BTEBiomeID(id, this.getRegistryKey(), this.getConfigName());
    }

    protected BiomeSettings(SettingsMap reader, DimensionPresetSettings presetSettings, IConfigFunctionProvider provider) {
        this.configName = reader.getName();
        this.configPath = reader.getPath();
        this.keptSettingTexts = reader.getKeptSettingTexts();
        renameOldSettings(reader);
        readDefaultSettings(reader, presetSettings, provider);
    }

    /** The same settings, with the registry key, the id and other values that loading adds apart from the original. */
    @Override
    public BiomeSettings clone() {
        try {
            return (BiomeSettings) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public String getConfigName() {
        return configName;
    }

    // Misc

    // DimensionPresetConfig getters
    // TODO: Ideally, don't contain presetConfig within biomeconfig,
    // use a parent object that holds both, like a worldgenregion.

    abstract public boolean biomeConfigsHaveReplacement();

    // Inheritance

    // Height / volatility
    public double getCHCData(int controlLayer) {
        double[] chc = this.getTerrainSettings().getCustomHeightControl();
        if (controlLayer < 0 || controlLayer >= chc.length) {
            io.github.jmcjm.bte.util.BTELog.error("CHC index out of bounds! controlLayer={}, chc.length={}, biome={}", controlLayer, chc.length, this.getConfigName());
            return 0.0;
        }
        return chc[controlLayer];
    }

    // BTE Custom structures (BO's)

    public List<List<String>> getCustomStructureNames() {
        List<List<String>> customStructureNamesByGen = new ArrayList<>();
        for (ICustomStructureGen structureGens : this.getResourceSettings().getCustomStructures()) {
            List<String> customStructureNames = Arrays.asList(structureGens.getObjectNames());
            customStructureNamesByGen.add(customStructureNames);
        }
        return customStructureNamesByGen;
    }

    // Saplings

    public ISaplingSpawner getSaplingGen(SaplingType type) {
        ISaplingSpawner gen = this.resourceSettings.getSaplingGrowers().get(type);
        if (gen == null && type.growsTree()) {
            gen = this.resourceSettings.getSaplingGrowers().get(SaplingType.All);
        }
        return gen;
    }

    public ISaplingSpawner getCustomSaplingGen(LocalMaterialData materialData, boolean wideTrunk) {
        if (wideTrunk) {
            ISaplingSpawner spawner = this.resourceSettings.getCustomBigSaplingGrowers().get(materialData);
            if (spawner != null) {
                return spawner;
            }
        }
        return this.resourceSettings.getCustomSaplingGrowers().get(materialData);
    }
    // Misc
    public List<ConfigFunction<BiomeSettings>> getResourceQueue() {
        return this.getResourceSettings().getResourceQueue();
    }
    @Override
    public void renameOldSettings(SettingsMap settings)
    {
        settings.renameOldSetting("DisableNotchHeightControl", BiomeTerrainSettings.DISABLE_BIOME_HEIGHT);
        settings.renameOldSetting("BiomeDictId", BiomeTagSettings.BIOME_TAGS);
        settings.renameOldSetting("BiomeDictTags", BiomeTagSettings.BIOME_TAGS);
        settings.renameOldSetting("TemplateBiomeType", BiomeTagSettings.BIOME_TYPE);
        settings.renameOldSetting("IsleInBiome", BiomePlacementSettings.ISLE_IN_BIOMES);
        settings.renameOldSetting("BiomeIsBorder", BiomePlacementSettings.BORDER_IN_BIOMES);
        settings.renameOldSetting("BiomeColor", BiomePlacementSettings.BIOME_MAP_COLOR);
        settings.renameOldSetting("MaxAverageHeight", BiomeTerrainSettings.PEAK_FACTOR);
        settings.renameOldSetting("MaxAverageDepth", BiomeTerrainSettings.VALLEY_FACTOR);
    }

    protected void readDefaultSettings(SettingsMap settingsMap, DimensionPresetSettings presetSettings, IConfigFunctionProvider provider) {
        templateConfig = TemplateConfig.buildTemplateSettings(settingsMap);
        identitySettings = IdentitySettings.buildIdentitySettings(settingsMap, presetSettings);
        mobSettings = MobSettings.getMobSettings(settingsMap);
        generationSettings = BiomePlacementConfig.getGenerationSettings(settingsMap, presetSettings.getGenerationSettings());
        structureSettings = BiomeStructureSettings.getBiomeStructureSettings(settingsMap, presetSettings.getStructureSettings());
        terrainSettings = BiomeTerrainSettings.getBiomeTerrainSettings(settingsMap, presetSettings.getTerrainSettings(), presetSettings.getWorldInfo().getHeight());
        visualSettings = BiomeVisualSettings.getBiomeVisualSettings(settingsMap, presetSettings.getVisualSettings());

        biomeTagSettings = BiomeTagSettings.getBiomeTagConfig(settingsMap, identitySettings);
        biomeStructureTagConfig = BiomeStructureTagConfig.getBiomeStructureTagConfig(settingsMap, structureSettings);

        surfaceSettings = SurfaceSettings.getSurfaceSettings(
                settingsMap,
                presetSettings.getBlockSettings(),
                presetSettings.getTerrainSettings()
                );

        resourceSettings = BiomeResourceSettings.getResourceSettings(
                presetSettings.getResourceSettings(),
                new ArrayList<>(
                        settingsMap.getConfigFunctions(
                                this,
                                provider,
                                presetSettings.getConfigName()
                        )));

        undergroundSettings = UndergroundBiomeSettings.getUndergroundBiomeSettings(settingsMap);
    }

    @Override
    public void writeConfigSettings(SettingsMap writer) {
        if (identitySettings != null)
            writeConfigSection(writer, identitySettings);
        if (generationSettings != null)
            writeConfigSection(writer, generationSettings);
        if (terrainSettings != null)
            writeConfigSection(writer, terrainSettings);
        if (surfaceSettings != null)
            writeConfigSection(writer, surfaceSettings);
        if (visualSettings != null) {
            writeConfigSection(writer, visualSettings);
            visualSettings.writeLegacyColors(writer);
        }
        if (resourceSettings != null) {
            writeConfigSection(writer, resourceSettings);
            writer.addConfigFunctions(resourceSettings.getResourceQueue());
            writer.addConfigFunctions(resourceSettings.getSaplingGrowers().values());
            writer.addConfigFunctions(resourceSettings.getCustomSaplingGrowers().values());
            writer.addConfigFunctions(resourceSettings.getCustomBigSaplingGrowers().values());
        }
        if (structureSettings != null)
            writeConfigSection(writer, structureSettings);
        if (mobSettings != null)
            writeConfigSection(writer, mobSettings);
        if (biomeTagSettings != null) {
            writeConfigSection(writer, biomeTagSettings);
            biomeTagSettings.writeBiomeCategory(writer);
        }
        if (biomeStructureTagConfig != null) {
            if (biomeStructureTagConfig.isDisplayAllStructureTags()) {
                writeConfigSection(writer, biomeStructureTagConfig);
            } else {
                writer.putSetting(BiomeStructureTagSettings.DISPLAY_ALL_STRUCTURE_TAGS, biomeStructureTagConfig);
                writeAlteredConfigSection(writer, biomeStructureTagConfig);
            }
        }
        if (undergroundSettings != null)
            writeConfigSection(writer, undergroundSettings);
    }

    public void writeConfigSection(SettingsMap writer, ConfigSection section) {
        writer.header1(section.getSectionName(), section.getSectionComment());


        for (Setting<?> setting : section.getSettingsList()) {
            writer.putSetting(setting, section);
        }
    }

    public void writeAlteredConfigSection(SettingsMap writer, ConfigSection section) {
        writer.header2(section.getSectionName(), section.getSectionComment());

        for (Setting<?> setting : section.getAlteredSettings()) {
            writer.putSetting(setting, section);
        }
    }
}
