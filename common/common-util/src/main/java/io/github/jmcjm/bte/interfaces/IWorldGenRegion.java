package io.github.jmcjm.bte.interfaces;

import java.util.Random;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.Vec3;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import io.github.jmcjm.bte.util.gen.DecorationArea;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.minecraft.TreeType;

public interface IWorldGenRegion extends ISurfaceGeneratorNoiseProvider
{
	default ILogger getLogger() {
		return BTELog.getLogger();
	}
	IPluginConfig getPluginConfig();
	DimensionPresetSettings getConfig();
	BTEWorldInfo getWorldInfo();
	String getPresetFolderName();
	long getSeed();

	ChunkCoordinate getSpawnChunk();
	
	// Any getBiome/getBiomeConfig requests done as a part
	// of chunk decoration should call getBiomeForDecoration(),
	// unless they are intentionally querying outside of
	// the area being decorated, in which case use getBiome().

	ICachedBiomeProvider getCachedBiomeProvider();
	IBiome getBiomeForDecoration(int x, int z);
	BiomeSettings getBiomeConfigForDecoration(int worldX, int worldZ);
	boolean placeTree(TreeType type, Random rand, int x, int y, int z);
	LocalMaterialData getMaterial(int x, int y, int z);
	LocalMaterialData getMaterial(int x, int y, int z, Vec3 vec);
	LocalMaterialData getMaterialDirect(int x, int y, int z);
	int getBlockAboveLiquidHeight(int x, int z);
	int getBlockAboveSolidHeight(int x, int z);
	int getHighestSolidBlockAt(int x, int z);
	int getHighestYAt(int x, int z);
	int getHighestBlockAboveYAt(int x, int z);
	int getHighestBlockYAt(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow, boolean ignoreLeaves);
	int getHeightMapHeight(int x, int z);
	int getLightLevel(int x, int y, int z);
	void setBlockDirect(int x, int y, int z, LocalMaterialData material);
	void setBlock(int x, int y, int z, LocalMaterialData material);
	void setBlock(int x, int y, int z, LocalMaterialData material, NamedBinaryTag metaDataTag);
	void setBlock(int x, int y, int z, LocalMaterialData material, ReplaceBlockMatrix replaceBlocksMatrix);
	void setBlock(int x, int y, int z, LocalMaterialData material, NamedBinaryTag metaDataTag, ReplaceBlockMatrix replaceBlocksMatrix);
	/** Keeps a fluid written at this position from flowing while the chunk is generated. A block update later still wakes it. */
	void keepFluidStill(int x, int y, int z);

	// Underground biome region mask: while active, block placement is committed only
	// inside the active underground biome's 3D region.
	// CONTRACT: endUndergroundBiomeMask() MUST be called in a finally block paired with
	// begin(); the same region instance is reused after decoration (e.g. snow/ice), so a
	// leaked mask would silently suppress later block placement.
	default void beginUndergroundBiomeMask(IUndergroundBiomeMap map, int activeUndergroundBiomeId) {}
	default void endUndergroundBiomeMask() {}

	void spawnEntity(IEntityFunction newEntityData);
	void placeDungeon(Random random, int x, int y, int z);
	void placeFossil(Random random, int x, int y, int z);
	boolean isInsideWorldBorder(ChunkCoordinate chunkCoordinate);
	DecorationArea getDecorationArea();
	/** The object that holds the blocks of a chunk in the decorated area: the same one as long as they are kept. */
	Object getChunkIdentity(ChunkCoordinate chunkCoordinate);

	// Shadowgen

	LocalMaterialData getMaterialWithoutLoading(int x, int y, int z);
	int getHighestBlockYAtWithoutLoading(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow, boolean ignoreLeaves);
	boolean chunkHasDefaultStructure(Random worldRandom, ChunkCoordinate chunkCoordinate);	
}
