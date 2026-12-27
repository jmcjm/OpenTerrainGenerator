package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.dimensions.FixedSpawnPoint;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.MiscOverworldFeatures;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LevelLoadListener;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code FixedSpawnPoint}: a new world gets the spawn point of its preset instead of the one vanilla searches for. */
@Mixin(MinecraftServer.class)
public abstract class InitialSpawnMixin {

    @Inject(method = "setInitialSpawn", at = @At("HEAD"), cancellable = true, require = 1)
    private static void bte$fixedSpawnPoint(ServerLevel level, ServerLevelData levelData, boolean spawnBonusChest, boolean isDebug,
                                            LevelLoadListener levelLoadListener, CallbackInfo ci) {
        LevelData.RespawnData spawn = isDebug ? null : FixedSpawnPoint.forNewWorld(level);
        if (spawn == null) return;

        levelData.setSpawn(spawn);
        if (spawnBonusChest) {
            level.registryAccess().lookupOrThrow(Registries.FEATURE).get(MiscOverworldFeatures.BONUS_CHEST)
                    .ifPresent(chest -> chest.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), spawn.pos()));
        }
        ci.cancel();
    }
}
