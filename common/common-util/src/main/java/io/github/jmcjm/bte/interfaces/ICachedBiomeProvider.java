package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.util.ChunkCoordinate;

public interface ICachedBiomeProvider
{
	public BiomeSettings[] getBiomeConfigsForChunk(ChunkCoordinate chunkCoordinate);
	public IBiome[] getBiomesForChunk(ChunkCoordinate chunkCoordinate);
	public IBiome[] getBiomesForChunks(ChunkCoordinate chunkCoord, int widthHeightInChunks);	
	public BiomeSettings getBiomeConfig(int x, int z, boolean cacheChunk);
	public BiomeSettings getBiomeConfig(int x, int z);
	public IBiome getBiome(int x, int z);

	/** The biome whose resources a chunk gets: the one at block 8, 8, as in OTG 1.12. */
	default IBiome getDecorationBiome(ChunkCoordinate chunk)
	{
		// Not the noise biome: small isles are laid out on the chunk grid, and its cell 2, 2 often misses them.
		return getBiome(chunk.getBlockX() + 8, chunk.getBlockZ() + 8);
	}

	public BiomeSettings[] getNoiseBiomeConfigsForRegion(int noiseStartX, int noiseStartZ, int widthHeight);
	public BiomeSettings getNoiseBiomeConfig(int x, int z, boolean cacheChunk);
	public IBiome getNoiseBiome(int x, int z);
}
