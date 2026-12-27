package io.github.jmcjm.bte.client.mixin;

import io.github.jmcjm.bte.client.colors.ClientBiomeColors;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// FOLIAGE_COLOR_RESOLVER is this lambda; Biome.getFoliageColor() itself has no position to follow the noise.
// A synthetic name can move with a loader patch or point release: then leaves keep vanilla's colour, the game starts.
@Mixin(BiomeColors.class)
public class BiomeColorsFoliageMixin {

    @Inject(method = "lambda$static$0(Lnet/minecraft/world/level/biome/Biome;DD)I", at = @At("RETURN"), cancellable = true, require = 0)
    private static void bte$foliageColor(Biome biome, double x, double z, CallbackInfoReturnable<Integer> cir) {
        int vanilla = cir.getReturnValueI();
        int color = ClientBiomeColors.foliageColor(biome, x, z, vanilla);
        if (color != vanilla) {
            cir.setReturnValue(color);
        }
    }
}
