package io.github.jmcjm.bte.gen.biome.layers;

import io.github.jmcjm.bte.gen.biome.layers.type.MergingLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerRandomnessSource;
import io.github.jmcjm.bte.interfaces.ILayerSampler;

public class MergeOceanTemperatureLayer implements MergingLayer
{
	private final BiomeLayerData data;

	public MergeOceanTemperatureLayer(BiomeLayerData data)
	{
		this.data = data;
	}

	@Override
	public int sample(LayerRandomnessSource context, ILayerSampler mainSampler, ILayerSampler oceanSampler, int x, int z)
	{
		int sample = mainSampler.sample(x, z);

		// If we're not land, return ocean
		if (!BiomeLayers.isLand(sample))
		{
			if (this.data.oceanTemperatures[2] != 0 && this.data.freezesOcean(sample))
			{
				return this.data.oceanTemperatures[2]; // Frozen ocean
			}
			return oceanSampler.sample(x, z);
		}

		// Land without a biome group is the default ocean, optionally with the local ocean temperature.
		// The land and river bits are kept, so a river here takes the RiverBiome of the temperature
		// ocean instead of DefaultOceanBiome's (documented on OceanTemperatureOnUngroupedLand).
		if (this.data.biomeSettings.isOceanTemperatureOnUngroupedLand() && (sample & BiomeLayers.BIOME_BITS) == 0)
		{
			int temperature = oceanSampler.sample(x, z);
			if (temperature != 0)
			{
				return (sample & ~BiomeLayers.BIOME_BITS) | temperature;
			}
			return sample;
		}

		if (this.data.deepOceanBiome != -1 && (sample & BiomeLayers.BIOME_BITS) == this.data.deepOceanBiome)
		{
			int variant = this.data.getDeepOceanVariant(oceanSampler.sample(x, z));
			if (variant != -1)
			{
				return (sample & ~BiomeLayers.BIOME_BITS) | variant;
			}
		}

		// Return biome sample
		return sample;
	}
}
