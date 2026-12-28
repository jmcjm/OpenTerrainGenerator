package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jmcjm.bte.shared.time.DimensionClocks;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** The clocks of one dimension follow its {@code advance_time}, and only the players who see them hear of a change. */
@Mixin(ServerClockManager.class)
public abstract class ServerClockManagerMixin implements DimensionClocks.Owned {

    /** Null for the clocks of the server, which are those of the overworld. */
    @Unique
    private @Nullable ServerLevel bte$level;

    @Override
    public void bte$setLevel(ServerLevel level) {
        this.bte$level = level;
    }

    @ModifyExpressionValue(method = "tick", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getGlobalGameRules()Lnet/minecraft/world/level/gamerules/GameRules;"))
    private GameRules bte$rulesOfDimension(GameRules rules) {
        return this.bte$level == null ? rules : this.bte$level.getGameRules();
    }

    @WrapOperation(method = "modifyClock", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
    private void bte$sendToDimension(PlayerList players, Packet<?> packet, Operation<Void> original) {
        if (DimensionClocks.areSeparate(players.getServer())) {
            DimensionClocks.send(players.getServer(), (ServerClockManager) (Object) this);
        } else {
            original.call(players, packet);
        }
    }
}
