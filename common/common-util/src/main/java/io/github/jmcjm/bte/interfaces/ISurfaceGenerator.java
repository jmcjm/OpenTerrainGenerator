package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.GeneratingChunk;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

// TODO: Lol, ye olde comment. Refactor this? 
/**
 * Minecraft 1.7 added block data support to the initial terrain generation.
 * CraftBukkit doesn't support this (yet), so all things with block data have
 * to be moved to the terrain decoration step.
 * <p />
 * The purpose of classes implementing this interface is to add the block data
 * to the surface blocks and the blocks just below that. At the moment, these
 * are the only blocks that require block data during the initial terrain
 * generation.
 */
public interface ISurfaceGenerator
{
	/**
	 * Spawns this surface layer in the world.
	 * @param generatingChunk Information about the chunk being generated.
	 * @param chunkBuffer	 The chunk buffer.
	 * @param biome	 		The biome to use for the settings.
	 * @param xInWorld		X position in the world.
	 * @param zInWorld		Z position in the world.
	 */
	void spawn(long worldSeed, GeneratingChunk generatingChunk, ChunkBuffer chunkBuffer, IBiome biome, int xInWorld, int zInWorld);

	/**
	 * Writes the settings used to a string. There must be a constructor to
	 * read this string again.
	 * 
	 * @return The settings as a string.
	 */
	String toString();

	LocalMaterialData getSurfaceBlockAtHeight(ISurfaceGeneratorNoiseProvider noiseProvider, SurfaceSettings surfaceSettings, int xInWorld, int yInWorld, int zInWorld);

	LocalMaterialData getGroundBlockAtHeight(ISurfaceGeneratorNoiseProvider noiseProvider, SurfaceSettings surfaceSettings, int xInWorld, int yInWorld, int zInWorld);
}
