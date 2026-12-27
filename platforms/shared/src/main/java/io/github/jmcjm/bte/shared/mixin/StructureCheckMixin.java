package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.distanthorizons.SamplingThread;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A level has no structures for a {@link SamplingThread}, which would otherwise wait for the region files and write to maps of the server thread. */
@Mixin(StructureCheck.class)
public abstract class StructureCheckMixin {
    @Inject(method = "checkStart", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noStructureForSamples(ChunkPos pos, Structure structure, StructurePlacement placement, boolean requireUnreferenced,
            CallbackInfoReturnable<StructureCheckResult> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(StructureCheckResult.START_NOT_PRESENT);
        }
    }

    @Inject(method = "incrementReference", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noReferenceFromSamples(ChunkPos pos, Structure structure, CallbackInfo ci) {
        if (SamplingThread.isCurrent()) {
            ci.cancel();
        }
    }
}
