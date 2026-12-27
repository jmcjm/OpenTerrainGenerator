package io.github.jmcjm.bte.gen.biome.layers;

import io.github.jmcjm.bte.gen.biome.layers.type.InitLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerSampleContext;

public class OceanTemperatureLayer implements InitLayer
{
	private final BiomeLayerData data;
	private final double warmThreshold;
	private final double lukewarmThreshold;
	private final double coldThreshold;
	private final double frozenThreshold;

	public OceanTemperatureLayer(BiomeLayerData data)
	{
		this.data = data;
		this.warmThreshold = data.biomeSettings.getWarmOceanThreshold();
		this.lukewarmThreshold = data.biomeSettings.getLukewarmOceanThreshold();
		this.coldThreshold = data.biomeSettings.getColdOceanThreshold();
		this.frozenThreshold = data.biomeSettings.getFrozenOceanThreshold();
	}

	@Override
	public int sample(LayerSampleContext<?> context, int x, int z)
	{
		double noise = context.getNoiseSampler().sample((double)x / 8.0, (double)z / 8.0D, 0.0D, 0.0D, 0.0D);
		if (noise > this.warmThreshold)
		{
			return this.data.oceanTemperatures[0]; // Warm ocean
		}
		else if (noise > this.lukewarmThreshold)
		{
			return this.data.oceanTemperatures[1]; // Lukewarm ocean
		}
		else if (noise < this.frozenThreshold)
		{
			// FrozenOcean: false has no frozen ocean anywhere
			return this.data.oceanTemperatures[this.data.biomeSettings.isFrozenOcean() ? 2 : 3];
		}
		else if (noise < this.coldThreshold)
		{
			return this.data.oceanTemperatures[3]; // Cold ocean
		}

		return 0;
	}
}
