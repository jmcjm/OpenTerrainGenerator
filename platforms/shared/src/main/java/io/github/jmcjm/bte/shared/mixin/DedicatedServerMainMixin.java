package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.jmcjm.bte.shared.dimensions.OtgWorldCheck;
import net.minecraft.server.Main;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Main.class)
public class DedicatedServerMainMixin {

    // Before the game upgrades the files of an older world.
    @Inject(method = "main", cancellable = true, require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;hasWorldData()Z"))
    private static void bte$refuseOtgWorld(String[] args, CallbackInfo ci, @Local LevelStorageSource.LevelStorageAccess access) {
        if (OtgWorldCheck.refuses(access.getLevelPath(LevelResource.ROOT), access.getLevelId())) {
            access.safeClose();
            ci.cancel();
        }
    }
}
