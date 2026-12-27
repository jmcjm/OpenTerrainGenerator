package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EnderDragonFight.class)
public interface DragonFightAccessor {
    @Accessor("exitPortalLocation")
    @Nullable BlockPos bte$getExitPortalLocation();
}
