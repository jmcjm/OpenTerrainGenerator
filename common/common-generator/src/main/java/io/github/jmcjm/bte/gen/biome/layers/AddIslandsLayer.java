package io.github.jmcjm.bte.gen.biome.layers;

import static io.github.jmcjm.bte.gen.biome.layers.BiomeLayers.LAND_BIT;

import io.github.jmcjm.bte.gen.biome.layers.type.DiagonalCrossSamplingLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerSampleContext;

/**
 * Fuzzes the edge of land and ocean by adding islands and adding ocean.
 */
class AddIslandsLayer implements DiagonalCrossSamplingLayer
{
	private final boolean forceLandAtSpawn;

	AddIslandsLayer(boolean forceLandAtSpawn)
	{
		this.forceLandAtSpawn = forceLandAtSpawn;
	}

	@Override
	public int sample(LayerSampleContext<?> context, int x, int z, int sw, int se, int ne, int nw, int center)
	{
		// ForceLandAtSpawn: the origin cell is land since LandLayer and is never turned back into ocean.
		if (this.forceLandAtSpawn && x == 0 && z == 0 && BiomeLayers.isLand(center))
		{
			return center;
		}

		// Initialize the sample as always land... for some reason.
		int sample = center | LAND_BIT;

		// If the center is not land and one of the corners is, set it to ocean 2/3 of the time.
		if (!BiomeLayers.isLand(center) && (BiomeLayers.isLand(nw) || BiomeLayers.isLand(ne) || BiomeLayers.isLand(sw) || BiomeLayers.isLand(se)))
		{
			if (context.nextInt(3) != 0)
			{
				sample ^= LAND_BIT;
			}
		// If the center is land and one of the corners isn't, there's a 1/5 chance to set it to ocean.
		} else if (BiomeLayers.isLand(center) && (!BiomeLayers.isLand(nw) || !BiomeLayers.isLand(ne) || !BiomeLayers.isLand(sw) || !BiomeLayers.isLand(se)))
		{
			if (context.nextInt(5) == 0)
			{
				sample ^= LAND_BIT;
			}
		}
		else if (!BiomeLayers.isLand(center))
		{
			sample ^= LAND_BIT;
		}

		return sample;
	}
}
