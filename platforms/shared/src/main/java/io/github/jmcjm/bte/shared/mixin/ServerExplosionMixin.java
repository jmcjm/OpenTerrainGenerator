package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.rules.DimensionRulesManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** {@code ExplosionsCanBreakBlocks}: without positions an explosion breaks nothing and starts no fire. */
@Mixin(ServerExplosion.class)
public abstract class ServerExplosionMixin {

    @Shadow
    @Final
    private ServerLevel level;

    @Shadow
    @Final
    private Explosion.BlockInteraction blockInteraction;

    @Inject(method = "calculateExplodedPositions", at = @At("HEAD"), cancellable = true)
    private void bte$spareBlocks(CallbackInfoReturnable<List<BlockPos>> cir) {
        // A wind charge breaks nothing; it only pushes buttons and opens doors.
        if (blockInteraction != Explosion.BlockInteraction.TRIGGER_BLOCK && !DimensionRulesManager.canExplosionsBreak(level)) {
            cir.setReturnValue(new ArrayList<>());
        }
    }
}
