package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.RegistryLoadTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the registry a 26.3 {@link RegistryLoadTask} fills, so BTE can register its
 * presets into the world-registry layer after vanilla data is loaded and before it freezes.
 */
@Mixin(RegistryLoadTask.class)
public interface RegistryLoadTaskAccessor {

    @Accessor("registry")
    WritableRegistry<?> bte$getRegistry();
}
