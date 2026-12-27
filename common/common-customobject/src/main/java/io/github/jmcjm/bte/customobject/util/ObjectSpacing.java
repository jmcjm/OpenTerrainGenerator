package io.github.jmcjm.bte.customobject.util;

/**
 * Keeps placements of one custom object apart without any saved state: the world is cut into square
 * cells of chunks and the object may only be placed in one chunk of each cell, picked from the world
 * seed, the object's name and the cell. Which chunk that is never depends on what generated before.
 */
public final class ObjectSpacing
{
	private ObjectSpacing() { }

	/**
	 * The fewest chunks two candidate chunks lie apart on at least one axis, so that any two columns
	 * in them are at least minDistance blocks apart: (gap - 1) * 16 + 1 >= minDistance.
	 */
	static int gapInChunks(int minDistance)
	{
		return (minDistance + 14) / 16 + 1;
	}

	/** Side of a grid cell in chunks: the gap plus the room the candidate chunk is picked from. */
	static int cellSizeInChunks(int minDistance)
	{
		return 2 * gapInChunks(minDistance) - 1;
	}

	/**
	 * @param objectName The object's name in lower case: names are not case sensitive.
	 * @param minDistance Minimum distance in blocks between two placements of the object, 0 or less for no limit.
	 * @return True if the object may be placed in this chunk.
	 */
	public static boolean isCandidateChunk(long worldSeed, String objectName, int minDistance, int chunkX, int chunkZ)
	{
		if (minDistance <= 0)
		{
			return true;
		}
		int gap = gapInChunks(minDistance);
		int cellSize = cellSizeInChunks(minDistance);
		int cellX = Math.floorDiv(chunkX, cellSize);
		int cellZ = Math.floorDiv(chunkZ, cellSize);
		// The candidate sits in the first `gap` chunks of the cell on each axis, which leaves
		// cellSize - (gap - 1) = gap chunks to the nearest candidate of a neighbouring cell.
		long hash = mix(worldSeed ^ mix(objectName.hashCode() + mix(cellX * 0x9E3779B97F4A7C15L + cellZ)));
		int offsetX = (int) Long.remainderUnsigned(hash, gap);
		int offsetZ = (int) Long.remainderUnsigned(mix(hash), gap);
		return chunkX == cellX * cellSize + offsetX && chunkZ == cellZ * cellSize + offsetZ;
	}

	// SplitMix64 finalizer.
	private static long mix(long value)
	{
		value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
		value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
		return value ^ (value >>> 31);
	}
}
