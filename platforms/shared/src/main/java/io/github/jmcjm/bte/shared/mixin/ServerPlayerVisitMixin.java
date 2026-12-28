package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.platform.VisitingPlayer;
import io.github.jmcjm.bte.shared.rules.PlayerVisits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the dimension that was handled last in the save of the player, next to the inventory. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerVisitMixin implements VisitingPlayer {

    @Unique
    private static final String BTE$KEY = "bte_visited_dimension";

    @Unique
    private @Nullable String bte$visitedDimension;

    @Override
    public @Nullable String bte$visitedDimension() {
        return bte$visitedDimension;
    }

    @Override
    public void bte$setVisitedDimension(String dimension) {
        bte$visitedDimension = dimension;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void bte$save(ValueOutput output, CallbackInfo ci) {
        if (bte$visitedDimension != null) {
            output.putString(BTE$KEY, bte$visitedDimension);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void bte$read(ValueInput input, CallbackInfo ci) {
        bte$visitedDimension = input.getString(BTE$KEY).orElse(null);
    }

    @Inject(method = "setGameMode", at = @At("TAIL"))
    private void bte$changedGameMode(GameType mode, CallbackInfoReturnable<Boolean> cir) {
        PlayerVisits.changedGameMode((ServerPlayer) (Object) this);
    }

    @Inject(method = "restoreFrom(Lnet/minecraft/server/level/ServerPlayer;Z)V", at = @At("TAIL"))
    private void bte$copy(ServerPlayer oldPlayer, boolean keepEverything, CallbackInfo ci) {
        bte$visitedDimension = ((VisitingPlayer) oldPlayer).bte$visitedDimension();
    }
}
