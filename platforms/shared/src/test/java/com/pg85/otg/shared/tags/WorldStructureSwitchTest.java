package com.pg85.otg.shared.tags;

import com.mojang.serialization.Lifecycle;
import com.pg85.otg.config.io.RawSettingValue;
import com.pg85.otg.config.io.RawSettingValue.ValueType;
import com.pg85.otg.config.io.SimpleSettingsMap;
import com.pg85.otg.config.settings.biome.BiomeStructureTagConfig;
import com.pg85.otg.config.settings.preset.StructureSettings;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldStructureSwitchTest {

    private static final TagKey<Biome> FORTRESS = tag("nether_fortress");
    private static final TagKey<Biome> STRONGHOLD = tag("stronghold");
    private static final TagKey<Biome> MINESHAFT = tag("mineshaft");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @AfterEach
    void clearLoaderState() {
        SharedDimensionPresetBiomeLoader.getStructureTagConfigs().clear();
        SharedDimensionPresetBiomeLoader.getVanillaBiomeIds().clear();
        SharedDimensionPresetBiomeLoader.getWorldStructureSettings().clear();
    }

    // Biome Bundle sets NetherFortressesEnabled: false in WorldConfig.ini, but Extreme Hills Edge.bc
    // (and seven other biomes) set it true. The world switch was never consulted, so fortresses
    // generated in the overworld. As in OTG 1.12, a world switch set to false keeps every biome of
    // that dimension out of the structure tag, both the biome's own tags and the ones it inherits
    // from its VanillaBiome counterpart.
    @Test
    void worldSwitchOffKeepsBiomesOutOfTheStructureTag() {
        MappedRegistry<Biome> biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        Holder.Reference<Biome> plains = register(biomes, Identifier.withDefaultNamespace("plains"));
        Holder.Reference<Biome> hillsEdge = register(biomes, Identifier.fromNamespaceAndPath("biome_bundle", "extreme_hills_edge"));
        Holder.Reference<Biome> meadow = register(biomes, Identifier.fromNamespaceAndPath("biome_bundle", "meadow"));
        biomes.bindTags(Map.of(STRONGHOLD, List.of(plains)));
        biomes.freeze();

        StructureSettings world = StructureSettings.getStructureSettings(settings(
                "NetherFortressesEnabled: false", "StrongholdsEnabled: false"));
        SharedDimensionPresetBiomeLoader.getStructureTagConfigs().put(hillsEdge.key(),
                BiomeStructureTagConfig.builder().netherFortress(true).mineshaft(true).build());
        SharedDimensionPresetBiomeLoader.getWorldStructureSettings().put(hillsEdge.key(), world);
        SharedDimensionPresetBiomeLoader.getVanillaBiomeIds().put(meadow.key(), "minecraft:plains");
        SharedDimensionPresetBiomeLoader.getWorldStructureSettings().put(meadow.key(), world);

        OTGTagBinder.bindBiomeTags(biomes);

        assertFalse(hillsEdge.is(FORTRESS), "world switch off, biome switch on: no fortress tag");
        assertFalse(meadow.is(STRONGHOLD), "world switch off: no stronghold tag inherited from plains");
        assertTrue(hillsEdge.is(MINESHAFT), "world switch on: the biome's own tag stays");
        assertTrue(plains.is(STRONGHOLD), "vanilla biomes are left alone");
    }

    private static TagKey<Biome> tag(String structure) {
        return TagKey.create(Registries.BIOME, Identifier.withDefaultNamespace("has_structure/" + structure));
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

    private static SimpleSettingsMap settings(String... lines) {
        SimpleSettingsMap map = new SimpleSettingsMap("WorldConfig", Path.of("WorldConfig.ini"));
        for (String line : lines) {
            map.addRawSetting(RawSettingValue.create(ValueType.PLAIN_SETTING, line));
        }
        return map;
    }
}
