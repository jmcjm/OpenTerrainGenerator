package com.pg85.otg.gen.biome.layers;

import com.pg85.otg.gen.biome.layers.type.InitLayer;
import com.pg85.otg.gen.biome.layers.util.LayerSampleContext;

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
			return this.data.oceanTemperatures[2]; // Frozen ocean
		}
		else if (noise < this.coldThreshold)
		{
			return this.data.oceanTemperatures[3]; // Cold ocean
		}

		return 0;
	}
}
