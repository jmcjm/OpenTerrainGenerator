package io.github.jmcjm.bte.gen.biome.layers;

import io.github.jmcjm.bte.gen.biome.layers.type.ParentedLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerSampleContext;
import io.github.jmcjm.bte.interfaces.ILayerSampler;

/**
 * Gets the biome id of the sample of this position by removing the extra land and other data.
 */
class FinalizeLayer implements ParentedLayer
{
	private final boolean riversEnabled;
	private int[] riverBiomes;
	
	public FinalizeLayer(boolean riversEnabled, int[] riverBiomes)
	{
		this.riversEnabled = riversEnabled;
		this.riverBiomes = riverBiomes;
	}
	
	@Override
	public int sample(LayerSampleContext<?> context, ILayerSampler parent, int x, int z)
	{
		int sample = parent.sample(x, z);

		// Check river bits before masking them away
		boolean isRiver = (sample & BiomeLayers.RIVER_BITS) != 0;

		// Remove all the metadata bits from the sample
		sample = sample & BiomeLayers.BIOME_BITS;

		if (this.riversEnabled && isRiver)
		{
			int riverBiomeId = this.riverBiomes[sample];
			if(riverBiomeId >= 0)
			{
				sample = riverBiomeId;
			}
		}

		return sample;
	}
}
