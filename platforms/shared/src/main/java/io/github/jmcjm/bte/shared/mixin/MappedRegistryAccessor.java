package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(MappedRegistry.class)
public interface MappedRegistryAccessor {

    @Accessor("frozen")
    boolean isFrozen();

    @Accessor("frozen")
    void setFrozen(boolean frozen);

    // Holders only get their values bound when the registry freezes, so reading a value
    // during registry loading has to go through this map.
    @Accessor("byValue")
    Map<Object, Holder.Reference<Object>> bte$getByValue();
}
