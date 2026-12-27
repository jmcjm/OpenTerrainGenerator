package io.github.jmcjm.bte.gen.surface;

import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import io.github.jmcjm.bte.util.materials.MaterialProperties;

public class FrozenSurfaceHelper
{
	private static final int MAX_LAYERS = 8;
	private static final int MAX_LAYERS_ON_LEAVES = 3;

	public FrozenSurfaceHelper() { }

	/**
	 * Lays snow and ice on the chunk being decorated. The chunks around it may still get objects, which do not stand on snow.
	 * @param chunkCoord The chunk to freeze and snow on
	 */
	public static void freezeChunk(IWorldGenRegion worldGenRegion, ChunkCoordinate chunkCoord)
	{
		int x = chunkCoord.getChunkX() * Constants.CHUNK_SIZE;
		int z = chunkCoord.getChunkZ() * Constants.CHUNK_SIZE;
		int blockToFreezeX;
		int blockToFreezeZ;
		for (int i = 0; i < Constants.CHUNK_SIZE; i++)
		{
			for (int j = 0; j < Constants.CHUNK_SIZE; j++)
			{
				blockToFreezeX = x + i;
				blockToFreezeZ = z + j;
				freezeColumn(worldGenRegion, blockToFreezeX, blockToFreezeZ);
			}
		}
	}

	/**
	 * Performs a liquid freeze and lays down a layer of snow on a Chunk column
	 * @param x Location X
	 * @param z Location Z
	 */
	public static void freezeColumn(IWorldGenRegion worldGenRegion, int x, int z)
	{
		IBiome biome = worldGenRegion.getBiomeForDecoration(x, z);
		if (biome != null)
		{
			BiomeSettings biomeConfig = biome.getBiomeSettings();
			int blockToFreezeY = worldGenRegion.getHighestBlockAboveYAt(x, z);
			boolean betterSnowFall = worldGenRegion.getConfig().getTerrainSettings().isBetterSnowFall();
			float tempAtBlockToFreeze = getTemperature(biome, betterSnowFall, x, blockToFreezeY, z);
			if (blockToFreezeY > 0 && tempAtBlockToFreeze < Constants.SNOW_AND_ICE_TEMP)
			{
				// Start to freeze liquids
				if (!freezeLiquid(biomeConfig, worldGenRegion, x, blockToFreezeY -1, z, 0))
				{
					// Snow has to be placed on an empty space on a block that accepts snow in the world
					startSnowFall(new RegionColumn(worldGenRegion, x, z), blockToFreezeY, worldGenRegion.getWorldInfo().minY(), betterSnowFall, tempAtBlockToFreeze);
				}
			}
		}
	}

	/**
	 * Attempts to freeze liquids at the given location
	 * @param x Location X
	 * @param y Location Y
	 * @param z Location Z
	 * @return If a liquid was present at the given location (not necessarily successful in freezing)
	 */
	private static boolean freezeLiquid(BiomeSettings biomeConfig, IWorldGenRegion worldGenRegion, int x, int y, int z, int currentPropagationSize)
	{
		if (biomeConfig != null)
		{
			LocalMaterialData materialToFreeze = worldGenRegion.getMaterial(x, y, z);
			if (materialToFreeze.isLiquid())
			{
				// Water & Stationary Water => IceBlock
				LocalMaterialData iceBlock = biomeConfig.getSurfaceSettings().getIceBlockReplaced(y);
				if(shouldFreeze(x, y, z, materialToFreeze, iceBlock, LocalMaterials.WATER))
				{
					worldGenRegion.setBlock(x, y, z, iceBlock);
				} else {
					LocalMaterialData cooledLavaBlock = biomeConfig.getSurfaceSettings().getCooledLavaBlockReplaced(y);
					// Lava & Stationary Lava => CooledLavaBlock
					if(shouldFreeze(x, y, z, materialToFreeze, cooledLavaBlock, LocalMaterials.LAVA))
					{
						worldGenRegion.setBlock(x, y, z, cooledLavaBlock);
					}
				}
				return true;
			}
		}
		return false;
	}

