package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.gamerules.GameRuleManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Since 26.1 Level has no getGameRules(); ServerLevel.getGameRules() returns the server-wide rules.
// Level-scoped rule reads, /gamerule and MinecraftServer.getGlobalGameRules() (overworld) go through it.
@Mixin(ServerLevel.class)
public abstract class LevelGameRulesMixin {

    @Inject(method = "getGameRules", at = @At("HEAD"), cancellable = true)
    private void bte$getGameRules(CallbackInfoReturnable<GameRules> cir) {
        GameRules custom = GameRuleManager.getGameRules(((ServerLevel) (Object) this).dimension());
        if (custom != null) {
            cir.setReturnValue(custom);
        }
    }
}
