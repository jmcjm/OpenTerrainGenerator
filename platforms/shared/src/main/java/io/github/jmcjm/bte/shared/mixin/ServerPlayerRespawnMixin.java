package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.dimensions.DimensionRespawn;
import io.github.jmcjm.bte.shared.dimensions.FixedSpawnPoint;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerRespawnMixin {

    @Inject(method = "findRespawnPositionAndUseSpawnBlock", at = @At("HEAD"), cancellable = true)
    private void bte$respawnInBTEDimension(boolean isKeepingAllPlayerData,
            TeleportTransition.PostTeleportTransition postTransition,
            CallbackInfoReturnable<TeleportTransition> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;

        // A living player comes here through the exit portal of a dragon fight, and that one leaves the dimension.
        if (!self.isDeadOrDying()) return;

        // Only override if player has no explicit respawn point (no bed/anchor)
        if (self.getRespawnConfig() != null) return;

        ServerLevel currentLevel = self.level();
        if (!DimensionRespawn.staysIn(currentLevel)) return;

        // 26.3 TeleportTransition.missingRespawnBlock() always targets the server's respawn
        // dimension, so build the same transition for the current level by hand.
        LevelData.RespawnData respawnData = FixedSpawnPoint.arrivalPoint(currentLevel);
        Vec3 pos = Vec3.atBottomCenterOf(self.adjustSpawnLocation(currentLevel, respawnData.pos()));
        cir.setReturnValue(new TeleportTransition(currentLevel, pos, Vec3.ZERO, respawnData.yaw(), respawnData.pitch(),
                true, false, Set.of(), postTransition));
    }
}
