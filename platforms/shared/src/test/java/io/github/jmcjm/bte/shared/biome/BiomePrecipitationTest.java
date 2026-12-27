package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A biome without a vanilla counterpart is dry when its BiomeWetness is 0, as in OTG 1.12 and 1.16;
 * with any other wetness it rains or snows. DefaultPreset's Hell (wetness 0.0) and Sky (0.5) have no
 * VanillaBiome.
 */
class BiomePrecipitationTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void zeroWetnessWithoutCounterpartHasNoPrecipitation() {
        DimensionPreset preset = TestDimensionPresetLoader.loadPreset(Path.of(System.getProperty("bte.resourcesDir")), "DefaultPreset");
        assertNotNull(preset);
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        BiomeFactory factory = new BiomeFactory(registries.lookupOrThrow(Registries.PLACED_FEATURE),
                registries.lookupOrThrow(Registries.CARVER), null);

        Biome hell = factory.createBTEBiome(preset.getConfig(), biome(preset, "Hell"), null);
        Biome sky = factory.createBTEBiome(preset.getConfig(), biome(preset, "Sky"), null);

        assertFalse(hell.hasPrecipitation(), "Hell, BiomeWetness 0.0");
        assertTrue(sky.hasPrecipitation(), "Sky, BiomeWetness 0.5");
    }

    private static BiomeConfig biome(DimensionPreset preset, String name) {
        return preset.getBiomeConfigList().stream()
                .filter(config -> config.getIdentitySettings().getBiomeName().equals(name))
                .findFirst().orElseThrow(() -> new AssertionError(name + " not in DefaultPreset"));
    }
}
