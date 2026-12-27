package io.github.jmcjm.bte.gen.biome;

import com.google.common.hash.Hashing;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.biome.BiomePlan;
import io.github.jmcjm.bte.biome.BiomePlanResolver;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayers;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;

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
            IBiomeResourceLocation location = new BTEBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(), name);
            config.setRegistryKey(location);
            byLocation.put(location, config);
            byName.put(name, config);
        }
        BiomePlan plan = BiomePlanResolver.resolve(preset.getConfig(), byLocation, byName);
        IBiome[] biomes = new IBiome[plan.totalBiomeSlots()];
        Map<Integer, String> names = new HashMap<>();
        for (BiomePlan.BiomeEntry entry : plan.biomeEntries()) {
            biomes[entry.bteBiomeId()] = new TestBiome(entry.settings(), 0.5f);
            names.put(entry.bteBiomeId(), entry.settings().getIdentitySettings().getBiomeName());
        }
        BiomeLayerData data = new BiomeLayerData(preset.getFolder(), preset.getConfig(), plan.oceanBiomeConfig(),
                plan.oceanTemperatures(), plan.groupRegistry(), plan.biomeDepths(), plan.groupDepths(),
                plan.isleBiomesAtDepth(), plan.borderBiomesAtDepth(), plan.biomeIdsByName(), plan.biomeColorMap(), biomes);

        // The game hands the layers the obfuscated world seed.
        long seed = Hashing.sha256().hashLong(worldSeed).asLong();
        return new PresetLayers(BiomeLayers.create(seed, data, BTE.getEngine().getLogger()), names, preset, biomes);
    }

    String biomeAt(int x, int z) {
        return this.names.get(this.sampler.sample(x, z));
    }
}
