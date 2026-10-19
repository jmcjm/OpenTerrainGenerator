package com.pg85.otg.shared.mixin;

import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.shared.portals.WorldPresetPortalResolver;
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
    private void otg$respawnInOTGDimension(boolean isKeepingAllPlayerData,
            TeleportTransition.PostTeleportTransition postTransition,
            CallbackInfoReturnable<TeleportTransition> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;

        // Only override if player has no explicit respawn point (no bed/anchor)
        if (self.getRespawnConfig() != null) return;

        ServerLevel currentLevel = self.level();
        if (!(currentLevel.getChunkSource().getGenerator() instanceof SharedOTGChunkGenerator gen)) return;

        // Only override if YAML explicitly enables RespawnInDimension for this dimension
        WorldPresetConfig activeWorldPreset = WorldPresetPortalResolver.getActiveWorldPreset();
        if (activeWorldPreset == null) return; // no YAML = vanilla behavior

        String presetFolder = gen.getPreset() != null ? gen.getPreset().getFolderName() : null;
        WorldPresetConfig.OTGDimension dimEntry = WorldPresetPortalResolver.findDimensionEntry(activeWorldPreset, presetFolder);
        if (dimEntry == null || !Boolean.TRUE.equals(dimEntry.RespawnInDimension)) return; // must be explicitly true

        // Respawn in the same OTG dimension at its spawn point
        // 26.3 TeleportTransition.missingRespawnBlock() always targets the server's respawn
        // dimension, so build the same transition for the current level by hand.
        LevelData.RespawnData respawnData = currentLevel.getRespawnData();
        Vec3 pos = Vec3.atBottomCenterOf(self.adjustSpawnLocation(currentLevel, respawnData.pos()));
        cir.setReturnValue(new TeleportTransition(currentLevel, pos, Vec3.ZERO, respawnData.yaw(), respawnData.pitch(),
                true, false, Set.of(), postTransition));
    }
}
