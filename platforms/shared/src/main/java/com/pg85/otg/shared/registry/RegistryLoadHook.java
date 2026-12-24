package com.pg85.otg.shared.registry;

import com.pg85.otg.shared.mixin.RegistryLoadTaskAccessor;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/** Entry points of the platform RegistryLoaderMixin classes, which add OTG's presets to the running registry load. */
public final class RegistryLoadHook {

    private RegistryLoadHook() {}

    // RegistryDataLoader hands the same load-task list to createContext() and, once every
    // task has loaded, to the completion lambda OTG hooks. The list is the key that carries
    // the decoding context across; weak keys drop it when a load fails before completion.
    private static final Map<List<?>, HolderGetter.Provider> LOAD_CONTEXTS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** Called when RegistryDataLoader builds its decoding context. */
    public static void rememberLoadContext(List<?> loadTasks, HolderGetter.Provider lookups) {
        LOAD_CONTEXTS.put(loadTasks, lookups);
    }

    /**
     * Registers OTG's presets into the registries of one {@code RegistryDataLoader.load} batch.
     * Only the world-registry batch carries noise settings and no level stems, so every
     * other batch (dimensions, reloadables, network sync) is skipped.
     *
     * @param loadTasks the batch's RegistryLoadTask list
     */
    public static void loadOTGPresets(
            List<?> loadTasks,
            OTGRegistryHelper.ChunkGeneratorFactory chunkGeneratorFactory,
            Function<LocalMaterialData, BlockState> toBlockState
    ) {
        HolderGetter.Provider lookups = LOAD_CONTEXTS.remove(loadTasks);
        Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> registries = new HashMap<>();
        for (Object task : loadTasks) {
            WritableRegistry<?> registry = ((RegistryLoadTaskAccessor) task).otg$getRegistry();
            registries.put(registry.key(), registry);
        }

        if (registries.containsKey(Registries.LEVEL_STEM) || !registries.containsKey(Registries.NOISE_SETTINGS)) {
            return;
        }
        if (lookups == null) {
            throw new IllegalStateException("OTG: no decoding context recorded for the world registry load");
        }
        OTGRegistryHelper.loadOTGPresets(new OTGRegistryHelper.LoadContext(registries, lookups), chunkGeneratorFactory, toBlockState);
    }
}
