package io.github.jmcjm.bte.biome;

import io.github.jmcjm.bte.config.biome.BiomeGroupFunction;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.gen.biome.BiomeData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeGroup;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.util.*;

/** Resolves parsed configs into a {@link BiomePlan}. No Minecraft dependency, no side effects besides logging. */
public final class BiomePlanResolver {

    private BiomePlanResolver() {}

    /** {@code biomeConfigsByResourceLocation} is ordered and must already include the resolved template biomes. */
    public static BiomePlan resolve(
            DimensionPresetSettings presetConfig,
            Map<IBiomeResourceLocation, BiomeSettings> biomeConfigsByResourceLocation,
            Map<String, BiomeSettings> biomeConfigsByName
    ) {
        int currentId = 1; // 0 is reserved for ocean
        int totalSlots = biomeConfigsByResourceLocation.size();

        List<BiomePlan.BiomeEntry> biomeEntries = new ArrayList<>();
        BiomeSettings oceanBiomeConfig = null;
        int[] oceanTemperatures = new int[]{0, 0, 0, 0};
        boolean hasOceanBiome = false;

        Map<Integer, List<BiomeData>> isleBiomesAtDepth = new HashMap<>();
        Map<Integer, List<BiomeData>> borderBiomesAtDepth = new HashMap<>();
        Map<String, List<Integer>> biomeIdsByName = new HashMap<>();
        HashMap<Integer, Integer> biomeColorMap = new HashMap<>();

        String defaultOcean = presetConfig.getGenerationSettings().getDefaultOceanBiome();

        for (Map.Entry<IBiomeResourceLocation, BiomeSettings> entry : biomeConfigsByResourceLocation.entrySet()) {
            BiomeSettings biomeSettings = entry.getValue();
            String biomeName = biomeSettings.getIdentitySettings().getBiomeName();

            boolean isOceanBiome = biomeName.equals(defaultOcean);
            if (isOceanBiome) {
                oceanBiomeConfig = biomeSettings;
                hasOceanBiome = true;
            }

            int bteBiomeId = isOceanBiome ? 0 : currentId;

            // Legacy fallback: force last biome to ID 0 if no explicit ocean
            if (bteBiomeId == totalSlots && !hasOceanBiome) {
                bteBiomeId = 0;
            }

            if (bteBiomeId > totalSlots) {
                BTELog.fatal(LogCategory.CONFIGS,
                        "Fatal error: biome ID " + bteBiomeId + " exceeds total slots " + totalSlots);
                throw new RuntimeException("Biome ID overflow: " + bteBiomeId + " > " + totalSlots);
            }

            biomeSettings.setBTEBiomeId(bteBiomeId);
            biomeEntries.add(new BiomePlan.BiomeEntry(biomeSettings, bteBiomeId, isOceanBiome));

            resolveOceanTemperature(presetConfig, biomeSettings, bteBiomeId, oceanTemperatures);

            biomeIdsByName.computeIfAbsent(biomeName, k -> new ArrayList<>()).add(bteBiomeId);

            boolean isUnderground = biomeSettings.getUndergroundSettings() != null
                    && biomeSettings.getUndergroundSettings().isUndergroundBiome();
            if (!isUnderground) {
                collectIsleBorderData(biomeSettings, bteBiomeId, isleBiomesAtDepth, borderBiomesAtDepth);
            }

            biomeColorMap.put(biomeSettings.getGenerationSettings().getBiomeMapColor().getColor(), bteBiomeId);

            currentId += isOceanBiome ? 0 : 1;
        }

        Set<Integer> biomeDepths = new HashSet<>();
        Map<Integer, List<BiomeGroup>> groupDepths = new HashMap<>();
        Map<Integer, BiomeGroup> groupRegistry = processBiomeGroups(
                presetConfig, biomeConfigsByName, biomeDepths, groupDepths);

        // Must run after biomeIdsByName is complete.
        resolveAllBiomeData(isleBiomesAtDepth, biomeIdsByName);
        resolveAllBiomeData(borderBiomesAtDepth, biomeIdsByName);
        for (List<BiomeGroup> groups : groupDepths.values()) {
            for (BiomeGroup group : groups) {
                for (BiomeData biome : group.biomes) {
                    biome.init(biomeIdsByName);
                }
            }
        }

        // Bit packing validation: BiomeLayers uses GROUP_SHIFT=20, GROUP_BITS=7
        // Biome IDs must fit in 20 bits, group IDs must fit in 7 bits
        int maxBiomeId = (1 << 20) - 1;
        if (totalSlots > maxBiomeId) {
            throw new IllegalStateException(
                    "Preset has " + totalSlots + " biomes, exceeding the 20-bit maximum of " + maxBiomeId);
        }
        if (groupRegistry.size() > 127) {
            BTELog.fatal(LogCategory.CONFIGS,
                    "Preset has " + groupRegistry.size() + " biome groups, exceeding the 7-bit maximum of 127. Terrain will be corrupted.");
        }

        return new BiomePlan(
                Collections.unmodifiableList(biomeEntries),
                oceanBiomeConfig,
                oceanTemperatures,
                isleBiomesAtDepth,
                borderBiomesAtDepth,
                biomeIdsByName,
                biomeColorMap,
                groupRegistry,
                biomeDepths,
                groupDepths,
                totalSlots
        );
    }

