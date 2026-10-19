package com.pg85.otg.shared.registry;

import com.pg85.otg.config.dimensions.WorldPresetConfig;

import java.util.Locale;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.util.DimensionNameUtils;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.minecraft.OTGDimensionType;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import com.pg85.otg.shared.i18n.OTGTranslations;

import java.util.*;

/**
 * Registers WorldPreset YAML configs as MC WorldPresets in the registry.
 * Called from OTGRegistryHelper.loadOTGPresets() after individual DimensionPresets
 * are registered.
 */
public class WorldPresetRegistrar {

    /**
     * Registers WorldPreset YAML configs as MC WorldPresets.
     *
     * @param configs        loaded WorldPresetConfig objects from YAML files
     * @param loadedPresets  map of presetFolderName → DimensionPreset (already loaded)
     * @param context        registries of the world-registry load (dimension types, noise, biomes, etc.)
     * @param factory        platform-specific chunk generator factory
     */
    public static void register(
            List<WorldPresetConfig> configs,
            Map<String, DimensionPreset> loadedPresets,
            OTGRegistryHelper.LoadContext context,
            OTGRegistryHelper.ChunkGeneratorFactory factory
    ) {
        WritableRegistry<WorldPreset> worldPresets = OTGRegistryHelper.getRegistry(context, Registries.WORLD_PRESET);
        if (worldPresets == null) {
            OTGLog.error("Could not find world preset registry for WorldPreset YAML registration");
            return;
        }

        HolderGetter<DimensionType> dimensionTypes = OTGRegistryHelper.registeredLookup(OTGRegistryHelper.getRegistryOrThrow(context, Registries.DIMENSION_TYPE));
        HolderGetter<NoiseGeneratorSettings> noiseSettings = OTGRegistryHelper.registeredLookup(OTGRegistryHelper.getRegistryOrThrow(context, Registries.NOISE_SETTINGS));
        Registry<Biome> biomeRegistry = OTGRegistryHelper.getRegistryOrThrow(context, Registries.BIOME);

        Set<String> registeredNames = new HashSet<>();

        for (WorldPresetConfig config : configs) {
            if (config.DisplayName == null || config.DisplayName.isBlank()) {
                OTGLog.warn("WorldPreset YAML has no DisplayName, skipping registration");
                continue;
            }

            String normalizedId = normalizeId(config.DisplayName);
            if (registeredNames.contains(normalizedId)) {
                OTGLog.warn("Duplicate WorldPreset DisplayName '{}', skipping", config.DisplayName);
                continue;
            }

            Map<ResourceKey<LevelStem>, LevelStem> levelStems = buildLevelStems(
                config, loadedPresets, context, factory, dimensionTypes, noiseSettings, biomeRegistry);

            if (levelStems.isEmpty()) {
                OTGLog.error("WorldPreset '{}' produced no valid dimensions, skipping", config.DisplayName);
                continue;
            }

            WorldPreset preset = new WorldPreset(levelStems);
            ResourceKey<WorldPreset> key = ResourceKey.create(
                Registries.WORLD_PRESET,
                Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, normalizedId));

            if (worldPresets.containsKey(key)) {
                OTGLog.warn("WorldPreset '{}' (otg:{}) collides with an already-registered world preset; skipping", config.DisplayName, normalizedId);
                registeredNames.add(normalizedId);
                continue;
            }

            worldPresets.register(key, preset, RegistrationInfo.BUILT_IN);
            OTGTranslations.put(
                "generator." + Constants.MOD_ID_SHORT + "." + normalizedId,
                config.DisplayName);

            registeredNames.add(normalizedId);
            OTGLog.info("Registered WorldPreset '{}' as otg:{}", config.DisplayName, normalizedId);
        }
    }

    private static Map<ResourceKey<LevelStem>, LevelStem> buildLevelStems(
            WorldPresetConfig config,
            Map<String, DimensionPreset> loadedPresets,
            OTGRegistryHelper.LoadContext context,
            OTGRegistryHelper.ChunkGeneratorFactory factory,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        Map<ResourceKey<LevelStem>, LevelStem> stems = new LinkedHashMap<>();

        // Overworld
        if (config.Overworld != null) {
            if (config.Overworld.NonOTGWorldType != null && !config.Overworld.NonOTGWorldType.isBlank()) {
                LevelStem vanillaOverworld = createVanillaLevelStem(
                    LevelStem.OVERWORLD, config.Overworld.NonOTGWorldType,
                    context, dimensionTypes, noiseSettings, biomeRegistry);
                if (vanillaOverworld != null) {
                    stems.put(LevelStem.OVERWORLD, vanillaOverworld);
                }
            } else if (config.Overworld.PresetFolderName != null) {
                LevelStem stem = createOTGLevelStem(
                    config.Overworld.PresetFolderName, LevelStem.OVERWORLD,
                    loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
                if (stem != null) {
                    stems.put(LevelStem.OVERWORLD, stem);
                }
            }
        }

        // Nether
        if (config.Nether != null && config.Nether.isNonOTG()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.NETHER, config.Nether.NonOTGWorldType, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.NETHER, stem);
            }
        } else if (config.Nether != null && config.Nether.hasPreset()) {
            LevelStem stem = createOTGLevelStem(
                config.Nether.PresetFolderName, LevelStem.NETHER,
                loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.NETHER, stem);
            }
        } else {
            LevelStem vanillaNether = createVanillaLevelStem(
                LevelStem.NETHER, null, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (vanillaNether != null) {
                stems.put(LevelStem.NETHER, vanillaNether);
            }
        }

        // End
        if (config.End != null && config.End.isNonOTG()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.END, config.End.NonOTGWorldType, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.END, stem);
            }
        } else if (config.End != null && config.End.hasPreset()) {
            LevelStem stem = createOTGLevelStem(
                config.End.PresetFolderName, LevelStem.END,
                loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.END, stem);
            }
        } else {
            LevelStem vanillaEnd = createVanillaLevelStem(
                LevelStem.END, null, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (vanillaEnd != null) {
                stems.put(LevelStem.END, vanillaEnd);
            }
        }

        // Custom dimensions
        if (config.Dimensions != null) {
            Set<String> seenDimKeys = new HashSet<>();
            for (WorldPresetConfig.OTGDimension dim : config.Dimensions) {
                String rawName = dim.hasPreset() ? dim.PresetFolderName : dim.DimensionName;
                if (rawName == null || rawName.isBlank()) continue;
                String normalizedName = DimensionNameUtils.normalizeName(rawName);
                if (!seenDimKeys.add(normalizedName)) {
                    OTGLog.warn("WorldPreset has duplicate custom dimension '{}', skipping duplicate", normalizedName);
                    continue;
                }
                ResourceKey<LevelStem> key = ResourceKey.create(
                    Registries.LEVEL_STEM,
                    Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, normalizedName));

                LevelStem stem;
                if (dim.isNonOTG()) {
                    // Non-OTG generator mounted as a custom dimension: use the referenced
                    // WorldPreset's overworld stem (that's the "main" generator of any preset).
                    stem = lookupWorldPresetStem(dim.NonOTGWorldType, context);
                    if (stem == null) {
                        OTGLog.warn("Non-OTG dimension '{}': WorldPreset '{}' not found, skipping dimension",
                            dim.DimensionName, dim.NonOTGWorldType);
                        continue;
                    }
                } else {
                    stem = createOTGLevelStem(
                        dim.PresetFolderName, key,
                        loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
                    if (stem == null) continue;
                }
                stems.put(key, stem);
            }
        }

        return stems;
    }

    private static LevelStem createOTGLevelStem(
            String presetFolderName,
            ResourceKey<LevelStem> stemKey,
            Map<String, DimensionPreset> loadedPresets,
            OTGRegistryHelper.ChunkGeneratorFactory factory,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        DimensionPreset preset = loadedPresets.get(presetFolderName);
        if (preset == null) {
            OTGLog.error("WorldPreset references unknown DimensionPreset '{}', skipping dimension", presetFolderName);
            return null;
        }

        // Dimension type: always respect the preset's own config, regardless of which slot it's in
        ResourceKey<DimensionType> dimTypeKey = switch (preset.getConfig().getDimensionSettings().getDimensionType()) {
            case OTG -> ResourceKey.create(Registries.DIMENSION_TYPE,
                Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, preset.getRegistryName()));
            case OVERWORLD -> BuiltinDimensionTypes.OVERWORLD;
            case NETHER -> BuiltinDimensionTypes.NETHER;
            case END -> BuiltinDimensionTypes.END;
        };

        Optional<Holder.Reference<DimensionType>> dimType = dimensionTypes.get(dimTypeKey);
        if (dimType.isEmpty()) {
            OTGLog.error("DimensionType {} not found for preset {}", dimTypeKey.identifier(), presetFolderName);
            return null;
        }

        // Noise key: always use otg:<name> — registerNoiseGenSettings() registers ALL OTG presets there
        ResourceKey<NoiseGeneratorSettings> noiseKey = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, preset.getRegistryName()));

        Optional<Holder.Reference<NoiseGeneratorSettings>> noiseRef = noiseSettings.get(noiseKey);
        if (noiseRef.isEmpty()) {
            OTGLog.error("NoiseGeneratorSettings {} not found for preset {}", noiseKey.identifier(), presetFolderName);
            return null;
        }

        ChunkGenerator generator = factory.create(presetFolderName, noiseRef.get(), biomeRegistry);
        return new LevelStem(dimType.get(), generator);
    }

    /**
     * Creates a vanilla LevelStem for overworld/nether/end.
     *
     * With a worldType set: looks up the WorldPreset by name in MC's registry
     * (supports "flat", "amplified", "large_biomes", modded types like
     * "biomesoplenty:biomesoplenty", etc.) and extracts the matching LevelStem
     * (overworld/nether/end) from it.
     *
     * Without a worldType (or on lookup miss): creates standard vanilla generation.
     */
    private static LevelStem createVanillaLevelStem(
            ResourceKey<LevelStem> stemKey,
            String worldType,
            OTGRegistryHelper.LoadContext context,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        // For a slot with a specific world type: look up the MC WorldPreset by name and
        // mount its MAIN (overworld) generator in this slot — "flat" as the nether means
        // a flat nether, same semantics as an OTG preset in the slot. Delegates 100% to
        // vanilla/mods.
        if (worldType != null && !worldType.isBlank()) {
            LevelStem fromPreset = lookupWorldPresetStem(worldType, context);
            if (fromPreset != null) {
                return fromPreset;
            }
            OTGLog.warn("WorldPreset '{}' not found in registry, falling back to vanilla", worldType);
        }

        // Standard vanilla fallback (normal overworld, nether, end)
        return createStandardVanillaLevelStem(stemKey, context, dimensionTypes, noiseSettings, biomeRegistry);
    }

    /**
     * Looks up a WorldPreset by name in MC's registry and extracts its main (overworld)
     * LevelStem. Supports vanilla types ("flat", "amplified", "large_biomes") and modded
     * types (any mod that registers a WorldPreset). The overworld stem is what the
     * preset IS — mounting it in a Nether/End slot or as a custom dimension gives that
     * generation there, consistent with how OTG presets behave in any slot.
     */
    private static LevelStem lookupWorldPresetStem(
            String worldType,
            OTGRegistryHelper.LoadContext context
    ) {
        String type = worldType.trim().toLowerCase(Locale.ROOT);
        Identifier loc = type.contains(":") ? Identifier.tryParse(type) : Identifier.withDefaultNamespace(type);
        if (loc == null) {
            OTGLog.warn("Invalid NonOTGWorldType: '{}'", worldType);
            return null;
        }

        ResourceKey<WorldPreset> presetKey = ResourceKey.create(Registries.WORLD_PRESET, loc);

        WritableRegistry<WorldPreset> presetRegistry = OTGRegistryHelper.getRegistry(context, Registries.WORLD_PRESET);
        if (presetRegistry == null) {
            OTGLog.error("WorldPreset registry not available");
            return null;
        }

        WorldPreset worldPreset = OTGRegistryHelper.valueOf(presetRegistry, presetKey);
        if (worldPreset == null) {
            return null;
        }

        Optional<LevelStem> stem = worldPreset.overworld();
        if (stem.isEmpty()) {
            OTGLog.warn("WorldPreset '{}' has no overworld dimension", loc);
            return null;
        }

        OTGLog.info("Using overworld generator from WorldPreset '{}' for NonOTGWorldType", loc);
        return stem.get();
    }

    /**
     * Creates a standard vanilla LevelStem (normal overworld, nether, or end).
     */
    private static LevelStem createStandardVanillaLevelStem(
            ResourceKey<LevelStem> stemKey,
            OTGRegistryHelper.LoadContext context,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        ResourceKey<DimensionType> dimTypeKey;
        ChunkGenerator chunkGenerator;

        if (stemKey.equals(LevelStem.OVERWORLD)) {
            dimTypeKey = BuiltinDimensionTypes.OVERWORLD;
            Holder<MultiNoiseBiomeSourceParameterList> biomeSource =
                OTGRegistryHelper.getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.OVERWORLD);
            chunkGenerator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(biomeSource), noise);
        } else if (stemKey.equals(LevelStem.NETHER)) {
            dimTypeKey = BuiltinDimensionTypes.NETHER;
            Holder<MultiNoiseBiomeSourceParameterList> biomeSource =
                OTGRegistryHelper.getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER);
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.NETHER);
            chunkGenerator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(biomeSource), noise);
        } else if (stemKey.equals(LevelStem.END)) {
            dimTypeKey = BuiltinDimensionTypes.END;
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.END);
            chunkGenerator = new NoiseBasedChunkGenerator(
                TheEndBiomeSource.create(OTGRegistryHelper.getRegistryOrThrow(context, Registries.BIOME).createRegistrationLookup()), noise);
        } else {
            OTGLog.error("Cannot create vanilla LevelStem for unknown dimension {}", stemKey.identifier());
            return null;
        }

        Optional<Holder.Reference<DimensionType>> dimType = dimensionTypes.get(dimTypeKey);
        if (dimType.isEmpty()) {
            OTGLog.error("DimensionType {} not found", dimTypeKey.identifier());
            return null;
        }

        return new LevelStem(dimType.get(), chunkGenerator);
    }

    public static String normalizeId(String displayName) {
        return displayName.toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9_.-]", "_")
            .replaceAll("_+", "_")
            .replaceAll("^_|_$", "");
    }
}
