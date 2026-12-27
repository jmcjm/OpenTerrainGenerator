package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;

public interface IBiome
{
	BiomeSettings getBiomeSettings();

	/** The temperature of the biome, which in the game does not depend on the position. */
	float getTemperatureAt(int x, int y, int z);

	/** The temperature the game uses for rain and snow at this position: it drops with height, and frozen oceans have warmer patches. */
	default float getTemperatureWithHeight(int x, int y, int z)
	{
		return getTemperatureAt(x, y, z);
	}
}
