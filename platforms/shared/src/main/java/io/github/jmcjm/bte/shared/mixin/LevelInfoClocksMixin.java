package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A player who joins, respawns or changes the dimension gets the time of the dimension with its first packets. */
@Mixin(PlayerList.class)
public abstract class LevelInfoClocksMixin {

    @ModifyExpressionValue(method = "sendLevelInfo", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;clockManager()Lnet/minecraft/world/clock/ServerClockManager;"))
    private ServerClockManager bte$clocksOfDimension(ServerClockManager clocks, ServerPlayer player, ServerLevel level) {
        return level.clockManager();
    }
}
