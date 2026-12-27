package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.settings.UndergroundBiomePlacement;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeResolver;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IClimateSampler;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * DefaultPreset's cave biomes under Climate placement. Deep Dark is placed on vanilla's depth parameter (Y gradient
 * plus vanilla's terrain offset), as in vanilla: ancient cities need it at Y -27..-51, and measured from BTE's solid
 * surface vanilla's box missed that band, because BTE's terrain does not rise with low erosion as vanilla's does.
 * Lush and Dripstone Caves stay on the solid surface and keep the depths they have there.
 */
class DefaultPresetDeepDarkTest {

    @ParameterizedTest(name = "surface {0}, y {1}, erosion {2}, humidity {3}, continentalness {4}, offset {5} -> {6}")
    @CsvSource({
            // Vanilla's terrain is high here (offset 0.3), so vanilla depth at Y -27 is 1.51: Deep Dark.
            "70,  -27, -0.8, 0.0, 0.0,  0.3, DeepDark",
            // Same height under low vanilla terrain: depth 1.01 stays short of vanilla's threshold (about 1.05).
            "70,  -27, -0.8, 0.0, 0.0, -0.2, none",
            // 48 blocks below an ordinary surface is not Deep Dark.
            "70,   22, -0.8, 0.0, 0.0,  0.0, none",
            // Erosion outside vanilla's box (-0.375) at a moderate depth.
            "120,  56, -0.3, 0.0, 0.0,  0.0, none",
            // Lush and Dripstone Caves keep the depths below the solid surface where they win without Deep Dark.
            "120,  20, -0.8, 0.8, 0.0,  0.0, LushCaves",
            "120,  20, -0.8, 0.0, 0.9,  0.0, DripstoneCaves",
            "120,  40, -0.8, 0.5, 0.0,  0.0, LushCaves",
            // Where vanilla puts Deep Dark (vanilla depth 1.22) it wins over Lush Caves, although Lush Caves lie inside
            // their own box below the solid surface (98 blocks) and beat "none" there by more.
            "70,  -28, -0.8, 0.8, 0.0,  0.0, DeepDark",
            "70,  -50, -0.8, 0.8, 0.0,  0.3, DeepDark",
            // Never at or above the solid surface, however deep vanilla's depth is.
            "70,   75, -0.8, 0.0, 0.0,  2.0, none",
    })
    void caveBiome(int solidSurfaceY, int y, double erosion, double humidity, double continentalness, double offset,
                   String expected) {
        String resourcesDir = System.getProperty("bte.resourcesDir");
        DimensionPreset preset = TestDimensionPresetLoader.loadPreset(Path.of(resourcesDir), "DefaultPreset");
        assertNotNull(preset, "DefaultPreset not found under " + resourcesDir);
        List<BiomeConfig> configs = new ArrayList<>();
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            if (!config.getIdentitySettings().isTemplateForBiome()) configs.add(config);
        }
        IBiome[] biomes = new IBiome[configs.size()];
        for (int id = 0; id < biomes.length; id++) {
            BiomeSettings settings = configs.get(id);
            biomes[id] = new IBiome() {
                @Override public BiomeSettings getBiomeSettings() { return settings; }
                @Override public float getTemperatureAt(int x, int y, int z) { return 0.5f; }
            };
        }
        IClimateSampler climate = new IClimateSampler() {
            @Override public double temperature(int x, int z) { return 0.0; }
            @Override public double humidity(int x, int z) { return humidity; }
            @Override public double continentalness(int x, int z) { return continentalness; }
            @Override public double erosion(int x, int z) { return erosion; }
            @Override public double weirdness(int x, int z) { return 0.0; }
            @Override public double offset(int x, int z) { return offset; }
        };
        UndergroundBiomeResolver resolver = new UndergroundBiomeResolver(biomes, 1L, climate,
                UndergroundBiomePlacement.Climate);

        UndergroundBiomeResolver.Column column = resolver.column(0, 0, 0, () -> solidSurfaceY, solidSurfaceY);
        assertEquals(expected.equals("none") ? -1 : idOf(configs, expected),
                resolver.resolve(idOf(configs, "Plains"), 0, y, 0, solidSurfaceY, column));
    }

    private static int idOf(List<BiomeConfig> configs, String name) {
        for (int id = 0; id < configs.size(); id++) {
            if (configs.get(id).getIdentitySettings().getBiomeName().equals(name)) return id;
        }
        throw new IllegalStateException("DefaultPreset has no biome " + name);
    }
}
