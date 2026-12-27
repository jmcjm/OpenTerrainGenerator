package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Tells the dimension manager when the server iterates over its levels, see {@link DimensionManager#areLevelsTicking}. */
@Mixin(MinecraftServer.class)
public class LevelsTickMixin {

    @Inject(method = "tickChildren", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getAllLevels()Ljava/lang/Iterable;"))
    private void bte$beforeLevelsTick(BooleanSupplier haveTime, CallbackInfo ci) {
        DimensionManager manager = BTECommandRegistrar.getDimensionManager();
        if (manager != null) manager.beforeLevelsTick();
    }

    @Inject(method = "tickChildren", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickConnection()V"))
    private void bte$afterLevelsTick(BooleanSupplier haveTime, CallbackInfo ci) {
        DimensionManager manager = BTECommandRegistrar.getDimensionManager();
        if (manager != null) manager.afterLevelsTick();
    }
}
