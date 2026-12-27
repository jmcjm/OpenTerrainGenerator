package io.github.jmcjm.bte.client.mixin;

import io.github.jmcjm.bte.client.colors.ClientBiomeColors;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Biome.class)
public class BiomeGrassColorMixin {

    @Inject(method = "getGrassColor(DD)I", at = @At("RETURN"), cancellable = true)
    private void bte$grassColor(double x, double z, CallbackInfoReturnable<Integer> cir) {
        int vanilla = cir.getReturnValueI();
        int color = ClientBiomeColors.grassColor((Biome) (Object) this, x, z, vanilla);
        if (color != vanilla) {
            cir.setReturnValue(color);
        }
    }
}
