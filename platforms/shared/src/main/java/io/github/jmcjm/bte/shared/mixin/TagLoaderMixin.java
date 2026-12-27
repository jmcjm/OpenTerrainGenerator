package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.tags.BiomeTagDefinitions;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagLoader;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/**
 * Keeps the unflattened biome tag files. The registry only holds the flattened tags, which no
 * longer say that {@code #mvs:is_overworld} includes {@code #minecraft:is_overworld}.
 */
@Mixin(TagLoader.class)
public class TagLoaderMixin {
    @Shadow @Final private String directory;

    @Inject(method = "load", at = @At("RETURN"))
    private void bte$keepBiomeTagFiles(ResourceManager resourceManager,
                                       CallbackInfoReturnable<Map<Identifier, List<TagLoader.EntryWithSource>>> cir) {
        BiomeTagDefinitions.capture(this.directory, cir.getReturnValue());
    }
}