    private static void resolveOceanTemperature(
            DimensionPresetSettings presetConfig, BiomeSettings settings, int id, int[] temps) {
        String name = settings.getIdentitySettings().getBiomeName();
        if (name.equals(presetConfig.getGenerationSettings().getDefaultWarmOceanBiome())) temps[0] = id;
        if (name.equals(presetConfig.getGenerationSettings().getDefaultLukewarmOceanBiome())) temps[1] = id;
        // Slot order matches OceanTemperatureLayer: [0]=warm, [1]=lukewarm, [2]=frozen, [3]=cold.
        if (name.equals(presetConfig.getGenerationSettings().getDefaultFrozenOceanBiome())) temps[2] = id;
        if (name.equals(presetConfig.getGenerationSettings().getDefaultColdOceanBiome())) temps[3] = id;
    }

    private static void collectIsleBorderData(
            BiomeSettings settings, int bteBiomeId,
            Map<Integer, List<BiomeData>> isleBiomesAtDepth,
            Map<Integer, List<BiomeData>> borderBiomesAtDepth) {

        if (settings.getGenerationSettings().isIsleBiome()) {
            int depth = settings.getGenerationSettings().getBiomeSizeWhenIsle();
            isleBiomesAtDepth.computeIfAbsent(depth, k -> new ArrayList<>()).add(
                    new BiomeData(
                            bteBiomeId,
                            settings.getGenerationSettings().getBiomeRarityWhenIsle(),
                            depth,
                            settings.getVisualSettings().getBiomeTemperature(),
                            settings.getGenerationSettings().getIsleInBiomes(),
                            settings.getGenerationSettings().getBorderInBiomes(),
                            settings.getGenerationSettings().getOnlyBorderNear(),
                            settings.getGenerationSettings().getNotBorderNear()
                    ));
        }

        if (settings.getGenerationSettings().isBorderBiome()) {
            int depth = settings.getGenerationSettings().getBiomeSizeWhenBorder();
            borderBiomesAtDepth.computeIfAbsent(depth, k -> new ArrayList<>()).add(
                    new BiomeData(
                            bteBiomeId,
                            settings.getGenerationSettings().getBiomeRarity(),
                            depth,
                            settings.getVisualSettings().getBiomeTemperature(),
                            settings.getGenerationSettings().getIsleInBiomes(),
                            settings.getGenerationSettings().getBorderInBiomes(),
                            settings.getGenerationSettings().getOnlyBorderNear(),
                            settings.getGenerationSettings().getNotBorderNear()
                    ));
        }
    }

    static Map<Integer, BiomeGroup> processBiomeGroups(
            DimensionPresetSettings presetConfig,
            Map<String, BiomeSettings> biomeConfigsByName,
            Set<Integer> biomeDepths,
            Map<Integer, List<BiomeGroup>> groupDepths) {

        int genDepth = presetConfig.getGenerationSettings().getGenerationDepth();
        Map<Integer, BiomeGroup> groupRegistry = new HashMap<>();

        for (BiomeGroupFunction group : presetConfig.getGenerationSettings().getBiomeGroupManager().getGroups()) {
            List<BiomeData> biomes = new ArrayList<>();
            var totalDepthRarity = new int[genDepth + 1];
            var maxRarityPerDepth = new int[genDepth + 1];
            float totalTemp = 0;

            HashMap<String, BiomeSettings> groupBiomes = new LinkedHashMap<>();
            for (String biomeGroupEntry : group.getBiomes()) {
                BiomeSettings biomeSettings = biomeConfigsByName.get(biomeGroupEntry);
                if (biomeSettings == null) {
                    BTELog.error(LogCategory.BIOME_REGISTRY,
                            "Could not find biome " + biomeGroupEntry + " in biome group " + group.getGroupId());
                    continue;
                }
                groupBiomes.put(biomeGroupEntry, biomeSettings);
            }

            for (Map.Entry<String, BiomeSettings> biome : groupBiomes.entrySet()) {
                if (biome.getValue() != null) {
                    BiomeSettings config = biome.getValue();
                    BiomeData newBiomeData = new BiomeData(
                            config.getBTEBiomeID().id(),
                            config.getGenerationSettings().getBiomeRarity(),
                            config.getGenerationSettings().getBiomeSize(),
                            config.getVisualSettings().getBiomeTemperature(),
                            config.getGenerationSettings().getIsleInBiomes(),
                            config.getGenerationSettings().getBorderInBiomes(),
                            config.getGenerationSettings().getOnlyBorderNear(),
                            config.getGenerationSettings().getNotBorderNear()
                    );
                    biomes.add(newBiomeData);
                    biomeDepths.add(config.getGenerationSettings().getBiomeSize());
                    totalTemp += config.getVisualSettings().getBiomeTemperature();
                    totalDepthRarity[config.getGenerationSettings().getBiomeSize()] += config.getGenerationSettings().getBiomeRarity();
                }
            }

            for (int depth = 0; depth < totalDepthRarity.length; depth++) {
                for (int j = depth; j < totalDepthRarity.length; j++) {
                    maxRarityPerDepth[depth] += totalDepthRarity[j];
                }
            }

            float avgTemp = group.getBiomes().isEmpty() ? 0 : totalTemp / group.getBiomes().size();
            BiomeGroup bg = new BiomeGroup(group.getGroupId(), group.getGroupRarity(), biomes, avgTemp, totalDepthRarity, maxRarityPerDepth);

            int groupSize = group.getGenerationDepth();
            groupDepths.computeIfAbsent(groupSize, k -> new ArrayList<>()).add(bg);
            groupRegistry.put(bg.id, bg);
        }

        return groupRegistry;
    }

    private static void resolveAllBiomeData(
            Map<Integer, List<BiomeData>> biomeDataByDepth,
            Map<String, List<Integer>> biomeIdsByName) {
        for (List<BiomeData> biomes : biomeDataByDepth.values()) {
            for (BiomeData biome : biomes) {
                biome.init(biomeIdsByName);
            }
        }
    }
}
