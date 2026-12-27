package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.gen.FarColumn;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.interfaces.ILayerSource;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Distant terrain is built column by column beside the chunk fill, and has to show the ground that real chunks get. */
class FarColumnTest {

    private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @Test
    void farColumnsHaveTheHeightAndSurfaceOfRealChunks() {
        PresetLayers layers = PresetLayers.load(Path.of("resources/DimensionPresets/DefaultPreset"), 12345L);
        BTEChunkGenerator generator = new BTEChunkGenerator(layers.preset(), new Layers(layers.sampler()), layers.biomes(), WORLD);
        generator.setSeed(12345L);
        FarColumn far = new FarColumn(WORLD);
        long[] solid = new long[FarColumn.solidWords(WORLD)];

        int columns = 0;
        int sameHeight = 0;
        int sameSurface = 0;
        BTEChunkGenerator.GENERATING_SHADOW_CHUNK.set(true);
        try {
            // Every 16th chunk, so that the area holds many biomes.
            for (int chunkX = -96; chunkX < 96; chunkX += 16) {
                for (int chunkZ = -96; chunkZ < 96; chunkZ += 16) {
                    Chunk chunk = new Chunk(ChunkCoordinate.fromChunkCoords(chunkX, chunkZ));
                    generator.populateNoise(WORLD, chunk, chunk.coordinate, ObjectLists.emptyList(), new Random(1));
                    for (int column = 0; column < 256; column += 7) {
                        int x = chunkX * 16 + (column >> 4);
                        int z = chunkZ * 16 + (column & 15);
                        generator.getSolidBlocks(solid, 0, x, z, true);
                        far.setSolid(solid, 0);
                        generator.buildFarColumn(far, generator.getCachedBiomeProvider().getBiome(x, z), x, z, new Random(column));
                        int top = 383;
                        while (top > 0 && chunk.at(column, top).isAir() && far.blockAt(top).isAir()) {
                            top--;
                        }
                        // Chance decides the depth of the ground, the odd bare spot and the top block of icebergs.
                        if (chunk.at(column, top).isAir() == far.blockAt(top).isAir()) {
                            sameHeight++;
                        } else {
                            assertEquals(chunk.at(column, top - 1).isAir(), far.blockAt(top - 1).isAir(), "height at " + x + ", " + z);
                        }
                        columns++;
                        if (chunk.at(column, top).isMaterial(far.blockAt(top))) {
                            sameSurface++;
                        }
                    }
                }
            }
        } finally {
            BTEChunkGenerator.GENERATING_SHADOW_CHUNK.remove();
        }
        assertTrue(sameHeight > columns * 0.999, sameHeight + " of " + columns + " columns have the same height");
        assertTrue(sameSurface > columns * 0.98, sameSurface + " of " + columns + " columns have the same surface block");
    }

    private record Layers(ILayerSampler sampler) implements ILayerSource {
        @Override
        public ILayerSampler getSampler() {
            return this.sampler;
        }
    }

    private static final class Chunk extends ChunkBuffer {
        private final ChunkCoordinate coordinate;
        private final LocalMaterialData[] blocks = new LocalMaterialData[256 * 384];

        private Chunk(ChunkCoordinate coordinate) {
            this.coordinate = coordinate;
        }

        private LocalMaterialData at(int column, int index) {
            LocalMaterialData block = this.blocks[column * 384 + index];
            return block != null ? block : LocalMaterials.AIR;
        }

        @Override
        public ChunkCoordinate getChunkCoordinate() {
            return this.coordinate;
        }

        @Override
        public void setBlock(int x, int y, int z, LocalMaterialData material) {
            this.blocks[(x * 16 + z) * 384 + y + 64] = material;
        }

        @Override
        public LocalMaterialData getBlock(int x, int y, int z) {
            return at(x * 16 + z, y + 64);
        }
    }
}
