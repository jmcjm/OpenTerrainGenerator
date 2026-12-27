package io.github.jmcjm.bte.config.preset;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.io.IConfigFunctionProvider;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DimensionPresetResourcesManager implements IConfigFunctionProvider {
    private static final Map<String, Class<? extends ConfigFunction<?>>> CONFIG_FUNCTIONS = new HashMap<>();

    private static final DimensionPresetResourcesManager INSTANCE = new DimensionPresetResourcesManager();

    public static DimensionPresetResourcesManager get()
    {
        return INSTANCE;
    }

    private static void ensureAllConfigFunctionsRegistered()
    {
        registerAllConfigFunctions(DimensionPresetConfig.CONFIG_FUNCTIONS);
    }

    public static void registerAllConfigFunctions(Map<String, Class<? extends ConfigFunction<?>>> configFunctions)
    {
        for(Map.Entry<String, Class<? extends ConfigFunction<?>>> resource : configFunctions.entrySet())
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
        try
        {
            Constructor<? extends ConfigFunction<?>> constructor = getConstructor(holder, clazz);
            assert constructor != null;
            return (ConfigFunction<T>) constructor.newInstance(holder, args);
        }
        catch (NoSuchMethodException e1)
        {
            // Probably uses another holder type
            return null;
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

    private static <T> Constructor<? extends ConfigFunction<?>> getConstructor(T holder, Class<? extends ConfigFunction<?>> clazz) throws NoSuchMethodException {
        Constructor<? extends ConfigFunction<?>> constructor = null;
        if(holder instanceof DimensionPresetSettings)
        {
            // Every DimensionPresetConfig resource should have a constructor that conforms to this method signature
            constructor = clazz.getConstructor(DimensionPresetSettings.class, List.class);
        } else {
            throw new NoSuchMethodException("No valid constructor found for " + clazz.getName() + " with holder " + holder.getClass().getName());
        }
        return constructor;
    }
}
