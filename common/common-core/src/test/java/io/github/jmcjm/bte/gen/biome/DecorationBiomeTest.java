package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Isle biomes about one chunk wide are decorated as themselves. */
class DecorationBiomeTest {

    @TempDir
    Path root;

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @Test
    void theBiomeInTheMiddleOfAChunkDecoratesIt() throws IOException {
        Path presetDir = this.root.resolve("DimensionPresets/Isles");
        Files.createDirectories(presetDir.resolve("Biomes"));
        Files.writeString(presetDir.resolve("Biomes/Land.bc"), "ConfigVersion: 3\nBiomeSize: 3\nBiomeRarity: 100\n");
        Files.writeString(presetDir.resolve("Biomes/Sea.bc"), "ConfigVersion: 3\n");
        Files.writeString(presetDir.resolve("Biomes/Isle.bc"),
                "ConfigVersion: 3\nIsleInBiome: Land\nBiomeSizeWhenIsle: 8\nBiomeRarityWhenIsle: 90\n");
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\nSettingsMode: WriteDisable\nBiomeMode: Normal\n"
                + "GenerationDepth: 10\nLandRarity: 100\nLandSize: 0\nRiversEnabled: false\nDefaultOceanBiome: Sea\nIsleBiomes: Isle\n"
                + "BiomeGroup(Land, 0, 100, Land)\n");
        PresetLayers layers = PresetLayers.load(presetDir, 1L);
        CachedBiomeProvider provider = new CachedBiomeProvider(layers::sampler, layers.biomes());

        int isles = 0;
        for (int chunkX = 0; chunkX < 64; chunkX++) {
            for (int chunkZ = 0; chunkZ < 64; chunkZ++) {
                ChunkCoordinate chunk = ChunkCoordinate.fromChunkCoords(chunkX, chunkZ);
                IBiome ground = provider.getBiomesForChunk(chunk)[8 * 16 + 8];
                assertEquals(name(ground), name(provider.getDecorationBiome(chunk)), chunk.toString());
                if (name(ground).equals("Isle")) {
                    isles++;
                }
            }
        }
        assertTrue(isles > 20, isles + " chunks of Isle");
    }

    private static String name(IBiome biome) {
        return biome.getBiomeSettings().getIdentitySettings().getBiomeName();
    }
}
