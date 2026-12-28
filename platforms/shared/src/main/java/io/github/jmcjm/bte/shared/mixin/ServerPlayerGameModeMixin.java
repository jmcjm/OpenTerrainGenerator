package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.rules.DimensionRulesManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** {@code PlayersCanBreakBlocks}. The caller sends the block back to the player. */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    protected ServerLevel level;

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void bte$keepBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!DimensionRulesManager.canPlayersBreak(level)) {
            cir.setReturnValue(false);
        }
    }
}
