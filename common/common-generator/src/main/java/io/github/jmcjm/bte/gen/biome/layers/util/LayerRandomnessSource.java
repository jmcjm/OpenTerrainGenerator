package io.github.jmcjm.bte.gen.biome.layers.util;

import io.github.jmcjm.bte.gen.noise.PerlinNoiseSampler;

public interface LayerRandomnessSource
{
	int nextInt(int bound);

	PerlinNoiseSampler getNoiseSampler();
}
