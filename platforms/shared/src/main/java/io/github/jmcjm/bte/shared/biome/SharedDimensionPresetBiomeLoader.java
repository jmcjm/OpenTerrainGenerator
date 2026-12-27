package io.github.jmcjm.bte.shared.biome;

import java.io.File;
import java.nio.file.Path;
import java.util.*;

import io.github.jmcjm.bte.biome.BiomePlan;
import io.github.jmcjm.bte.biome.BiomePlanResolver;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeTemplate;
import io.github.jmcjm.bte.config.biome.TemplateBiome;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeStructureTagConfig;
import io.github.jmcjm.bte.config.settings.preset.StructureSettings;
import io.github.jmcjm.bte.config.settings.biome.BiomeTagSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.MCBiomeResourceLocation;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;
import io.github.jmcjm.bte.util.logging.LogCategory;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Used directly by Fabric and NeoForge, each passing its own {@link BiomePlatformAdapter}. */
public class SharedDimensionPresetBiomeLoader extends LocalDimensionPresetLoader {
    // Static fields for bootstrap context holders (set by BiomeDataMixin, overridden by BTERegistryHelper)
    public static HolderGetter<PlacedFeature> PLACED_FEATURE_HOLDER;
    public static HolderGetter<WorldCarver> CONFIGURED_CARVER_HOLDER;
    public static boolean BIOME_DATA_INITIALIZED = false;

    private static final Map<ResourceKey<Biome>, BiomeStructureTagConfig> structureTagConfigs = new LinkedHashMap<>();
    private static final Map<ResourceKey<Biome>, BiomeTagSettings> biomeTagConfigs = new LinkedHashMap<>();
    // VanillaBiome setting per BTE biome, consumed by BTETagBinder after the vanilla tags are
    // loaded. Kept next to the tag configs so both survive a datapack reload the same way.
    private static final Map<ResourceKey<Biome>, String> vanillaBiomeIds = new LinkedHashMap<>();
    // World-level structure switches of the dimension each BTE biome belongs to; BTETagBinder
    // keeps a biome out of a has_structure tag its dimension switches off.
    private static final Map<ResourceKey<Biome>, StructureSettings> worldStructureSettings = new LinkedHashMap<>();

    public static Map<ResourceKey<Biome>, BiomeStructureTagConfig> getStructureTagConfigs() {
        return structureTagConfigs;
    }

    public static Map<ResourceKey<Biome>, BiomeTagSettings> getBiomeTagConfigs() {
        return biomeTagConfigs;
    }

    public static Map<ResourceKey<Biome>, String> getVanillaBiomeIds() {
        return vanillaBiomeIds;
    }

    public static Map<ResourceKey<Biome>, StructureSettings> getWorldStructureSettings() {
        return worldStructureSettings;
    }

    private final BiomePlatformAdapter platformAdapter;
    private Map<String, List<ResourceKey<Biome>>> biomesByPresetFolderName = new LinkedHashMap<>();

    public SharedDimensionPresetBiomeLoader(Path bteRootFolder, BiomePlatformAdapter platformAdapter) {
        super(bteRootFolder);
        this.platformAdapter = platformAdapter;
    }

    public List<ResourceKey<Biome>> getBiomeResourceKeys(String presetFolderName) {
        return this.biomesByPresetFolderName.get(presetFolderName);
    }

    public void reloadPresetFromDisk(String presetFolderName, WritableRegistry<Biome> biomeRegistry) {
        ensureLoaded();
        clearBiomeData();
        this.biomesByPresetFolderName = new LinkedHashMap<>();
        structureTagConfigs.clear();
        biomeTagConfigs.clear();
        vanillaBiomeIds.clear();
        worldStructureSettings.clear();

        if (this.presetsDir.exists() && this.presetsDir.isDirectory()) {
            for (File presetDir : Objects.requireNonNull(this.presetsDir.listFiles())) {
                if (presetDir.isDirectory() && presetDir.getName().equals(presetFolderName)) {
                    for (File file : Objects.requireNonNull(presetDir.listFiles())) {
                        if (file.getName().equals(Constants.DIMENSION_PRESET_CONFIG_FILE)) {
                            DimensionPreset preset = loadPreset(presetDir.toPath());
                            DimensionPreset existingPreset = this.presets.get(preset.getFolderName());
                            existingPreset.update(preset);
                            break;
                        }
                    }
                }
            }
        }
        registerBiomes(biomeRegistry);
    }