	/**
	 * Freezes two types of blocks to a third type at a specific location.
	 *
	 * Example: WATER and STATIONARY_WATER to ICE
	 * @param x Location X
	 * @param y Location Y
	 * @param z Location Z
	 * @param thawedMaterial The material to be checked and if passed, frozen
	 * @param frozenMaterial The material to freeze the thawed material to if checks pass
	 * @param check1 The first material to check for
	 */
	private static boolean shouldFreeze(int x, int y, int z, LocalMaterialData thawedMaterial, LocalMaterialData frozenMaterial, LocalMaterialData source)
	{
		return (thawedMaterial.isMaterial(source) && !frozenMaterial.isMaterial(source));
	}

	/** The temperature that decides about snow and ice. Only BetterSnowFall lets it drop with height. */
	public static float getTemperature(IBiome biome, boolean betterSnowFall, int x, int y, int z)
	{
		return betterSnowFall ? biome.getTemperatureWithHeight(x, y, z) : biome.getTemperatureAt(x, y, z);
	}

	/**
	 * Lays snow in a column that is cold enough for it.
	 * @param y Y above the highest block of the column
	 * @param betterSnowFall Whether the amount of snow depends on the temperature, and falls through leaves
	 * @param temperature The temperature at y
	 */
	public static void startSnowFall(SnowColumn column, int y, int minY, boolean betterSnowFall, float temperature)
	{
		// One less than the number of layers.
		int snowHeight = betterSnowFall ? SurfaceSettings.getSnowHeight(temperature) : 0;
		// A column can be frozen twice, and snow of 8 layers would carry more snow.
		LocalMaterialData fullSnow = snowLayers(MAX_LAYERS);
		while (y > minY + 1 && snowHeight >= 0)
		{
			LocalMaterialData materialToSnowAt = column.getMaterial(y);
			LocalMaterialData materialToSnowOn = column.getMaterial(y - 1);
			if (
				materialToSnowAt != null &&
				materialToSnowOn != null &&
				materialToSnowAt.isAir() &&
				materialToSnowOn.canSnowFallOn() &&
				!(betterSnowFall && materialToSnowOn.isMaterial(fullSnow))
			)
			{
				// If we've spawned all snow layers, exit.
				if(setSnowFallAtLocation(column, y, snowHeight, materialToSnowOn))
				{
					break;
				}
				snowHeight -= MAX_LAYERS_ON_LEAVES;
			}
			// Leaves are solid since Minecraft 1.13, but BetterSnowFall is meant to cover the ground below them.
			if(materialToSnowOn == null || materialToSnowOn.isSolid() && !(betterSnowFall && materialToSnowOn.isLeaves()))
			{
				break;
			}
			y--;
		}
	}

	/**
	 * Applied snow to a location
	 * @param y Location Y
	 * @param snowHeight The snow to lay, one less than the number of layers
	 * @param materialToSnowOn The material that might have snow applied
	 * @return False if there is snow left that falls through leaves
	 */
	private static boolean setSnowFallAtLocation(SnowColumn column, int y, int snowHeight, LocalMaterialData materialToSnowOn)
	{
		if (materialToSnowOn.isLeaves())
		{
			column.setMaterial(y, snowLayers(Math.min(snowHeight + 1, MAX_LAYERS_ON_LEAVES)));
			return snowHeight < MAX_LAYERS_ON_LEAVES;
		}

		column.setMaterial(y, snowLayers(snowHeight + 1));

		// If we placed snow on grass or podzol, we need to update the snowy property of the grass.
		if (materialToSnowOn.isMaterial(LocalMaterials.GRASS) || materialToSnowOn.isMaterial(LocalMaterials.PODZOL))
		{
			column.setMaterial(y - 1, materialToSnowOn.withProperty(MaterialProperties.SNOWY, true));
		}

		return true;
	}

	private static LocalMaterialData snowLayers(int layers)
	{
		return layers == 1 ? LocalMaterials.SNOW : LocalMaterials.SNOW.withProperty(MaterialProperties.SNOW_LAYERS, layers);
	}

	/** The blocks of one X and Z, in a chunk or in distant terrain. */
	public interface SnowColumn
	{
		LocalMaterialData getMaterial(int y);

		void setMaterial(int y, LocalMaterialData material);
	}

	private record RegionColumn(IWorldGenRegion region, int x, int z) implements SnowColumn
	{
		@Override
		public LocalMaterialData getMaterial(int y)
		{
			return this.region.getMaterial(this.x, y, this.z);
		}

		@Override
		public void setMaterial(int y, LocalMaterialData material)
		{
			this.region.setBlock(this.x, y, this.z, material);
		}
	}
}
