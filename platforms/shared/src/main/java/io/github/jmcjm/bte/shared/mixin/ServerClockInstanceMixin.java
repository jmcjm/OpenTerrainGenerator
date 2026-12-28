package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jmcjm.bte.shared.time.DimensionClocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Tells the client whether the time of the dimension stands still. */
@Mixin(ServerClockManager.ServerClockInstance.class)
public abstract class ServerClockInstanceMixin implements DimensionClocks.Owned {

    /** Null for a clock of the overworld. */
    @Unique
    private @Nullable ServerLevel bte$level;

    @Override
    public void bte$setLevel(ServerLevel level) {
        this.bte$level = level;
    }

    @ModifyExpressionValue(method = "packNetworkState", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getGlobalGameRules()Lnet/minecraft/world/level/gamerules/GameRules;"))
    private GameRules bte$rulesOfDimension(GameRules rules) {
        return this.bte$level == null ? rules : this.bte$level.getGameRules();
    }
}
