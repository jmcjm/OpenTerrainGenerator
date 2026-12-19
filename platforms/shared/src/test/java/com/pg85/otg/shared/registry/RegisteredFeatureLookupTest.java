package com.pg85.otg.shared.registry;

import com.mojang.serialization.Lifecycle;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegisteredFeatureLookupTest {

    // A PlacedFeature instance needs the built-in registries.
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // Biome Bundle's LushCaves.bc names minecraft:cave_vine, a configured feature that is no placed feature.
    // Looking it up must not leave an unbound reference behind: the registry freeze would reject it and
    // abort world loading ("Unbound values in registry ... placed_feature").
    @Test
    void onlyRegisteredPlacedFeaturesAreFoundAndTheRegistryStillFreezes() {
        MappedRegistry<PlacedFeature> placedFeatures = new MappedRegistry<>(Registries.PLACED_FEATURE, Lifecycle.stable());
        MappedRegistry<WorldCarver> carvers = new MappedRegistry<>(Registries.CARVER, Lifecycle.stable());

        ResourceKey<PlacedFeature> caveVines = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace("cave_vines"));
        Holder.Reference<PlacedFeature> registered = placedFeatures.register(caveVines,
                new PlacedFeature(Holder.direct(null), List.of()), RegistrationInfo.BUILT_IN);

        OTGRegistryHelper.useRegisteredFeatureLookups(placedFeatures, carvers);

        // A registered feature is still found, as the registry's own holder.
        assertSame(registered, SharedDimensionPresetBiomeLoader.PLACED_FEATURE_HOLDER.get(caveVines).orElseThrow());

        ResourceKey<PlacedFeature> caveVine = ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace("cave_vine"));
        assertTrue(SharedDimensionPresetBiomeLoader.PLACED_FEATURE_HOLDER.get(caveVine).isEmpty());
        ResourceKey<WorldCarver> missingCarver = ResourceKey.create(Registries.CARVER, Identifier.withDefaultNamespace("no_such_carver"));
        assertTrue(SharedDimensionPresetBiomeLoader.CONFIGURED_CARVER_HOLDER.get(missingCarver).isEmpty());
        assertDoesNotThrow(placedFeatures::freeze);
        assertDoesNotThrow(carvers::freeze);
    }
}
