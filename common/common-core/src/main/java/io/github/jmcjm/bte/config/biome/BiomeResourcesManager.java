package io.github.jmcjm.bte.config.biome;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.io.IConfigFunctionProvider;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;

public class BiomeResourcesManager implements IConfigFunctionProvider
{
	private static final Map<String, Class<? extends ConfigFunction<?>>> CONFIG_FUNCTIONS = new HashMap<>();

    private final BTEWorldInfo worldInfo;

    public BiomeResourcesManager(BTEWorldInfo worldInfo) {
        this.worldInfo = worldInfo;
    }

	private static void ensureAllConfigFunctionsRegistered()
	{
		registerAllConfigFunctions(BiomeConfig.RESOURCE_QUEUE_RESOURCES);
	}

	public static void registerAllConfigFunctions(Map<String, Class<? extends ConfigFunction<?>>> configFunctions)
	{
		for(Entry<String, Class<? extends ConfigFunction<?>>> resource : configFunctions.entrySet())
		{
			registerConfigFunction(resource.getKey(), resource.getValue());
		}
	}

	public static void registerConfigFunction(String name, Class<? extends ConfigFunction<?>> value)
	{
		CONFIG_FUNCTIONS.put(name.toLowerCase(), value);
	}

	/**
	 * Returns a config function with the given name.
	 *
	 * @param <T>    Type of the holder of the config function.
	 * @param name   The name of the config function.
	 * @param holder The holder of the config function, like
	 *               {@link DimensionPresetSettings}.
	 * @param args   The args of the function.
	 * @return A config function with the given name, or null if the config
	 * function requires another holder. For invalid or non-existing config
	 * functions, it returns an instance of {@link ErroredFunction}.
	 */
	// It's checked with clazz.getConstructor(holder.getClass(), ...))
	@SuppressWarnings("unchecked")
	@Override
	public <T> ConfigFunction<T> getConfigFunction(String name, T holder, List<String> args)
	{
		if (CONFIG_FUNCTIONS.isEmpty()) {
			// Ensure all config functions are registered
			ensureAllConfigFunctionsRegistered();
		}
		// Get the class of the config function
		Class<? extends ConfigFunction<?>> clazz = CONFIG_FUNCTIONS.get(name.toLowerCase());
		if (clazz == null)
		{
			return new ErroredFunction<T>(name, args, "Resource type " + name + " not found");
		}

		// Get a config function
		if(holder instanceof BiomeSettings)
		{
			try
			{
				Constructor<? extends ConfigFunction<?>> constructor = clazz.getConstructor(BiomeSettings.class, List.class);
				return (ConfigFunction<T>) constructor.newInstance(holder, args);
			}
			catch (NoSuchMethodException e)
			{
				try
				{
					Constructor<? extends ConfigFunction<?>> constructor = clazz.getConstructor(BiomeSettings.class, List.class, BTEWorldInfo.class);
					return (ConfigFunction<T>) constructor.newInstance(holder, args, this.worldInfo);
				}
				catch (NoSuchMethodException e2)
				{
					// Probably uses another holder type
					return null;
				}
				catch (InstantiationException | IllegalAccessException e2)
				{
					throw new RuntimeException(e2);
				}
				catch (InvocationTargetException e2)
				{
					Throwable cause = e2.getCause();
					return new ErroredFunction<T>(name, args, "Resource type " + name + " had invalid parameters and could not be parsed, error: " + cause);
				}
			}
			catch (InstantiationException | IllegalAccessException e)
			{
				throw new RuntimeException(e);
			}
			catch (InvocationTargetException e)
			{
				Throwable cause = e.getCause();
				return new ErroredFunction<T>(name, args, "Resource type " + name + " had invalid parameters and could not be parsed, error: " + cause);
			}
		}
		else
		{
			return null;
		}
	}
}
