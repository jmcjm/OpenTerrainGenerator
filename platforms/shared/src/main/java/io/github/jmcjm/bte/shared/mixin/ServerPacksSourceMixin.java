package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every way to open a world, on a server and in singleplayer, comes through here before the datapacks are read. */
@Mixin(ServerPacksSource.class)
public class ServerPacksSourceMixin {

    @Inject(
            method = "createPackRepository(Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;)Lnet/minecraft/server/packs/repository/PackRepository;",
            at = @At("HEAD")
    )
    private static void bte$repairDimensionFiles(LevelStorageSource.LevelStorageAccess world, CallbackInfoReturnable<PackRepository> cir) {
        DimensionManager.repairDimensionFiles(world.getLevelPath(LevelResource.ROOT), world.getLevelPath(LevelResource.DATAPACK_DIR));
    }
}
