package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.biome.BiomePlan;
import io.github.jmcjm.bte.biome.BiomePlanResolver;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeResolver;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayers;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Every biome of the game's own overworld biome source has a DefaultPreset biome (by {@code VanillaBiome}) that the
 * world can actually generate: surface biomes through the preset's real biome layers, cave biomes through the
 * underground resolver. The list comes from the game version on the classpath, so a Minecraft update that adds a
 * biome fails here until the preset places it.
 */
class DefaultPresetVanillaBiomesTest {

    // World seeds as typed in the game, sampled in order until every biome is found. A single seed is not enough:
    // BTE's ocean temperature regions and rare isles are large, so one 16 km window often misses a key.
    private static final long[] WORLD_SEEDS = {2L, 5L, 6L, 7L, 11L, 23L};
    private static final int QUARTS = 4096;
    private static final int SURFACE_STRIDE_QUARTS = 2;
    private static final int UNDERGROUND_STRIDE_QUARTS = 8;
    // Above the cave biomes: Lush, Dripstone and Ice Caves lie up to 115 blocks below it, Deep Dark follows vanilla's depth.
    private static final int SOLID_SURFACE_Y = 100;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyVanillaOverworldBiomeIsReachable() {
        Set<String> missingSurface = new TreeSet<>();
        Set<String> missingCaves = new TreeSet<>();
        Climate.ParameterList<ResourceKey<Biome>> overworld = MultiNoiseBiomeSourceParameterList.knownPresets()
                .get(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD);
        Map<String, Boolean> reachesDepthZero = new HashMap<>();
        for (var entry : overworld.values()) {
            String key = entry.getSecond().identifier().toString();
            boolean surface = entry.getFirst().depth().min() <= 0L && entry.getFirst().depth().max() >= 0L;
            reachesDepthZero.merge(key, surface, Boolean::logicalOr);
        }
        reachesDepthZero.forEach((key, surface) -> (surface ? missingSurface : missingCaves).add(key));

        String resourcesDir = System.getProperty("bte.resourcesDir");
        DimensionPreset preset = TestDimensionPresetLoader.loadPreset(Path.of(resourcesDir), "DefaultPreset");
        assertNotNull(preset, "DefaultPreset not found under " + resourcesDir);
        Map<IBiomeResourceLocation, BiomeSettings> byLocation = new LinkedHashMap<>();
        Map<String, BiomeSettings> byName = new HashMap<>();
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            if (config.getIdentitySettings().isTemplateForBiome()) continue;
            IBiomeResourceLocation location = new BTEBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(),
                    config.getIdentitySettings().getBiomeName());
            config.setRegistryKey(location);
            byLocation.put(location, config);
            byName.put(config.getIdentitySettings().getBiomeName(), config);
        }
        BiomePlan plan = BiomePlanResolver.resolve(preset.getConfig(), byLocation, byName);
        IBiome[] biomes = new IBiome[plan.totalBiomeSlots()];
        for (BiomePlan.BiomeEntry entry : plan.biomeEntries()) {
            biomes[entry.bteBiomeId()] = new TestBiome(entry.settings(), entry.settings().getVisualSettings().getBiomeTemperature());
        }
        BiomeLayerData data = new BiomeLayerData(preset.getFolder(), preset.getConfig(), plan.oceanBiomeConfig(), plan.oceanTemperatures(),
                plan.groupRegistry(), plan.biomeDepths(), plan.groupDepths(), plan.isleBiomesAtDepth(), plan.borderBiomesAtDepth(),
                plan.biomeIdsByName(), plan.biomeColorMap(), biomes);

        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        HolderGetter<NormalNoise> noises = registries.lookupOrThrow(Registries.NOISE);
        NoiseGeneratorSettings overworldNoise = registries.lookupOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();

        List<Long> sampled = new ArrayList<>();
        for (long worldSeed : WORLD_SEEDS) {
            sampled.add(worldSeed);
            // The seed SharedBTEChunkGenerator hands to the biome layers and the climate sampler.
            long seed = BiomeManager.obfuscateSeed(worldSeed);
            ILayerSampler layers = BiomeLayers.create(seed, data, BTE.getEngine().getLogger());
            VanillaClimateSampler climate = VanillaClimateSampler.create(noises, seed, overworldNoise.useLegacyRandomSource(),
                    RandomState.createForTesting(noises, worldSeed, overworldNoise).verticalAnchors());
            UndergroundBiomeResolver underground = new UndergroundBiomeResolver(biomes, seed, climate,
                    preset.getConfig().getGenerationSettings().getUndergroundBiomePlacement());

            int origin = -QUARTS / 2;
            for (int qx = 0; qx < QUARTS; qx += SURFACE_STRIDE_QUARTS) {
                for (int qz = 0; qz < QUARTS; qz += SURFACE_STRIDE_QUARTS) {
                    int surfaceId = layers.sample(origin + qx, origin + qz);
                    missingSurface.remove(vanillaKey(biomes, surfaceId));
                    if (missingCaves.isEmpty() || qx % UNDERGROUND_STRIDE_QUARTS != 0 || qz % UNDERGROUND_STRIDE_QUARTS != 0) continue;
                    int x = (origin + qx) << 2, z = (origin + qz) << 2;
                    UndergroundBiomeResolver.Column column = underground.column(x, z, 0, () -> SOLID_SURFACE_Y, SOLID_SURFACE_Y);
                    for (int y = SOLID_SURFACE_Y - 4; y >= -64; y -= 8) {
                        int id = underground.resolve(surfaceId, x, y, z, SOLID_SURFACE_Y, column);
                        if (id >= 0) missingCaves.remove(vanillaKey(biomes, id));
                    }
                }
            }
            if (missingSurface.isEmpty() && missingCaves.isEmpty()) return;
        }
        fail("Vanilla overworld biomes with no reachable DefaultPreset biome (world seeds " + sampled + ", "
                + (QUARTS * 4) + " blocks square each): surface " + missingSurface + ", underground " + missingCaves);
    }

    private static String vanillaKey(IBiome[] biomes, int id) {
        return biomes[id].getBiomeSettings().getIdentitySettings().getVanillaBiome();
    }
}
