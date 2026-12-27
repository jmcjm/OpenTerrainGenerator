package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.jmcjm.bte.shared.dimensions.OtgWorldCheck;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.server.Main;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(Main.class)
public class DedicatedServerMainMixin {

    // Before the game upgrades the files of an older world.
    @Inject(method = "main", cancellable = true, require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;hasWorldData()Z"))
    private static void bte$refuseOtgWorld(String[] args, CallbackInfo ci, @Local LevelStorageSource.LevelStorageAccess access) {
        List<String> dimensions = OtgWorldCheck.otgDimensions(access.getLevelPath(LevelResource.ROOT));
        if (!dimensions.isEmpty()) {
            BTELog.error("The world '{}' was made with OpenTerrainGenerator (OTG), and BetterTerrainEngine cannot open it. Dimensions of OTG: {}. "
                            + "The server stops, and nothing in the world was changed. Go on with OTG, or read how to start a new world with BTE: {}",
                    access.getLevelId(), String.join(", ", dimensions), OtgWorldCheck.GUIDE);
            access.safeClose();
            ci.cancel();
        }
    }
}
