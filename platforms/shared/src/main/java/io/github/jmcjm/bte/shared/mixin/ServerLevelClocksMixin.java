package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.jmcjm.bte.shared.gamerules.GameRuleManager;
import io.github.jmcjm.bte.shared.time.DimensionClocks;
import io.github.jmcjm.bte.shared.time.OwnTimeRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every dimension has its own time, see {@link DimensionClocks}. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelClocksMixin implements DimensionClocks.Owner {

    @Unique
    private @Nullable ServerClockManager bte$clocks;

    @Unique
    private boolean bte$hasNewClocks;

    /** Null until the first question. */
    @Unique
    private @Nullable Boolean bte$hasOwnTime;

    @Unique
    private @Nullable OwnTimeRules bte$ownTimeRules;

    // The constructor of the level is the first to ask, for the samplers of sky and mob behaviour.
    @Inject(method = "clockManager()Lnet/minecraft/world/clock/ServerClockManager;", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$clocksOfDimension(CallbackInfoReturnable<ServerClockManager> cir) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (this.bte$hasOwnTime == null) {
            this.bte$hasOwnTime = DimensionClocks.hasOwnTime(level);
            if (this.bte$hasOwnTime) bte$open(level);
        }
        if (this.bte$clocks != null) {
            cir.setReturnValue(this.bte$clocks);
        }
    }

    @Unique
    private ServerClockManager bte$open(ServerLevel level) {
        this.bte$hasNewClocks = level.getDataStorage().get(ServerClockManager.TYPE) == null;
        return this.bte$clocks = DimensionClocks.open(level);
    }

    @Override
    public boolean bte$hasNewClocks() {
        return this.bte$hasNewClocks;
    }

    /** Sleep. NeoForge hands the clock manager to its event at the same place. */
    @ModifyExpressionValue(method = "tick", require = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;clockManager()Lnet/minecraft/world/clock/ServerClockManager;"))
    private ServerClockManager bte$sleepHere(ServerClockManager clocks) {
        return ((ServerLevel) (Object) this).clockManager();
    }

    /** {@link LevelGameRulesMixin} answers for dimensions with rules from BTE. */
    @ModifyReturnValue(method = "getGameRules", at = @At("RETURN"), require = 1)
    private GameRules bte$ownTimeRule(GameRules rules) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (this.bte$clocks == null || GameRuleManager.hasCustomRules(level.dimension())) {
            return rules;
        }
        if (this.bte$ownTimeRules == null) {
            this.bte$ownTimeRules = new OwnTimeRules(rules, level);
        }
        return this.bte$ownTimeRules;
    }

    @Override
    @SuppressWarnings("deprecation")
    public ServerClockManager bte$ownClocks() {
        ServerLevel level = (ServerLevel) (Object) this;
        ServerClockManager clocks = level.clockManager();
        if (level.dimension() != ServerLevel.OVERWORLD && this.bte$clocks == null) {
            clocks = bte$open(level);
            // The samplers keep the clock manager they were built with.
            level.setEnvironmentAttributes(EnvironmentAttributeSystem.builder().addDefaultLayers(level).build());
        }
        return clocks;
    }
}