    public void reRegisterBiomes(String presetFolderName, WritableRegistry<Biome> biomeRegistry) {
        removeBiomeData(presetFolderName);
        this.biomesByPresetFolderName.remove(presetFolderName);
        registerBiomes(biomeRegistry);
    }

    public void registerBiomes() {
        registerBiomes(null);
    }

    public void registerBiomes(WritableRegistry<Biome> biomeRegistry) {
        ensureLoaded();
        for (DimensionPreset preset : this.presets.values()) {
            registerBiomesForPreset(preset, biomeRegistry);
        }
    }

    private void registerBiomesForPreset(DimensionPreset preset, WritableRegistry<Biome> biomeRegistry) {
        if (!BIOME_DATA_INITIALIZED) {
            throw new IllegalStateException("BiomeDataMixin not initialized");
        }
        PresetBiomes biomes = buildBiomes(preset, biomeRegistry, PLACED_FEATURE_HOLDER, CONFIGURED_CARVER_HOLDER, this.platformAdapter);
        BiomeRegistrar.RegistrationResult result = biomes.registered();
        this.biomesByPresetFolderName.put(preset.getFolderName(), result.presetBiomes());
        result.colorSettings().forEach(BiomeColorSync::record);
        structureTagConfigs.putAll(result.structureTagConfigs());
        biomeTagConfigs.putAll(result.biomeTagConfigs());
        vanillaBiomeIds.putAll(result.vanillaBiomeIds());
        worldStructureSettings.putAll(result.worldStructureSettings());
        putGlobalIdMapping(preset.getFolderName(), result.globalIdMapping());
        putPresetGenerationData(preset.getFolderName(), biomes.generationData());
    }

    public record PresetBiomes(BiomeRegistrar.RegistrationResult registered, BiomeLayerData generationData) {}

    /** Registers the biomes of a preset in {@code biomeRegistry} and resolves its layers, without a trace anywhere else. */
    public static PresetBiomes buildBiomes(
            DimensionPreset preset,
            WritableRegistry<Biome> biomeRegistry,
            HolderGetter<PlacedFeature> featureHolder,
            HolderGetter<WorldCarver> carverHolder,
            BiomePlatformAdapter platformAdapter
    ) {
        DimensionPresetSettings presetConfig = preset.getConfig();

        List<BiomeConfig> biomeConfigs = preset.getBiomeConfigList();
        List<BiomeTemplate> biomeTemplates = preset.getBiomeTemplateList();

        Map<String, BiomeSettings> biomeConfigsByName = new HashMap<>();
        Map<IBiomeResourceLocation, BiomeSettings> biomeConfigsByResourceLocation = new LinkedHashMap<>();
        List<String> blackListedBiomes = presetConfig.getGenerationSettings().getBlackListedBiomes();

        processTemplateBiomes(preset.getFolderName(), presetConfig, biomeTemplates, biomeConfigsByResourceLocation, biomeConfigsByName, blackListedBiomes, biomeRegistry, platformAdapter);

        for (BiomeConfig biomeConfig : biomeConfigs) {
            if (!biomeConfig.getIdentitySettings().isTemplateForBiome()) {
                IBiomeResourceLocation bteLocation = new BTEBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(), biomeConfig.getIdentitySettings().getBiomeName());
                biomeConfig.setRegistryKey(bteLocation);
                biomeConfigsByResourceLocation.put(bteLocation, biomeConfig);
                biomeConfigsByName.put(biomeConfig.getIdentitySettings().getBiomeName(), biomeConfig);
            }
        }

        MobInheritanceHandler.handleMobInheritance(biomeRegistry, biomeConfigs);

        BiomePlan plan = BiomePlanResolver.resolve(presetConfig, biomeConfigsByResourceLocation, biomeConfigsByName);

        BiomeFactory biomeFactory = new BiomeFactory(featureHolder, carverHolder, biomeRegistry);
        BiomeRegistrar.RegistrationResult result = BiomeRegistrar.register(
                plan, biomeConfigsByResourceLocation, biomeFactory,
                presetConfig, biomeRegistry, platformAdapter::createPlatformBiome);

