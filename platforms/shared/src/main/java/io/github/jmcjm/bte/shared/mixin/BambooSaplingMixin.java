package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.gen.SaplingGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BambooSaplingBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The {@code Sapling()} resource for bamboo shoots. */
@Mixin(BambooSaplingBlock.class)
public abstract class BambooSaplingMixin {

    @Inject(method = "growBamboo", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$growSapling(Level level, BlockPos pos, CallbackInfo ci) {
        if (level instanceof ServerLevel serverLevel && SaplingGrowth.grow(serverLevel, pos, level.getBlockState(pos)) != null) {
            ci.cancel();
        }
    }
}
