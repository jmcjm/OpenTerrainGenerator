package io.github.jmcjm.bte.gen.biome.layers;

import io.github.jmcjm.bte.gen.biome.layers.type.InitLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerSampleContext;

/**
 * Initializes the biome sample for biome generation.
 */
class InitializationLayer implements InitLayer
{
	@Override
	public int sample(LayerSampleContext<?> context, int x, int y)
	{
		return 0;
	}
}
