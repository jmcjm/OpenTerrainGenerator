package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jmcjm.bte.shared.time.DimensionClocks;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class ClockTickMixin {

    @Inject(method = "tickChildren", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ServerClockManager;tick()V", shift = At.Shift.AFTER))
    private void bte$tickDimensionClocks(BooleanSupplier haveTime, CallbackInfo ci) {
        DimensionClocks.tick((MinecraftServer) (Object) this);
    }

    /** A changed {@code advance_time}. */
    @WrapOperation(method = "onGameRuleChanged", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
    private void bte$sendDimensionClocks(PlayerList players, Packet<?> packet, Operation<Void> original) {
        if (packet instanceof ClientboundSetTimePacket) {
            players.getPlayers().forEach(DimensionClocks::send);
        } else {
            original.call(players, packet);
        }
    }
}