        BiomeLayerData data = new BiomeLayerData(
                preset.getFolder(), presetConfig, plan.oceanBiomeConfig(), plan.oceanTemperatures(),
                plan.groupRegistry(), plan.biomeDepths(), plan.groupDepths(),
                plan.isleBiomesAtDepth(), plan.borderBiomesAtDepth(), plan.biomeIdsByName(),
                plan.biomeColorMap(), result.globalIdMapping()
        );

        return new PresetBiomes(result, data);
    }

    private static void processTemplateBiomes(
        String presetFolderName,
        DimensionPresetSettings presetConfig,
        List<BiomeTemplate> biomeTemplates,
        Map<IBiomeResourceLocation, BiomeSettings> biomeConfigsByResourceLocation,
        Map<String, BiomeSettings> biomeConfigsByName,
        List<String> blackListedBiomes,
        Registry<Biome> biomeRegistry,
        BiomePlatformAdapter platformAdapter
    ) {
        if (!(presetConfig instanceof DimensionPresetConfig)) {
            return;
        }

        for (TemplateBiome templateBiome : ((DimensionPresetConfig) presetConfig).getGenerationSettings().getTemplateBiomes()) {
            BTELog.info(LogCategory.BIOME_REGISTRY, "Processing template biome: {}", templateBiome);

            BiomeTemplate biomeTemplate = biomeTemplates.stream()
                .filter(bt -> bt.getIdentitySettings().getBiomeName().equalsIgnoreCase(templateBiome.getName()))
                .findFirst()
                .orElse(null);

            if (biomeTemplate == null) {
                BTELog.warn(LogCategory.BIOME_REGISTRY,
                    "No BiomeTemplate found for template biome: {}", templateBiome.getName());
                continue;
            }

            List<String> includeTags = new ArrayList<>();
            List<String> excludeTags = new ArrayList<>();
            List<String> includeMods = new ArrayList<>();
            List<String> excludeMods = new ArrayList<>();

            for (String tagString : templateBiome.getTags()) {
                String tag = tagString.trim().toLowerCase();

                if (tag.startsWith(Constants.MOD_BIOME_DICT_TAG_LABEL_EXCLUDE) ||
                    tag.startsWith(Constants.MC_BIOME_DICT_TAG_LABEL_EXCLUDE) ||
                    tag.startsWith(Constants.BIOME_DICT_TAG_LABEL_EXCLUDE)) {
                    String tagName = tag.replace(Constants.MOD_BIOME_DICT_TAG_LABEL_EXCLUDE, "")
                                        .replace(Constants.MC_BIOME_DICT_TAG_LABEL_EXCLUDE, "")
                                        .replace(Constants.BIOME_DICT_TAG_LABEL_EXCLUDE, "");
                    excludeTags.add(tagName);
                } else if (tag.startsWith(Constants.MOD_BIOME_CATEGORY_LABEL_EXCLUDE) ||
                           tag.startsWith(Constants.MC_BIOME_CATEGORY_LABEL_EXCLUDE) ||
                           tag.startsWith(Constants.BIOME_CATEGORY_LABEL_EXCLUDE)) {
                    String tagName = tag.replace(Constants.MOD_BIOME_CATEGORY_LABEL_EXCLUDE, "")
                                        .replace(Constants.MC_BIOME_CATEGORY_LABEL_EXCLUDE, "")
                                        .replace(Constants.BIOME_CATEGORY_LABEL_EXCLUDE, "");
                    excludeTags.add(tagName);
                } else if (tag.startsWith(Constants.MOD_LABEL_EXCLUDE)) {
                    excludeMods.add(tag.replace(Constants.MOD_LABEL_EXCLUDE, ""));
                } else if (tag.startsWith(Constants.MOD_BIOME_DICT_TAG_LABEL) ||
                           tag.startsWith(Constants.MC_BIOME_DICT_TAG_LABEL) ||
                           tag.startsWith(Constants.BIOME_DICT_TAG_LABEL)) {
                    String tagName = tag.replace(Constants.MOD_BIOME_DICT_TAG_LABEL, "")
                                        .replace(Constants.MC_BIOME_DICT_TAG_LABEL, "")
                                        .replace(Constants.BIOME_DICT_TAG_LABEL, "");
                    includeTags.add(tagName);
                } else if (tag.startsWith(Constants.MOD_BIOME_CATEGORY_LABEL) ||
                           tag.startsWith(Constants.MC_BIOME_CATEGORY_LABEL) ||
                           tag.startsWith(Constants.BIOME_CATEGORY_LABEL)) {
                    String tagName = tag.replace(Constants.MOD_BIOME_CATEGORY_LABEL, "")
                                        .replace(Constants.MC_BIOME_CATEGORY_LABEL, "")
                                        .replace(Constants.BIOME_CATEGORY_LABEL, "");
                    includeTags.add(tagName);
                } else if (tag.startsWith(Constants.MOD_LABEL)) {
                    includeMods.add(tag.replace(Constants.MOD_LABEL, ""));
                } else if (tag.contains(":")) {
                    processDirectBiomeReference(tag, presetFolderName, biomeTemplate, biomeConfigsByResourceLocation, biomeConfigsByName, biomeRegistry);
                }
            }

            if (!includeTags.isEmpty()) {
                // The order of the key set can differ at every start, and biome ids follow the order of the matches.
                List<ResourceKey<Biome>> biomeKeys = new ArrayList<>(biomeRegistry.registryKeySet());
                biomeKeys.sort(Comparator.comparing(key -> key.identifier().toString()));
                for (ResourceKey<Biome> biomeKey : biomeKeys) {
                    if (blackListedBiomes.contains(biomeKey.identifier().toString())) {
                        continue;
                    }

                    String namespace = biomeKey.identifier().getNamespace();
                    if (!includeMods.isEmpty() && !includeMods.contains(namespace)) {
                        continue;
                    }
                    if (excludeMods.contains(namespace)) {
                        continue;
                    }

                    boolean matchesAllInclude = true;
                    for (String includeTag : includeTags) {
                        if (!platformAdapter.biomeHasTag(biomeRegistry, biomeKey, includeTag)) {
                            matchesAllInclude = false;
                            break;
                        }
                    }
                    if (!matchesAllInclude) {
                        continue;
                    }

                    boolean matchesAnyExclude = false;
                    for (String excludeTag : excludeTags) {
                        if (platformAdapter.biomeHasTag(biomeRegistry, biomeKey, excludeTag)) {
                            matchesAnyExclude = true;
                            break;
                        }
                    }
                    if (matchesAnyExclude) {
                        continue;
                    }

                    Biome biome = biomeRegistry.getValue(biomeKey);
                    if (biome != null && !templateBiome.temperatureAllowed(biome.getBaseTemperature())) {
                        continue;
                    }

                    IBiomeResourceLocation location = new MCBiomeResourceLocation(
                        biomeKey.identifier().getNamespace(),
                        biomeKey.identifier().getPath(),
                        presetFolderName
                    );

                    if (!biomeConfigsByResourceLocation.containsKey(location)) {
                        biomeTemplate.setRegistryKey(location);
                        biomeConfigsByResourceLocation.put(location, biomeTemplate);
                        biomeConfigsByName.put(biomeTemplate.getIdentitySettings().getBiomeName(), biomeTemplate);

                        BTELog.info(LogCategory.BIOME_REGISTRY,
                            "Template biome {} matched: {}", templateBiome.getName(), biomeKey.identifier());
                    }
                }
            }
        }
    }

    private static void processDirectBiomeReference(
        String biomeId,
        String presetFolderName,
        BiomeSettings biomeSettings,
        Map<IBiomeResourceLocation, BiomeSettings> biomeConfigsByResourceLocation,
        Map<String, BiomeSettings> biomeConfigsByName,
        Registry<Biome> biomeRegistry
    ) {
        Identifier location = Identifier.parse(biomeId);
        ResourceKey<Biome> biomeKey = ResourceKey.create(Registries.BIOME, location);

        if (biomeRegistry.containsKey(biomeKey)) {
            IBiomeResourceLocation bteLocation = new MCBiomeResourceLocation(
                location.getNamespace(),
                location.getPath(),
                presetFolderName
            );

            if (!biomeConfigsByResourceLocation.containsKey(bteLocation)) {
                biomeSettings.setRegistryKey(bteLocation);
                biomeConfigsByResourceLocation.put(bteLocation, biomeSettings);
                biomeConfigsByName.put(biomeSettings.getIdentitySettings().getBiomeName(), biomeSettings);

                BTELog.info(LogCategory.BIOME_REGISTRY, "Direct biome reference matched: {}", biomeId);
            }
        } else {
            BTELog.warn(LogCategory.BIOME_REGISTRY, "Direct biome reference not found in registry: {}", biomeId);
        }
    }
}
