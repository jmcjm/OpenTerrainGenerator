package io.github.jmcjm.bte.customobject.util;

import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

/** The room an object needs to grow from a sapling. */
public final class SaplingRoom
{
	private SaplingRoom() {}

	/** Whether the object's block goes where {@code present} stands. */
	public static boolean isWritten(LocalMaterialData present, LocalMaterialData objectBlock)
	{
		return present.isAir() || present.isReplaceableByTree() && !objectBlock.isEmptyOrAir();
	}

	/** Takes away the other half of a two-block plant, one half of which the object is about to replace. */
	public static void removeOtherHalf(IWorldGenRegion region, int x, int y, int z)
	{
		LocalMaterialData present = region.getMaterial(x, y, z);
		LocalMaterialData[] halves = present.getDoublePlantHalves();
		if (halves == null)
		{
			return;
		}
		boolean lower = present.isMaterial(halves[0]);
		int otherY = lower ? y + 1 : y - 1;
		LocalMaterialData other = region.getMaterial(x, otherY, z);
		if (other != null && other.isMaterial(halves[lower ? 1 : 0]))
		{
			// setBlock would let water beside the plant flow into the gap.
			region.setBlockDirect(x, otherY, z, LocalMaterials.AIR);
		}
	}
}
