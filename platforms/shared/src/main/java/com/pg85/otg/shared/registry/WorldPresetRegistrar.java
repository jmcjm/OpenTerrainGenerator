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

/** Registers WorldPreset YAML configs as MC WorldPresets, after the individual DimensionPresets are registered. */
public class WorldPresetRegistrar {

    /**
     * False, with a log line, when the DimensionPreset of the overworld is not installed: Minecraft stops when a world
     * without an overworld is created.
     */
    public static boolean isAvailable(WorldPresetConfig config, Map<String, DimensionPreset> loadedPresets) {
        if (config.Overworld == null || !config.Overworld.hasPreset() || config.Overworld.isNonOTG()
                || loadedPresets.containsKey(config.Overworld.PresetFolderName)) {
            return true;
        }
        OTGLog.error("WorldPreset '{}' is not available: its overworld needs the DimensionPreset '{}', which is not installed",
            config.DisplayName, config.Overworld.PresetFolderName);
        return false;
    }

    /** @param loadedPresets presetFolderName → DimensionPreset */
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
                    config.Overworld.PresetFolderName, Optional.empty(), LevelStem.OVERWORLD,
                    loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
                if (stem != null) {
                    stems.put(LevelStem.OVERWORLD, stem);
                }
            }
        }

        if (config.Nether != null && config.Nether.isNonOTG()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.NETHER, config.Nether.NonOTGWorldType, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.NETHER, stem);
            }
        } else if (config.Nether != null && config.Nether.hasPreset()) {
            LevelStem stem = createOTGLevelStem(
                config.Nether.PresetFolderName, config.Nether.ownSeed(), LevelStem.NETHER,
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

        if (config.End != null && config.End.isNonOTG()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.END, config.End.NonOTGWorldType, context, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.END, stem);
            }
        } else if (config.End != null && config.End.hasPreset()) {
            LevelStem stem = createOTGLevelStem(
                config.End.PresetFolderName, config.End.ownSeed(), LevelStem.END,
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
                        dim.PresetFolderName, dim.ownSeed(), key,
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
            Optional<Long> dimensionSeed,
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
        ResourceKey<DimensionType> dimTypeKey = OTGRegistryHelper.dimensionTypeKey(preset);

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

        ChunkGenerator generator = factory.create(presetFolderName, noiseRef.get(), biomeRegistry, dimensionSeed);
        return new LevelStem(dimType.get(), generator);
    }

    /** Without a worldType, or when it is not found, creates standard vanilla generation. */
    private static LevelStem createVanillaLevelStem(
            ResourceKey<LevelStem> stemKey,
            String worldType,
            OTGRegistryHelper.LoadContext context,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        // A world type mounts the MAIN (overworld) generator of that MC WorldPreset in this
        // slot: "flat" as the nether means a flat nether, like an OTG preset in the slot.
        if (worldType != null && !worldType.isBlank()) {
            LevelStem fromPreset = lookupWorldPresetStem(worldType, context);
            if (fromPreset != null) {
                return fromPreset;
            }
            OTGLog.warn("WorldPreset '{}' not found in registry, falling back to vanilla", worldType);
        }

        return createStandardVanillaLevelStem(stemKey, context, dimensionTypes, noiseSettings, biomeRegistry);
    }

    /**
     * The main (overworld) LevelStem of a vanilla or modded WorldPreset; the overworld stem is
     * what the preset is, whichever slot or custom dimension it is mounted in.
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
