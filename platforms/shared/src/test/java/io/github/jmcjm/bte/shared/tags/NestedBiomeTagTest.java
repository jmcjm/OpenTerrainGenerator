package io.github.jmcjm.bte.shared.tags;

import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.config.settings.biome.BiomeStructureTagConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeTagSettings;
import io.github.jmcjm.bte.constants.settings.BiomeType;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NestedBiomeTagTest {

    private static final Identifier MINESHAFT = Identifier.withDefaultNamespace("has_structure/mineshaft");
    private static final Identifier MOD_TAG = Identifier.fromNamespaceAndPath("mvs", "has_mineshaft");
    private static final Identifier OUTER_TAG = Identifier.fromNamespaceAndPath("mvs", "underground");
    private static final Identifier STRONGHOLD = Identifier.withDefaultNamespace("has_structure/stronghold");
    private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("is_overworld");
    private static final Identifier UNRELATED_TAG = Identifier.fromNamespaceAndPath("mvs", "plains_only");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void clearLoaderState() {
        SharedDimensionPresetBiomeLoader.getStructureTagConfigs().clear();
        SharedDimensionPresetBiomeLoader.getBiomeTagConfigs().clear();
        BiomeTagDefinitions.capture(BiomeTagDefinitions.directory(), Map.of());
    }

    // The tag loader flattens #mvs:has_mineshaft into a plain list before BTE adds its biomes to
    // #minecraft:has_structure/mineshaft, so without the tag files the BTE biome never reaches it.
    @Test
    void bteBiomeReachesEveryTagThatIncludesItsTag() {
        MappedRegistry<Biome> biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        Holder.Reference<Biome> plains = register(biomes, Identifier.withDefaultNamespace("plains"));
        Holder.Reference<Biome> meadow = register(biomes, Identifier.fromNamespaceAndPath("biome_bundle", "meadow"));
        biomes.bindTags(Map.of(
                key(MINESHAFT), List.of(plains),
                key(MOD_TAG), List.of(plains),
                key(OUTER_TAG), List.of(plains),
                key(UNRELATED_TAG), List.of(plains),
                key(OVERWORLD), List.of(plains),
                key(STRONGHOLD), List.of(plains)));
        biomes.freeze();

        BiomeTagDefinitions.capture(BiomeTagDefinitions.directory(), Map.of(
                MINESHAFT, List.of(entry(TagEntry.element(plains.key().identifier()))),
                MOD_TAG, List.of(entry(TagEntry.tag(MINESHAFT))),
                OUTER_TAG, List.of(entry(TagEntry.optionalTag(MOD_TAG))),
                UNRELATED_TAG, List.of(entry(TagEntry.element(plains.key().identifier()))),
                OVERWORLD, List.of(entry(TagEntry.element(plains.key().identifier()))),
                STRONGHOLD, List.of(entry(TagEntry.tag(OVERWORLD)))));
        SharedDimensionPresetBiomeLoader.getStructureTagConfigs().put(meadow.key(),
                BiomeStructureTagConfig.builder().mineshaft(true).build());
        SharedDimensionPresetBiomeLoader.getBiomeTagConfigs().put(meadow.key(),
                BiomeTagSettings.builder().biomeType(BiomeType.OVERWORLD).biomeTags(List.of()).build());

        BTETagBinder.bindBiomeTags(biomes);

        assertTrue(meadow.is(key(MINESHAFT)), "the tag BTE injects into");
        assertTrue(meadow.is(key(MOD_TAG)), "a mod tag that lists #minecraft:has_structure/mineshaft");
        assertTrue(meadow.is(key(OUTER_TAG)), "a tag two includes up, through an optional reference");
        assertFalse(meadow.is(key(UNRELATED_TAG)), "a tag that does not include it");
        // Vanilla's has_structure/stronghold is #minecraft:is_overworld, but BTE's own structure switches decide it.
        assertTrue(meadow.is(key(OVERWORLD)), "BTE puts the overworld biome in #minecraft:is_overworld");
        assertFalse(meadow.is(key(STRONGHOLD)), "stronghold off for the biome keeps it out of has_structure/stronghold");
        assertTrue(plains.is(key(MOD_TAG)), "vanilla members stay");
    }

    private static TagKey<Biome> key(Identifier id) {
        return TagKey.create(Registries.BIOME, id);
    }

    private static TagLoader.EntryWithSource entry(TagEntry entry) {
        return new TagLoader.EntryWithSource(entry, "test");
    }

    private static Holder.Reference<Biome> register(MappedRegistry<Biome> registry, Identifier id) {
        Biome biome = new Biome.BiomeBuilder()
                .hasPrecipitation(false).temperature(0.5f).downfall(0.5f)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
        return registry.register(ResourceKey.create(Registries.BIOME, id), biome, RegistrationInfo.BUILT_IN);
    }
}
