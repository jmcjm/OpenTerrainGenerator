package com.pg85.otg.neoforge.mixin;

import com.pg85.otg.neoforge.biome.OTGNeoForgeBiomeProvider;
import com.pg85.otg.neoforge.gen.OTGNeoForgeChunkGenerator;
import com.pg85.otg.shared.materials.SharedMaterialData;
import com.pg85.otg.shared.registry.OTGRegistryHelper;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.RegistryOps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/**
 * Registers OTG presets into the world registries while they load. 26.3 loads every
 * registry of a batch asynchronously and then freezes them all in the completion lambda of
 * the private {@code RegistryDataLoader.load}; OTG runs at the head of that lambda, after
 * vanilla data and tags are in and before the freeze. The lambda is matched by descriptor
 * because javac numbers lambdas by position.
 */
@Mixin(RegistryDataLoader.class)
@SuppressWarnings("unused")
public class RegistryLoaderMixin {
    @Inject(method = "createContext", at = @At("RETURN"))
    private static void otg$rememberLoadContext(
            List<HolderLookup.RegistryLookup<?>> contextRegistries,
            List<RegistryLoadTask<?>> loadTasks,
            CallbackInfoReturnable<RegistryOps.RegistryInfoLookup> cir
    ) {
        OTGRegistryHelper.rememberLoadContext(loadTasks, cir.getReturnValue());
    }

    @Inject(
            method = "name=/^lambda\\$load\\$\\d+$/ desc=/^\\(ZLjava\\/util\\/List;Ljava\\/util\\/Map;Ljava\\/lang\\/Void;\\)Lnet\\/minecraft\\/core\\/RegistryAccess\\$Frozen;$/",
            at = @At("HEAD")
    )
    private static void loadOTGPresets(
            boolean gameTestBootstrap,
            List<RegistryLoadTask<?>> loadTasks,
            Map<?, ?> loadingErrors,
            Void ignored,
            CallbackInfoReturnable<RegistryAccess.Frozen> cir
    ) {
        OTGRegistryHelper.loadOTGPresets(
                loadTasks,
                (presetFolder, noiseRef, biomeReg) ->
                        new OTGNeoForgeChunkGenerator(
                                new OTGNeoForgeBiomeProvider(presetFolder, 0L),
                                noiseRef,
                                biomeReg
                        ),
                mat -> ((SharedMaterialData) mat).getState()
        );
    }
}
