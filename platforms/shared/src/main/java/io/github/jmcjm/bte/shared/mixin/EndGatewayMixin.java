package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jmcjm.bte.shared.dimensions.DragonFights;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** {@code CreateDragonFight}: the gateways of a fight outside The End find their exit as they do in The End. */
@Mixin(TheEndGatewayBlockEntity.class)
public abstract class EndGatewayMixin {

    @ModifyExpressionValue(method = "getPortalPosition", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
    private ResourceKey<Level> bte$gatewayOfDragonFight(ResourceKey<Level> dimension, ServerLevel level, BlockPos gatewayPos) {
        return DragonFights.isIn(level) ? Level.END : dimension;
    }
}
