package io.github.jmcjm.bte.gen.biome.layers.util;

import io.github.jmcjm.bte.interfaces.ILayerSampler;

public interface LayerFactory<A extends ILayerSampler>
{
	A make();
}
