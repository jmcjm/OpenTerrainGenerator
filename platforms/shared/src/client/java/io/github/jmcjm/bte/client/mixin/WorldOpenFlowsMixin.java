package io.github.jmcjm.bte.client.mixin;

import io.github.jmcjm.bte.shared.dimensions.OtgWorldCheck;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.URI;
import java.util.List;

@Mixin(WorldOpenFlows.class)
public class WorldOpenFlowsMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "openWorldLoadLevelData", at = @At("HEAD"), cancellable = true)
    private void bte$refuseOtgWorld(LevelStorageSource.LevelStorageAccess worldAccess, Runnable onCancel, CallbackInfo ci) {
        List<String> dimensions = OtgWorldCheck.otgDimensions(worldAccess.getLevelPath(LevelResource.ROOT));
        if (!dimensions.isEmpty()) {
            BTELog.warn("The world '{}' was made with OpenTerrainGenerator and was not opened. Dimensions of OTG: {}",
                    worldAccess.getLevelId(), String.join(", ", dimensions));
            worldAccess.safeClose();
            minecraft.gui.setScreen(new NoticeWithLinkScreen(Component.translatable("bte.otg_world.title"),
                    Component.translatable("bte.otg_world.message"), URI.create(OtgWorldCheck.GUIDE), onCancel));
            ci.cancel();
        }
    }
}
