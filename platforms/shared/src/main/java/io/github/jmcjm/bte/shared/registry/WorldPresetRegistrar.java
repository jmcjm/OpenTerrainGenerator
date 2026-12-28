package io.github.jmcjm.bte.shared.registry;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;

import java.util.Locale;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.minecraft.BTEDimensionType;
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

import io.github.jmcjm.bte.shared.i18n.BTETranslations;

import org.jspecify.annotations.Nullable;

import java.util.*;

/** Registers WorldPreset YAML configs as MC WorldPresets, after the individual DimensionPresets are registered. */
public class WorldPresetRegistrar {

    /**
     * False, with a log line, when the DimensionPreset of the overworld is not installed: Minecraft stops when a world
     * without an overworld is created.
     */
    public static boolean isAvailable(WorldPresetConfig config, Map<String, DimensionPreset> loadedPresets) {
        if (config.Overworld == null || !config.Overworld.hasPreset() || config.Overworld.isNonBTE()
                || loadedPresets.containsKey(config.Overworld.PresetFolderName)) {
            return true;
        }
        BTELog.error("WorldPreset '{}' is not available: its overworld needs the DimensionPreset '{}', which is not installed",
            config.DisplayName, config.Overworld.PresetFolderName);
        return false;
    }

    /** @param loadedPresets presetFolderName → DimensionPreset */
    public static void register(
            List<WorldPresetConfig> configs,
            Map<String, DimensionPreset> loadedPresets,
            BTERegistryHelper.LoadContext context,
            BTERegistryHelper.ChunkGeneratorFactory factory
    ) {
        WritableRegistry<WorldPreset> worldPresets = BTERegistryHelper.getRegistry(context, Registries.WORLD_PRESET);
        if (worldPresets == null) {
            BTELog.error("Could not find world preset registry for WorldPreset YAML registration");
            return;
        }

        HolderGetter<DimensionType> dimensionTypes = BTERegistryHelper.registeredLookup(BTERegistryHelper.getRegistryOrThrow(context, Registries.DIMENSION_TYPE));
        HolderGetter<NoiseGeneratorSettings> noiseSettings = BTERegistryHelper.registeredLookup(BTERegistryHelper.getRegistryOrThrow(context, Registries.NOISE_SETTINGS));
        Registry<Biome> biomeRegistry = BTERegistryHelper.getRegistryOrThrow(context, Registries.BIOME);

        Set<String> registeredNames = new HashSet<>();

        for (WorldPresetConfig config : configs) {
            if (config.DisplayName == null || config.DisplayName.isBlank()) {
                BTELog.warn("WorldPreset YAML has no DisplayName, skipping registration");
                continue;
            }

            String normalizedId = normalizeId(config.DisplayName);
            if (registeredNames.contains(normalizedId)) {
                BTELog.warn("Duplicate WorldPreset DisplayName '{}', skipping", config.DisplayName);
                continue;
            }

            Map<ResourceKey<LevelStem>, LevelStem> levelStems = buildLevelStems(
                config, loadedPresets, context, factory, dimensionTypes, noiseSettings, biomeRegistry);

            if (levelStems.isEmpty()) {
                BTELog.error("WorldPreset '{}' produced no valid dimensions, skipping", config.DisplayName);
                continue;
            }

            WorldPreset preset = new WorldPreset(levelStems);
            ResourceKey<WorldPreset> key = ResourceKey.create(
                Registries.WORLD_PRESET,
                Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, normalizedId));

            if (worldPresets.containsKey(key)) {
                BTELog.warn("WorldPreset '{}' (bte:{}) collides with an already-registered world preset; skipping", config.DisplayName, normalizedId);
                registeredNames.add(normalizedId);
                continue;
            }

            worldPresets.register(key, preset, RegistrationInfo.BUILT_IN);
            BTETranslations.put(
                "generator." + Constants.MOD_ID_SHORT + "." + normalizedId,
                config.DisplayName);

            registeredNames.add(normalizedId);
            BTELog.info("Registered WorldPreset '{}' as bte:{}", config.DisplayName, normalizedId);
        }
    }

    private static Map<ResourceKey<LevelStem>, LevelStem> buildLevelStems(
            WorldPresetConfig config,
            Map<String, DimensionPreset> loadedPresets,
            BTERegistryHelper.LoadContext context,
            BTERegistryHelper.ChunkGeneratorFactory factory,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        Map<ResourceKey<LevelStem>, LevelStem> stems = new LinkedHashMap<>();

        if (config.Overworld != null) {
            if (config.Overworld.NonOTGWorldType != null && !config.Overworld.NonOTGWorldType.isBlank()) {
                LevelStem vanillaOverworld = createVanillaLevelStem(
                    LevelStem.OVERWORLD, config.Overworld.NonOTGWorldType,
                    context, factory, dimensionTypes, noiseSettings, biomeRegistry);
                if (vanillaOverworld != null) {
                    stems.put(LevelStem.OVERWORLD, vanillaOverworld);
                }
            } else if (config.Overworld.PresetFolderName != null) {
                LevelStem stem = createBTELevelStem(
                    config.Overworld.PresetFolderName, Optional.empty(), LevelStem.OVERWORLD,
                    loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
                if (stem != null) {
                    stems.put(LevelStem.OVERWORLD, stem);
                }
            }
        }

        if (config.Nether != null && config.Nether.isNonBTE()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.NETHER, config.Nether.NonOTGWorldType, context, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.NETHER, stem);
            }
        } else if (config.Nether != null && config.Nether.hasPreset()) {
            LevelStem stem = createBTELevelStem(
                config.Nether.PresetFolderName, config.Nether.ownSeed(), LevelStem.NETHER,
                loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.NETHER, stem);
            }
        } else {
            LevelStem vanillaNether = createVanillaLevelStem(
                LevelStem.NETHER, null, context, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (vanillaNether != null) {
                stems.put(LevelStem.NETHER, vanillaNether);
            }
        }

        if (config.End != null && config.End.isNonBTE()) {
            LevelStem stem = createVanillaLevelStem(
                LevelStem.END, config.End.NonOTGWorldType, context, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.END, stem);
            }
        } else if (config.End != null && config.End.hasPreset()) {
            LevelStem stem = createBTELevelStem(
                config.End.PresetFolderName, config.End.ownSeed(), LevelStem.END,
                loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (stem != null) {
                stems.put(LevelStem.END, stem);
            }
        } else {
            LevelStem vanillaEnd = createVanillaLevelStem(
                LevelStem.END, null, context, factory, dimensionTypes, noiseSettings, biomeRegistry);
            if (vanillaEnd != null) {
                stems.put(LevelStem.END, vanillaEnd);
            }
        }

        if (config.Dimensions != null) {
            Set<String> seenDimKeys = new HashSet<>();
            for (WorldPresetConfig.BTEDimension dim : config.Dimensions) {
                String rawName = dim.hasPreset() ? dim.PresetFolderName : dim.DimensionName;
                if (rawName == null || rawName.isBlank()) continue;
                String normalizedName = DimensionNameUtils.normalizeName(rawName);
                if (!seenDimKeys.add(normalizedName)) {
                    BTELog.warn("WorldPreset has duplicate custom dimension '{}', skipping duplicate", normalizedName);
                    continue;
                }
                ResourceKey<LevelStem> key = ResourceKey.create(
                    Registries.LEVEL_STEM,
                    Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, normalizedName));

                LevelStem stem;
                if (dim.isNonBTE()) {
                    // Non-BTE generator mounted as a custom dimension: use the referenced
                    // WorldPreset's overworld stem (that's the "main" generator of any preset).
                    stem = lookupWorldPresetStem(dim.NonOTGWorldType, context, factory, biomeRegistry);
                    if (stem == null) {
                        BTELog.warn("Non-BTE dimension '{}': WorldPreset '{}' not found, skipping dimension",
                            dim.DimensionName, dim.NonOTGWorldType);
                        continue;
                    }
                } else {
                    stem = createBTELevelStem(
                        dim.PresetFolderName, dim.ownSeed(), key,
                        loadedPresets, factory, dimensionTypes, noiseSettings, biomeRegistry);
                    if (stem == null) continue;
                }
                stems.put(key, stem);
            }
        }

        return stems;
    }

    private static LevelStem createBTELevelStem(
            String presetFolderName,
            Optional<Long> dimensionSeed,
            ResourceKey<LevelStem> stemKey,
            Map<String, DimensionPreset> loadedPresets,
            BTERegistryHelper.ChunkGeneratorFactory factory,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        DimensionPreset preset = loadedPresets.get(presetFolderName);
        if (preset == null) {
            BTELog.error("WorldPreset references unknown DimensionPreset '{}', skipping dimension", presetFolderName);
            return null;
        }

        // Dimension type: always respect the preset's own config, regardless of which slot it's in
        ResourceKey<DimensionType> dimTypeKey = BTERegistryHelper.dimensionTypeKey(preset);

        Optional<Holder.Reference<DimensionType>> dimType = dimensionTypes.get(dimTypeKey);
        if (dimType.isEmpty()) {
            BTELog.error("DimensionType {} not found for preset {}", dimTypeKey.identifier(), presetFolderName);
            return null;
        }

        // Noise key: always use bte:<name> — registerNoiseGenSettings() registers ALL BTE presets there
        ResourceKey<NoiseGeneratorSettings> noiseKey = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, preset.getRegistryName()));

        Optional<Holder.Reference<NoiseGeneratorSettings>> noiseRef = noiseSettings.get(noiseKey);
        if (noiseRef.isEmpty()) {
            BTELog.error("NoiseGeneratorSettings {} not found for preset {}", noiseKey.identifier(), presetFolderName);
            return null;
        }

        ChunkGenerator generator = factory.create(presetFolderName, noiseRef.get(), biomeRegistry, dimensionSeed);
        return new LevelStem(dimType.get(), generator);
    }

    /** Without a worldType, or when it is not found, creates standard vanilla generation. */
    private static LevelStem createVanillaLevelStem(
            ResourceKey<LevelStem> stemKey,
            String worldType,
            BTERegistryHelper.LoadContext context,
            BTERegistryHelper.ChunkGeneratorFactory factory,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        // A world type mounts the MAIN (overworld) generator of that MC WorldPreset in this
        // slot: "flat" as the nether means a flat nether, like a BTE preset in the slot.
        if (worldType != null && !worldType.isBlank()) {
            LevelStem fromPreset = lookupWorldPresetStem(worldType, context, factory, biomeRegistry);
            if (fromPreset != null) {
                return fromPreset;
            }
            BTELog.warn("WorldPreset '{}' not found in registry, falling back to vanilla", worldType);
        }

        return createStandardVanillaLevelStem(stemKey, context, dimensionTypes, noiseSettings, biomeRegistry);
    }

    /**
     * The main (overworld) LevelStem of a vanilla or modded WorldPreset; the overworld stem is
     * what the preset is, whichever slot or custom dimension it is mounted in. Every call returns a new stem,
     * because Minecraft refuses to register the same one for two dimensions.
     */
    private static LevelStem lookupWorldPresetStem(
            String worldType,
            BTERegistryHelper.LoadContext context,
            BTERegistryHelper.ChunkGeneratorFactory factory,
            Registry<Biome> biomeRegistry
    ) {
        Identifier loc = worldTypeId(worldType);
        if (loc == null) {
            BTELog.warn("Invalid NonOTGWorldType: '{}'", worldType);
            return null;
        }

        ResourceKey<WorldPreset> presetKey = ResourceKey.create(Registries.WORLD_PRESET, loc);

        WritableRegistry<WorldPreset> presetRegistry = BTERegistryHelper.getRegistry(context, Registries.WORLD_PRESET);
        if (presetRegistry == null) {
            BTELog.error("WorldPreset registry not available");
            return null;
        }

        WorldPreset worldPreset = BTERegistryHelper.valueOf(presetRegistry, presetKey);
        if (worldPreset == null) {
            return null;
        }

        Optional<LevelStem> stem = worldPreset.overworld();
        if (stem.isEmpty()) {
            BTELog.warn("WorldPreset '{}' has no overworld dimension", loc);
            return null;
        }

        BTELog.info("Using overworld generator from WorldPreset '{}' for NonOTGWorldType", loc);
        ChunkGenerator generator = stem.get().generator();
        if (generator instanceof SharedBTEChunkGenerator bte) {
            // BTE's generator holds the seed and the structures of one dimension.
            generator = factory.create(bte.getPreset().getFolderName(), bte.getSettings(), biomeRegistry, bte.getDimensionSeed());
        }
        return new LevelStem(stem.get().type(), generator);
    }

    private static LevelStem createStandardVanillaLevelStem(
            ResourceKey<LevelStem> stemKey,
            BTERegistryHelper.LoadContext context,
            HolderGetter<DimensionType> dimensionTypes,
            HolderGetter<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        ResourceKey<DimensionType> dimTypeKey;
        ChunkGenerator chunkGenerator;

        if (stemKey.equals(LevelStem.OVERWORLD)) {
            dimTypeKey = BuiltinDimensionTypes.OVERWORLD;
            Holder<MultiNoiseBiomeSourceParameterList> biomeSource =
                BTERegistryHelper.getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.OVERWORLD);
            chunkGenerator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(biomeSource), noise);
        } else if (stemKey.equals(LevelStem.NETHER)) {
            dimTypeKey = BuiltinDimensionTypes.NETHER;
            Holder<MultiNoiseBiomeSourceParameterList> biomeSource =
                BTERegistryHelper.getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                    .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER);
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.NETHER);
            chunkGenerator = new NoiseBasedChunkGenerator(
                MultiNoiseBiomeSource.createFromPreset(biomeSource), noise);
        } else if (stemKey.equals(LevelStem.END)) {
            dimTypeKey = BuiltinDimensionTypes.END;
            Holder<NoiseGeneratorSettings> noise = noiseSettings.getOrThrow(NoiseGeneratorSettings.END);
            chunkGenerator = new NoiseBasedChunkGenerator(
                TheEndBiomeSource.create(BTERegistryHelper.getRegistryOrThrow(context, Registries.BIOME).createRegistrationLookup()), noise);
        } else {
            BTELog.error("Cannot create vanilla LevelStem for unknown dimension {}", stemKey.identifier());
            return null;
        }

        Optional<Holder.Reference<DimensionType>> dimType = dimensionTypes.get(dimTypeKey);
        if (dimType.isEmpty()) {
            BTELog.error("DimensionType {} not found", dimTypeKey.identifier());
            return null;
        }

        return new LevelStem(dimType.get(), chunkGenerator);
    }

    private static @Nullable Identifier worldTypeId(String worldType) {
        String type = worldType.trim().toLowerCase(Locale.ROOT);
        return Identifier.tryParse(type);
    }

    /** Whether {@code NonOTGWorldType} names a world type that exists. */
    public static boolean isWorldType(String worldType, RegistryAccess registries) {
        Identifier id = worldTypeId(worldType);
        return id != null && registries.lookupOrThrow(Registries.WORLD_PRESET).containsKey(id);
    }

    public static String normalizeId(String displayName) {
        return DimensionNameUtils.worldTypeId(displayName);
    }
}
