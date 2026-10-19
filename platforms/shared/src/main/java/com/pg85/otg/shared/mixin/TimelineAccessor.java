package com.pg85.otg.shared.mixin;

import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.timeline.AttributeTrack;
import net.minecraft.world.timeline.Timeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/**
 * Exposes a {@link Timeline}'s attribute tracks. OTG samples the vanilla day timeline at a
 * preset's FixedTime to build a frozen timeline (see OTGRegistryHelper).
 */
@Mixin(Timeline.class)
public interface TimelineAccessor {

    @Accessor("tracks")
    Map<EnvironmentAttribute<?>, AttributeTrack<?, ?>> otg$getTracks();
}
