package com.pg85.otg.shared.mixin;

import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.dimensions.DimensionManager;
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
    private void otg$beforeLevelsTick(BooleanSupplier haveTime, CallbackInfo ci) {
        DimensionManager manager = OTGCommandRegistrar.getDimensionManager();
        if (manager != null) manager.beforeLevelsTick();
    }

    @Inject(method = "tickChildren", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;tickConnection()V"))
    private void otg$afterLevelsTick(BooleanSupplier haveTime, CallbackInfo ci) {
        DimensionManager manager = OTGCommandRegistrar.getDimensionManager();
        if (manager != null) manager.afterLevelsTick();
    }
}
