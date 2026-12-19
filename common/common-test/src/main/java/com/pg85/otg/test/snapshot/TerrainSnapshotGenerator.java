package com.pg85.otg.test.snapshot;

import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.ILayerSource;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.test.gen.TestChunkBuffer;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.gen.JigsawStructureData;
import com.pg85.otg.util.gen.OTGWorldInfo;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

import java.time.Instant;
import java.util.Random;

/** Runs OTGChunkGenerator over a chunk region and captures heightmap and Y slices for regression checks. */
public class TerrainSnapshotGenerator {

    public static final int[] SLICE_Y_LEVELS = {-64, 0, 64, 128, 192, 256};

    /** One sample per chunk, at its local (0,0). */
    public static final int HEIGHTMAP_RESOLUTION = 16;

    private final DimensionPreset preset;
    private final ILayerSource biomeProvider;
    private final IBiome[] biomes;
    private final OTGWorldInfo worldInfo;
    private final long seed;
    private final String version;
    private final OTGChunkGenerator generator;

    public TerrainSnapshotGenerator(
            DimensionPreset preset,
            ILayerSource biomeProvider,
            IBiome[] biomes,
            OTGWorldInfo worldInfo,
            long seed,
            String version
    ) {
        this.preset = preset;
        this.biomeProvider = biomeProvider;
        this.biomes = biomes;
        this.worldInfo = worldInfo;
        this.seed = seed;
        this.version = version;

        this.generator = new OTGChunkGenerator(preset, biomeProvider, biomes, worldInfo);
        this.generator.setSeed(seed);
    }

    /** Chunk bounds are inclusive. */
    public SnapshotModel generateSnapshot(int fromChunkX, int fromChunkZ, int toChunkX, int toChunkZ) {
        SnapshotModel snapshot = new SnapshotModel();

        snapshot.metadata = new SnapshotModel.Metadata(
                seed,
                version,
                new SnapshotModel.Region(fromChunkX, fromChunkZ, toChunkX, toChunkZ),
                Instant.now(),
                preset.getFolderName()
        );

        snapshot.heightmap = new SnapshotModel.Heightmap(HEIGHTMAP_RESOLUTION);

        ObjectList<JigsawStructureData> emptyStructures = new ObjectArrayList<>();

        Random random = new Random(seed);

        for (int chunkX = fromChunkX; chunkX <= toChunkX; chunkX++) {
            for (int chunkZ = fromChunkZ; chunkZ <= toChunkZ; chunkZ++) {
                TestChunkBuffer buffer = new TestChunkBuffer(
                        chunkX, chunkZ,
                        worldInfo.minY(), worldInfo.maxY()
                );

                ChunkCoordinate chunkCoord = ChunkCoordinate.fromChunkCoords(chunkX, chunkZ);

                random.setSeed(seed ^ ((long) chunkX * 341873128712L + (long) chunkZ * 132897987541L));

                generator.populateNoise(worldInfo, buffer, chunkCoord, emptyStructures, random);

                int worldX = chunkX * 16;
                int worldZ = chunkZ * 16;

                int heightY = buffer.getHighestBlockY(0, 0);
                snapshot.heightmap.setHeight(worldX, worldZ, heightY);

                for (int yLevel : SLICE_Y_LEVELS) {
                    if (yLevel >= worldInfo.minY() && yLevel <= worldInfo.maxY()) {
                        String blockName = buffer.getBlockNameAt(0, yLevel, 0);
                        snapshot.setBlock(yLevel, worldX, worldZ, blockName);
                    }
                }
            }
        }

        return snapshot;
    }
}
