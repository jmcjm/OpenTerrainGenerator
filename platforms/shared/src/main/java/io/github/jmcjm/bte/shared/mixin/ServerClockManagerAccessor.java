package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ServerClockManager.class)
public interface ServerClockManagerAccessor {
    @Accessor("clocks")
    Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance> bte$getClocks();
}
