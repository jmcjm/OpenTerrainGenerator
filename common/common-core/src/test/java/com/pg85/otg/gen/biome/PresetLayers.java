package com.pg85.otg.gen.biome;

import com.google.common.hash.Hashing;
import com.pg85.otg.OTG;
import com.pg85.otg.biome.BiomePlan;
import com.pg85.otg.biome.BiomePlanResolver;
import com.pg85.otg.config.biome.BiomeConfig;
import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.gen.biome.layers.BiomeLayerData;
import com.pg85.otg.gen.biome.layers.BiomeLayers;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IBiomeResourceLocation;
import com.pg85.otg.interfaces.ILayerSampler;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.presets.LocalDimensionPresetLoader;
import com.pg85.otg.test.biome.TestBiome;
import com.pg85.otg.util.biome.OTGBiomeResourceLocation;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** The biome layers of a preset on disk, resolved the way the biome loader does it, without the Minecraft registry. */
record PresetLayers(ILayerSampler sampler, Map<Integer, String> names, DimensionPreset preset, IBiome[] biomes) {

    static PresetLayers load(Path presetDir, long worldSeed) {
        DimensionPreset preset = LocalDimensionPresetLoader.loadPreset(presetDir);

        Map<IBiomeResourceLocation, BiomeSettings> byLocation = new LinkedHashMap<>();
        Map<String, BiomeSettings> byName = new HashMap<>();
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            String name = config.getIdentitySettings().getBiomeName();
            IBiomeResourceLocation location = new OTGBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(), name);
            config.setRegistryKey(location);
            byLocation.put(location, config);
            byName.put(name, config);
        }
        BiomePlan plan = BiomePlanResolver.resolve(preset.getConfig(), byLocation, byName);
        IBiome[] biomes = new IBiome[plan.totalBiomeSlots()];
        Map<Integer, String> names = new HashMap<>();
        for (BiomePlan.BiomeEntry entry : plan.biomeEntries()) {
            biomes[entry.otgBiomeId()] = new TestBiome(entry.settings(), 0.5f);
            names.put(entry.otgBiomeId(), entry.settings().getIdentitySettings().getBiomeName());
        }
        BiomeLayerData data = new BiomeLayerData(preset.getFolder(), preset.getConfig(), plan.oceanBiomeConfig(),
                plan.oceanTemperatures(), plan.groupRegistry(), plan.biomeDepths(), plan.groupDepths(),
                plan.isleBiomesAtDepth(), plan.borderBiomesAtDepth(), plan.biomeIdsByName(), plan.biomeColorMap(), biomes);

        // The game hands the layers the obfuscated world seed.
        long seed = Hashing.sha256().hashLong(worldSeed).asLong();
        return new PresetLayers(BiomeLayers.create(seed, data, OTG.getEngine().getLogger()), names, preset, biomes);
    }

    String biomeAt(int x, int z) {
        return this.names.get(this.sampler.sample(x, z));
    }
}
