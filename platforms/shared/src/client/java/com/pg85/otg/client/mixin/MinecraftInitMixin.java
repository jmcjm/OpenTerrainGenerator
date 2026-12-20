package com.pg85.otg.client.mixin;

import com.pg85.otg.client.colors.ClientBiomeColors;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The one client start hook both loaders share; NeoForge's main code cannot see the shared client classes.
@Mixin(Minecraft.class)
public class MinecraftInitMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void otg$installBiomeColors(CallbackInfo ci) {
        ClientBiomeColors.install();
    }
}
