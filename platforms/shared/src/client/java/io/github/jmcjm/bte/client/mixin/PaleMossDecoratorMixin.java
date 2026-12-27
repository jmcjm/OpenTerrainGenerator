package io.github.jmcjm.bte.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.jmcjm.bte.client.preview.biome.PreviewLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.treedecorators.PaleMossDecorator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Pale oaks take the generator for the moss below them from the server level, which a biome preview does not have.
 * Not required: where another mod replaces the method, the preview only lacks these trees.
 */
@Mixin(PaleMossDecorator.class)
public class PaleMossDecoratorMixin {

    @WrapOperation(method = "place", require = 0, at = @At(value = "INVOKE", target = "Ljava/util/Optional;ifPresent(Ljava/util/function/Consumer;)V"))
    private void bte$placeMossInPreview(Optional<Holder.Reference<Feature>> moss, Consumer<?> placeInWorld, Operation<Void> original,
                                        @Local WorldGenLevel level, @Local RandomSource random, @Local BlockPos trunk) {
        if (level instanceof PreviewLevel preview) {
            moss.ifPresent(patch -> patch.value().place(preview, preview.generator(), random, trunk.above()));
        } else {
            original.call(moss, placeInWorld);
        }
    }
}
