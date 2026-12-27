package io.github.jmcjm.bte.util.gen;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import lombok.Getter;

import java.util.Random;

/**
 * Holds early generator information about a chunk, like water levels, noise
 * values, etc.
 */
public final class GeneratingChunk
{

	private static final int BEDROCK_LAYER_HEIGHT = 5;
	@Getter
	private final BTEWorldInfo worldHeight;
	public final Random random;
	private final int[] waterLevel;
	private final double[] surfaceNoise;

	public GeneratingChunk(Random random, int[] waterLevel, double[] surfaceNoise, BTEWorldInfo worldHeight)
	{
		this.random = random;
		this.waterLevel = waterLevel;
		this.surfaceNoise = surfaceNoise;
		this.worldHeight = worldHeight;
	}

	/**
	 * Gets the surface noise value at the given position.
	 * 
	 * @param x X position, 0 <= x < {@value ChunkCoordinate#CHUNK_SIZE}.
	 * @param z Z position, 0 <= z < {@value ChunkCoordinate#CHUNK_SIZE}.
	 * @return The surface noise value.
	 */
	public double getNoise(int x, int z)
	{
		return this.surfaceNoise[x + z * Constants.CHUNK_SIZE];
	}

	/**
	 * Gets the water level at the given position.
	 * 
	 * @param x X position, 0 <= x < {@value ChunkCoordinate#CHUNK_SIZE}.
	 * @param z Z position, 0 <= z < {@value ChunkCoordinate#CHUNK_SIZE}.
	 * @return The water level.
	 */
	public int getWaterLevel(int x, int z)
	{
		return this.waterLevel[z + x * Constants.CHUNK_SIZE];
	}

	/**
	 * Gets whether bedrock should be created at the given position.
	 *
	 * @param presetConfig The presetConfig, for bedrock settings.
	 * @param y			The y position.
	 * @return True if bedrock should be created, false otherwise.
	 */
	public boolean mustCreateBedrockAt(boolean flatBedrock, boolean disableBedrock, boolean ceilingBedrock, int y)
	{
		// The "- 2" that appears in this method, comes from that heightCap -
		// 1 is the highest place where a block can be placed, and heightCap -
		// 2 is the highest place where bedrock can be generated to make sure
		// there are no light glitches - see #117

		// Handle flat bedrock
		if (flatBedrock)
		{
			if (!disableBedrock && y <= worldHeight.getXAboveMin(1))
			{
				return true;
			}
            return ceilingBedrock && y >= worldHeight.getXBelowMax(1);
        }

		// Otherwise we have normal bedrock
		if (!disableBedrock && y < worldHeight.getXAboveMin(BEDROCK_LAYER_HEIGHT))
		{
			return y <= worldHeight.getXAboveMin(BEDROCK_LAYER_HEIGHT, random);
		}
		if (ceilingBedrock && y > worldHeight.getXBelowMax(BEDROCK_LAYER_HEIGHT) && y < worldHeight.maxY())
		{
			int amountBelowHeightCap = worldHeight.getXBelowMax(y + 1);
			if (amountBelowHeightCap < 0 || amountBelowHeightCap > BEDROCK_LAYER_HEIGHT)
			{
				return false;
			}

			return amountBelowHeightCap <= this.random.nextInt(BEDROCK_LAYER_HEIGHT);
		}
		return false;
	} 
}
