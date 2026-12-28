package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ServerClockManager.ServerClockInstance.class)
public interface ServerClockInstanceAccessor {
    @Accessor("timeMarkers")
    Map<ResourceKey<ClockTimeMarker>, ClockTimeMarker> bte$getTimeMarkers();
}
