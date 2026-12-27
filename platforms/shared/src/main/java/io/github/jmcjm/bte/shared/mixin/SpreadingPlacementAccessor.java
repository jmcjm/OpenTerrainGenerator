package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(AbstractSpreadingStructurePlacement.class)
public interface SpreadingPlacementAccessor {
    @Accessor("frequencyReductionMethod")
    AbstractSpreadingStructurePlacement.FrequencyReductionMethod bte$getFrequencyReductionMethod();

    @Accessor("frequency")
    float bte$getFrequency();

    @Accessor("salt")
    int bte$getSalt();

    @Accessor("exclusionZone")
    Optional<AbstractSpreadingStructurePlacement.ExclusionZone> bte$getExclusionZone();
}
