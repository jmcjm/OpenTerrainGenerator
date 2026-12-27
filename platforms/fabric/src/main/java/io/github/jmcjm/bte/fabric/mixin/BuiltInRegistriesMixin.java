package io.github.jmcjm.bte.fabric.mixin;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.fabric.biome.BTEFabricBiomeProvider;
import io.github.jmcjm.bte.fabric.gen.BTEFabricChunkGenerator;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BuiltInRegistries.class)
public class BuiltInRegistriesMixin {
    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void registerGeneratorAndBiomeSource(CallbackInfo ci) {
        Registry.register(BuiltInRegistries.BIOME_SOURCE, Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, Constants.MOD_ID_SHORT), BTEFabricBiomeProvider.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, Constants.MOD_ID_SHORT), BTEFabricChunkGenerator.CODEC);
    }
}
