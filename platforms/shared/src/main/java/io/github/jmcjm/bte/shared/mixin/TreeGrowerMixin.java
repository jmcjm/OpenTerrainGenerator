package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.gen.SaplingGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The {@code Sapling()} resource for saplings. */
@Mixin(TreeGrower.class)
public abstract class TreeGrowerMixin {

    @Inject(method = "growTree", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$growSapling(ServerLevel level, ChunkGenerator generator, BlockPos pos, BlockState state, RandomSource random, CallbackInfoReturnable<Boolean> ci) {
        Boolean grown = SaplingGrowth.grow(level, pos, state);
        if (grown != null) {
            ci.setReturnValue(grown);
        }
    }
}
