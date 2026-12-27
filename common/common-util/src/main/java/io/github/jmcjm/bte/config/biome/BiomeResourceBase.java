package io.github.jmcjm.bte.config.biome;

import java.util.ArrayList;
import java.util.List;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;

/** Represents a BiomeConfig ResourceQueue resource. */
public abstract class BiomeResourceBase extends ConfigFunction<BiomeSettings>
{
    protected final BiomeSettings biomeSettings;

    static BiomeResourceBase createResource (
			BiomeSettings config,
			Class<? extends BiomeResourceBase> clazz,
			BTEWorldInfo bteWorldInfo,
			Object... args
	) {
		List<String> stringArgs = new ArrayList<String>(args.length);
		for (Object arg : args)
		{
			stringArgs.add("" + arg);
		}

		try
		{
			return clazz.getConstructor(BiomeSettings.class, List.class, BTEWorldInfo.class)
						.newInstance(config, stringArgs, bteWorldInfo);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	// We're using reflection to match constructors for resources, so resource classes must implement this 
	// constructor or createResource / io.github.jmcjm.bte.config.biome.BiomeResourcesManager.getConfigFunction() will fail. 
	public BiomeResourceBase(BiomeSettings biomeSettings, List<String> args) {
        this.biomeSettings = biomeSettings;
    }
}
