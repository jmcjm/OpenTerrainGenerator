package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.tags.BTETagBinder;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.ReloadableServerResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Binds BTE's world preset and biome tags. 26.3 removed {@code updateRegistryTags()};
 * {@code updateComponentsAndStaticRegistryTags()} is its replacement and runs both at world
 * load (WorldLoader) and after every datapack reload, after the reloaded tags are applied.
 */
@Mixin(ReloadableServerResources.class)
public class WorldPresetTagsMixin {
    @Inject(method = "updateComponentsAndStaticRegistryTags()V", at = @At("RETURN"))
    private void addOurOwnTags(CallbackInfo ci) {
        ReloadableServerResources self = (ReloadableServerResources) (Object) this;
        // fullRegistries() wraps the composite registry access of all layers, worldgen included
        HolderLookup.Provider registries = self.fullRegistries().lookup();
        if (!(registries instanceof RegistryAccess registryAccess)) {
            BTELog.error("Cannot bind OTG tags: unexpected registry provider {}", registries.getClass().getName());
            return;
        }
        BTETagBinder.bindTags(registryAccess);
    }
}
