package com.pg85.otg.shared.mixin;

import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(AbstractSpreadingStructurePlacement.class)
public interface SpreadingPlacementAccessor {
    @Accessor("frequencyReductionMethod")
    AbstractSpreadingStructurePlacement.FrequencyReductionMethod otg$getFrequencyReductionMethod();

    @Accessor("frequency")
    float otg$getFrequency();

    @Accessor("salt")
    int otg$getSalt();

    @Accessor("exclusionZone")
    Optional<AbstractSpreadingStructurePlacement.ExclusionZone> otg$getExclusionZone();
}
