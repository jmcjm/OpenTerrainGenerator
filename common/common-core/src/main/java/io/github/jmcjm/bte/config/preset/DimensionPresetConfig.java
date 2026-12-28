package io.github.jmcjm.bte.config.preset;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.biome.BiomeGroupFunction;
import io.github.jmcjm.bte.config.biome.BiomeResourcesManager;
import io.github.jmcjm.bte.config.biome.TemplateBiome;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.preset.*;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import lombok.Getter;
import lombok.Setter;

import java.nio.file.Path;
import java.util.*;

/**
 * DimensionPresetConfig.ini classes
 * <p>
 * DimensionPresetSettings defines anything that's used/exposed between projects.
 * DimensionPresetConfig contains only fields/methods used for io/serialisation/instantiation.
 * <p>
 * DimensionPresetConfig should be used only in common-core and platform-specific layers, when reading/writing settings on app start.
 * DimensionPresetSettings should be used wherever settings are used in code.
 */
@Getter
@Setter
public class DimensionPresetConfig extends DimensionPresetSettings implements Cloneable {
    public static final HashMap<String, Class<? extends ConfigFunction<?>>> CONFIG_FUNCTIONS = new HashMap<>();
    public static final Setting<List<String>> NORMAL_BIOMES = Settings.stringListSetting(
        "NormalBiomes", "Desert", "Forest", "Extreme Hills", "Swampland", "Plains", "Taiga", "Jungle", "River"
    );
    public static final Setting<List<String>> ICE_BIOMES = Settings.stringListSetting("IceBiomes", "Ice Plains");

    static {
        CONFIG_FUNCTIONS.put("BiomeGroup", BiomeGroupFunction.class);
        CONFIG_FUNCTIONS.put("TemplateBiome", TemplateBiome.class);
    }

    protected boolean biomeConfigsHaveReplacement = false;
    protected int maxSmoothRadius = 2;
    protected NoiseCaveSettings noiseCaveSettings;

    public DimensionPresetConfig(Path settingsDir, SettingsMap settingsReader, ArrayList<String> biomes) {
        super(settingsReader.getName(), settingsReader.getKeptSettingTexts());
        this.renameOldSettings(settingsReader);
        presetInfo = DimensionPresetInfo.buildPresetInfo(settingsReader);
        visualSettings = VisualSettings.builder().fogColor(settingsReader.getSetting(VisualSettings.PRESET_FOG_COLOR)).build();
        blockSettings = BlockSettings.getBlockSettings(settingsReader);
        dimensionSettings = DimensionSettings.getDimensionSettings(settingsReader);
        dimensionTravelSettings = DimensionTravelSettings.getDimensionTravelSettings(settingsReader);
        playerRuleSettings = PlayerRuleSettings.getPlayerRuleSettings(settingsReader);
        generationSettings = GenerationSettings.getGenerationSettings(
                this, settingsReader, DimensionPresetResourcesManager.get(), biomes, settingsDir);
        resourceSettings = ResourceSettings.getResourceSettings(settingsReader);
        terrainSettings = TerrainSettings.getTerrainSettings(settingsReader);
        noiseCaveSettings = NoiseCaveSettings.getNoiseCaveSettings(settingsReader);
        imageSettings = ImageSettings.getImageSettings(settingsReader);
        structureSettings = StructureSettings.getStructureSettings(settingsReader);
        carverSettings = CarverSettings.getCarverSettings(settingsReader, terrainSettings);
        spawnSettings = SpawnSettings.getSpawnSettings(settingsReader);
        portalSettings = PortalSettings.getPortalSettings(settingsReader);
        gameRuleSettings = GameRuleSettings.getGameRuleSettings(settingsReader);
    }

    /** The same settings, with the values that loading biomes adds apart from the original. */
    @Override
    public DimensionPresetConfig clone() {
        try {
            return (DimensionPresetConfig) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    public LocalMaterialData getBedrockBlockReplaced(ReplaceBlockMatrix replaceBlocks, int y) {
        if (replaceBlocks.replacesBedrock) {
            return this.getBlockSettings().getBedrockBlock().parseWithBiomeAndHeight(this.biomeConfigsHaveReplacement, replaceBlocks, y);
        }
        return this.getBlockSettings().getBedrockBlock();
    }

    @Override
    public void renameOldSettings(SettingsMap reader) {
        // Put BiomeMode in compatibility mode when NormalBiomes is found and create default groups
        if (reader.hasSetting(NORMAL_BIOMES)) {
            int landSize = reader.getSetting(GenerationSettings.LAND_SIZE);
            int landRarity = reader.getSetting(GenerationSettings.LAND_RARITY);
            List<String> normalBiomes = reader.getSetting(NORMAL_BIOMES);

            BiomeGroupFunction normalGroup = new BiomeGroupFunction(this, BiomeGroupNames.NORMAL, landSize, landRarity, normalBiomes);

            List<String> iceBiomes = reader.getSetting(ICE_BIOMES);
            BiomeGroupFunction iceGroup = new BiomeGroupFunction(this, BiomeGroupNames.ICE, 3, 90, iceBiomes);

            reader.addConfigFunctions(Arrays.asList(normalGroup, iceGroup));
        }

        // Rename old settings

        reader.renameOldSetting("SpawnPointSet", SpawnSettings.FIXED_SPAWN_POINT);
        reader.renameOldSetting("EvenCaveDistrubution", CarverSettings.EVEN_CAVE_DISTRIBUTION);
        reader.renameOldSetting("WorldFog", VisualSettings.PRESET_FOG_COLOR);
        reader.renameOldSetting("BedrockobBlock", BlockSettings.BEDROCK_BLOCK);
        reader.renameOldSetting("DimensionPortalMaterials", PortalSettings.PORTAL_BLOCKS);
        reader.renameOldSetting("ShortPresetName", DimensionPresetInfo.REGISTRY_NAME);
    }

    @Override
    public Path getConfigPath() {
        return null;
    }

    @Override
    public void writeConfigSettings(SettingsMap writer) {
        writer.putSetting(Constants.ConfigVersionSetting, Constants.ConfigVersion);
        DimensionPresetWriter.writePresetConfig(this, writer);
    }

    public static class BiomeGroupNames
    {
        public static final String NORMAL = "NormalBiomes";
        public static final String ICE = "IceBiomes";
        public static final String COLD = "ColdBiomes";
        public static final String HOT = "HotBiomes";
        public static final String MESA = "MesaBiomes";
        public static final String JUNGLE = "JungleBiomes";
        public static final String MEGA_TAIGA = "Mega TaigaBiomes";
    }
}
