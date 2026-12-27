package io.github.jmcjm.bte.customobject.structures.bo4;

import io.github.jmcjm.bte.util.ChunkCoordinate;

/**
 * The answer to one attempt to plot a BO4 at a chunk.
 *
 * @param isBusy another thread was plotting, so the chunk was not looked at
 * @param start  the chunk of the start BO4, or null if the structure has no place there
 */
public record Bo4PlotResult(boolean isBusy, ChunkCoordinate start)
{
	static final Bo4PlotResult BUSY = new Bo4PlotResult(true, null);

	static Bo4PlotResult of(ChunkCoordinate start)
	{
		return new Bo4PlotResult(false, start);
	}
}
