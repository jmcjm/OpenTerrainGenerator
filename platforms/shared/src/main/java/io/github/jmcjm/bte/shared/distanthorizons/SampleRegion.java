package io.github.jmcjm.bte.shared.distanthorizons;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.interfaces.IEntityFunction;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.gen.SharedWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.Random;

/** The world BTE's own resources see while they decorate one chunk of a {@link SampleLevel}: one biome everywhere. */
final class SampleRegion extends SharedWorldGenRegion {
    private final BTEChunkGenerator generator;
    private final IBiome biome;
    private final ICachedBiomeProvider biomes;

    SampleRegion(SharedBTEChunkGenerator chunkGenerator, SampleLevel level, ChunkAccess chunk, IBiome biome) {
        super(chunkGenerator.getPreset().getFolderName(), BTE.getEngine().getPluginConfig(), chunkGenerator.getPreset().getConfig(),
                chunkGenerator.getBteWorldInfo(), level, chunk, chunkGenerator, chunkGenerator.getInternalGenerator());
        this.generator = chunkGenerator.getInternalGenerator();
        this.biome = biome;
        this.biomes = new OneBiome(biome);
    }

    @Override
    protected BTEChunkGenerator getInternalGenerator() {
        return this.generator;
    }

    @Override
    public ICachedBiomeProvider getCachedBiomeProvider() {
        return this.biomes;
    }

    @Override
    public IBiome getBiomeForDecoration(int x, int z) {
        return this.biome;
    }

    @Override
    public BiomeSettings getBiomeConfigForDecoration(int worldX, int worldZ) {
        return this.biome.getBiomeSettings();
    }

    @Override
    public void setBlock(int x, int y, int z, LocalMaterialData material, NamedBinaryTag nbt, ReplaceBlockMatrix replaceBlocks) {
        super.setBlock(x, y, z, material, null, replaceBlocks);
    }

    @Override
    public void spawnEntity(IEntityFunction entityData) {
    }

    @Override
    public void placeDungeon(Random random, int x, int y, int z) {
    }

    // The sample repeats in every direction, so there is no block outside it.

    @Override
    protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
        return getMaterialDirect(x, y, z);
    }

    @Override
    protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return getHighestBlockYAt(this.worldGenLevel, x, this.worldGenLevel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z, findSolid, findLiquid, ignoreLiquid, ignoreSnow, false);
    }

    private record OneBiome(IBiome biome) implements ICachedBiomeProvider {
        private BiomeSettings[] settings(int count) {
            BiomeSettings[] settings = new BiomeSettings[count];
            Arrays.fill(settings, this.biome.getBiomeSettings());
            return settings;
        }

        private IBiome[] biomes(int count) {
            IBiome[] biomes = new IBiome[count];
            Arrays.fill(biomes, this.biome);
            return biomes;
        }

        @Override
        public BiomeSettings[] getBiomeConfigsForChunk(ChunkCoordinate chunk) {
            return settings(16 * 16);
        }

        @Override
        public IBiome[] getBiomesForChunk(ChunkCoordinate chunk) {
            return biomes(16 * 16);
        }

        @Override
        public IBiome[] getBiomesForChunks(ChunkCoordinate chunk, int widthHeightInBlocks) {
            return biomes(widthHeightInBlocks * widthHeightInBlocks);
        }

        @Override
        public BiomeSettings getBiomeConfig(int x, int z, boolean cacheChunk) {
            return this.biome.getBiomeSettings();
        }

        @Override
        public BiomeSettings getBiomeConfig(int x, int z) {
            return this.biome.getBiomeSettings();
        }

        @Override
        public IBiome getBiome(int x, int z) {
            return this.biome;
        }

        @Override
        public BiomeSettings[] getNoiseBiomeConfigsForRegion(int noiseStartX, int noiseStartZ, int widthHeight) {
            return settings(widthHeight * widthHeight);
        }

        @Override
        public BiomeSettings getNoiseBiomeConfig(int x, int z, boolean cacheChunk) {
            return this.biome.getBiomeSettings();
        }

        @Override
        public IBiome getNoiseBiome(int x, int z) {
            return this.biome;
        }
    }
}
