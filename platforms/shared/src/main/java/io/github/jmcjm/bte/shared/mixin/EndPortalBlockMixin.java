package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jmcjm.bte.shared.dimensions.DragonFights;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EndPortalBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** {@code CreateDragonFight}: the exit portal of a fight outside The End leads to the spawn point, not to The End. */
@Mixin(EndPortalBlock.class)
public abstract class EndPortalBlockMixin {

    @ModifyExpressionValue(method = "getPortalDestination", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<Level> bte$exitFromDragonFight(ResourceKey<Level> dimension, ServerLevel level, Entity entity, BlockPos portalPos) {
        return DragonFights.isExit(level, portalPos) ? Level.END : dimension;
    }
}
