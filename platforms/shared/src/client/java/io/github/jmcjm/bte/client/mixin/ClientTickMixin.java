package io.github.jmcjm.bte.client.mixin;

import io.github.jmcjm.bte.client.colors.ClientBiomeColors;
import io.github.jmcjm.bte.client.preview.PreviewState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class ClientTickMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void bte$tickPreviewState(CallbackInfo ci) {
        PreviewState.tick();
        ClientBiomeColors.dropStale();
    }
}
