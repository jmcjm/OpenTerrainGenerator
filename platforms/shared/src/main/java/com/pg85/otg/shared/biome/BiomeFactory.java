package com.pg85.otg.shared.biome;

import com.pg85.otg.config.ConfigFunction;
import com.pg85.otg.config.biome.BiomeConfig;
import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.config.settings.biome.BiomeVisualSettings;
import com.pg85.otg.config.settings.preset.DimensionPresetSettings;
import com.pg85.otg.gen.resource.RegistryResource;
import com.pg85.otg.shared.gen.LegacyFeatureIds;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.biome.WeightedMobSpawnGroup;
import com.pg85.otg.util.logging.LogCategory;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.attribute.AmbientAdditionsSettings;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.AmbientSounds;
import net.minecraft.world.attribute.BackgroundMusic;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.*;

import static com.pg85.otg.util.logging.LogCategory.CONFIGS;

/**
 * Constructs MC Biome objects from OTG BiomeConfig.
 * MC-dependent but pure functions (input -> output, no side effects beyond logging).
 * Feature/carver holders are constructor parameters, not global statics.
 */
public final class BiomeFactory {

    private final HolderGetter<PlacedFeature> featureHolder;
    private final HolderGetter<WorldCarver> carverHolder;
    // One factory is built per preset load, so this limits the WARN to once per id per preset load.
    private final Set<String> unknownFeatureIds = new HashSet<>();

    public BiomeFactory(
            HolderGetter<PlacedFeature> featureHolder,
            HolderGetter<WorldCarver> carverHolder) {
        this.featureHolder = featureHolder;
        this.carverHolder = carverHolder;
    }

    public Biome createOTGBiome(DimensionPresetSettings presetConfig, BiomeConfig biomeConfig) {
        BiomeGenerationSettings.Builder generationSettings = new BiomeGenerationSettings.Builder(featureHolder, carverHolder);

        MobSpawnSettings.Builder mobSpawnSettings = createMobSpawnSettings(biomeConfig);

        // Collect Registry() resources per generation step, then sort by feature key
        // to ensure a globally consistent ordering. Without this, biomes with the same
        // features in different orders cause "Feature order cycle found" in MC 1.18+.
        Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> featuresByStep = new TreeMap<>();
        for (ConfigFunction<BiomeSettings> res : biomeConfig.getResourceQueue()) {
            if (res instanceof RegistryResource registryResource) {
                GenerationStep.Decoration stage = GenerationStep.Decoration.valueOf(registryResource.getDecorationStage());
                String featureKey = LegacyFeatureIds.resolve(registryResource.getFeatureKey());
                Identifier featureId = Identifier.tryParse(featureKey);
                Optional<Holder.Reference<PlacedFeature>> placedFeatureReference = featureId == null
                        ? Optional.empty()
                        : featureHolder.get(ResourceKey.create(Registries.PLACED_FEATURE, featureId));
                if (
                        placedFeatureReference.isPresent()
                        && placedFeatureReference.get().isBound()
                        && placedFeatureReference.get().unwrapKey().isPresent()
                ) {
                    featuresByStep.computeIfAbsent(stage, k -> new ArrayList<>()).add(placedFeatureReference.get().unwrapKey().get());
                } else if (unknownFeatureIds.add(registryResource.getFeatureKey())) {
                    OTGLog.warn(LogCategory.DECORATION,
                        "Registry() {} is not a known placed feature (first seen in biomeconfig {}), skipping it in this preset",
                        registryResource.getFeatureKey(), biomeConfig.getIdentitySettings().getBiomeName());
                }
            }
        }
        for (Map.Entry<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> entry : featuresByStep.entrySet()) {
            entry.getValue().sort(Comparator.comparing(ResourceKey::identifier));
            // Deduplicate — duplicate Holders create self-referential ordering edges
            // in MC's FeatureSorter, causing "Feature order cycle found" crashes.
            Set<ResourceKey<PlacedFeature>> seen = new LinkedHashSet<>(entry.getValue());
            if (seen.size() < entry.getValue().size()) {
                OTGLog.warn(LogCategory.DECORATION,
                    "Biome {} has duplicate Registry() features in step {} — duplicates removed",
                    biomeConfig.getIdentitySettings().getBiomeName(), entry.getKey());
            }
            for (ResourceKey<PlacedFeature> featureKey : seen) {
                generationSettings.addFeature(entry.getKey(), featureKey);
            }
        }

        float temperature = biomeConfig.getVisualSettings().getBiomeTemperature();
        float downfall = biomeConfig.getVisualSettings().getBiomeWetness();
        Biome.BiomeBuilder biomeBuilder = new Biome.BiomeBuilder();
        BiomeSpecialEffects.Builder specialEffects = getSpecialEffects(presetConfig, biomeConfig, biomeBuilder);

        return biomeBuilder
                .generationSettings(generationSettings.build())
                .mobSpawnSettings(mobSpawnSettings.build())
                // 1.21.1 MobSpawnSettings carried this probability with a fixed default of 0.1; 26.3 moved it
                // to an environment attribute. Set it per biome so a dimension-level value cannot override it.
                .setAttribute(EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY, MobSpawnSettings.DEFAULT_CREATURE_WORLD_GEN_SPAWN_PROBABILITY)
                .specialEffects(specialEffects.build())
                .downfall(downfall)
                .temperature(temperature)
                .build();
    }

    /**
     * Builds the biome's special effects and sets the visual and audio environment attributes on the biome builder.
     * Since 26.1, fog, water fog and sky colors, ambient sounds and music are environment attributes;
     * only water, foliage and grass colors stay in {@link BiomeSpecialEffects}.
     */
    private static BiomeSpecialEffects.Builder getSpecialEffects(DimensionPresetSettings presetConfig, BiomeSettings biomeConfig, Biome.BiomeBuilder biomeBuilder) {
        BiomeVisualSettings biomeVisualSettings = biomeConfig.getVisualSettings();
        float safeTemperature = biomeConfig.getVisualSettings().getBiomeTemperature();
        if (safeTemperature >= 0.1 && safeTemperature <= 0.2) {
            safeTemperature = safeTemperature >= 1.5 ? 0.2f : 0.1f;
        }

        int fogColor = (!Objects.equals(biomeVisualSettings.getFogColor(), BiomeVisualSettings.FOG_COLOR.getDefaultValue())
                ? biomeVisualSettings.getFogColor()
                : presetConfig.getVisualSettings().getFogColor()
        ).intValue();
        int waterFogColor = !Objects.equals(biomeVisualSettings.getWaterFogColor(), BiomeVisualSettings.WATER_FOG_COLOR.getDefaultValue())
                ? biomeVisualSettings.getWaterFogColor().intValue()
                : 329011;
        int skyColor = !Objects.equals(biomeVisualSettings.getSkyColor(), BiomeVisualSettings.SKY_COLOR.getDefaultValue())
                ? biomeVisualSettings.getSkyColor().intValue()
                : getSkyColorForTemp(safeTemperature);
        biomeBuilder
                .setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(fogColor))
                .setAttribute(EnvironmentAttributes.WATER_FOG_COLOR, ARGB.vector3fFromRGB24(waterFogColor))
                .setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(skyColor));

        BiomeSpecialEffects.Builder specialEffects =
                new BiomeSpecialEffects.Builder()
                        .waterColor(
                                !Objects.equals(biomeVisualSettings.getWaterColor(), BiomeVisualSettings.WATER_COLOR.getDefaultValue())
                                        ? biomeVisualSettings.getWaterColor().intValue()
                                        : 4159204
                        );

        Optional<Holder.Reference<SoundEvent>> ambientLoopSoundEvent = getFromRegistry(BuiltInRegistries.SOUND_EVENT, Registries.SOUND_EVENT, biomeVisualSettings.getAmbientSound());
        Optional<AmbientMoodSettings> ambientMoodSettings = Optional.empty();
        Optional<Holder.Reference<SoundEvent>> ambientMoodSound = getFromRegistry(BuiltInRegistries.SOUND_EVENT, Registries.SOUND_EVENT, biomeVisualSettings.getMoodSound());
        if (ambientMoodSound.isPresent()) {
            ambientMoodSettings = Optional.of(new AmbientMoodSettings(
                    ambientMoodSound.get(),
                    biomeVisualSettings.getMoodSoundDelay(),
                    biomeVisualSettings.getMoodSearchRange(),
                    biomeVisualSettings.getMoodOffset()
            ));
        }
        List<AmbientAdditionsSettings> ambientAdditionsSettings = new ArrayList<>();
        Optional<Holder.Reference<SoundEvent>> ambientAdditionsSound = getFromRegistry(BuiltInRegistries.SOUND_EVENT, Registries.SOUND_EVENT, biomeVisualSettings.getAdditionsSound());
        if (ambientAdditionsSound.isPresent()) {
            ambientAdditionsSettings.add(new AmbientAdditionsSettings(
                    ambientAdditionsSound.get(),
                    biomeVisualSettings.getAdditionsTickChance()
            ));
        }
        // Always set, even when empty: the biome's sounds replace the dimension's, as they did in 1.21.1,
        // so an empty MoodSound keeps the cave mood sound disabled instead of inheriting it.
        biomeBuilder.setAttribute(EnvironmentAttributes.AMBIENT_SOUNDS, new AmbientSounds(
                ambientLoopSoundEvent.<Holder<SoundEvent>>map(sound -> sound),
                ambientMoodSettings,
                List.copyOf(ambientAdditionsSettings)
        ));
        Optional<Holder.Reference<SoundEvent>> backgroundMusic = getFromRegistry(BuiltInRegistries.SOUND_EVENT, Registries.SOUND_EVENT, biomeVisualSettings.getMusic());
        if (backgroundMusic.isPresent()) {
            Music music = new Music(
                    backgroundMusic.get(),
                    biomeVisualSettings.getMusicMinDelay(),
                    biomeVisualSettings.getMusicMaxDelay(),
                    biomeVisualSettings.isReplaceCurrentMusic()
            );
            // 1.21.1 played the creative track in creative mode even when the biome had music, so keep it.
            // Left unset when no music is configured, so the dimension's background music applies,
            // matching 1.21.1 where an empty biome music fell back to the default game music.
            biomeBuilder.setAttribute(EnvironmentAttributes.BACKGROUND_MUSIC,
                    new BackgroundMusic(Optional.of(music), Optional.of(Musics.CREATIVE), Optional.empty()));
        }

        if (biomeVisualSettings.getFoliageColor().intValue() != 0xffffff) {
            specialEffects.foliageColorOverride(biomeVisualSettings.getFoliageColor().intValue());
        }

        if (biomeVisualSettings.getGrassColor().intValue() != 0xffffff) {
            specialEffects.grassColorOverride(biomeVisualSettings.getGrassColor().intValue());
        }

        switch (biomeVisualSettings.getGrassColorModifier()) {
            case Swamp:
                specialEffects.grassColorModifier(BiomeSpecialEffects.GrassColorModifier.SWAMP);
                break;
            case DarkForest:
                specialEffects.grassColorModifier(BiomeSpecialEffects.GrassColorModifier.DARK_FOREST);
                break;
            default:
                break;
        }

        return specialEffects;
    }

    private static <T> Optional<Holder.Reference<T>> getFromRegistry(Registry<T> registry, ResourceKey<Registry<T>> registryResourceKey, String locationString) {
        try {
            return registry.get(ResourceKey.create(registryResourceKey, Identifier.parse(locationString)));
        } catch (Exception e) {
            OTGLog.error(CONFIGS, "Could not find registry entry for '" + locationString + "'");
            return Optional.empty();
        }
    }

    private static MobSpawnSettings.Builder createMobSpawnSettings(BiomeConfig biomeConfig) {
        com.pg85.otg.config.settings.biome.MobSettings mobSettings = biomeConfig.getMergedMobSettings();
        String biomeName = biomeConfig.getIdentitySettings().getBiomeName();
        MobSpawnSettings.Builder mobSpawnInfoBuilder = new MobSpawnSettings.Builder();
        // 1.21.1 MobSpawnSettings always defined every category. In 26.3 an undefined category falls
        // through to the dimension's spawns, so define them all to keep the biome's list authoritative.
        for (MobCategory category : MobCategory.values()) {
            mobSpawnInfoBuilder.noSpawns(category);
        }

        addMobGroup(MobCategory.MONSTER, mobSpawnInfoBuilder, mobSettings.getMonsters(), biomeName);
        addMobGroup(MobCategory.CREATURE, mobSpawnInfoBuilder, mobSettings.getCreatures(), biomeName);
        addMobGroup(MobCategory.WATER_CREATURE, mobSpawnInfoBuilder, mobSettings.getWaterCreatures(), biomeName);
        addMobGroup(MobCategory.AMBIENT, mobSpawnInfoBuilder, mobSettings.getAmbientCreatures(), biomeName);
        addMobGroup(MobCategory.AXOLOTLS, mobSpawnInfoBuilder, mobSettings.getAxolotls(), biomeName);
        addMobGroup(MobCategory.UNDERGROUND_WATER_CREATURE, mobSpawnInfoBuilder, mobSettings.getUndergroundWaterCreatures(), biomeName);
        addMobGroup(MobCategory.WATER_AMBIENT, mobSpawnInfoBuilder, mobSettings.getWaterAmbientCreatures(), biomeName);
        addMobGroup(MobCategory.MISC, mobSpawnInfoBuilder, mobSettings.getMiscCreatures(), biomeName);
        return mobSpawnInfoBuilder;
    }

    private static void addMobGroup(MobCategory entityClassification, MobSpawnSettings.Builder mobSpawnInfoBuilder, List<WeightedMobSpawnGroup> mobSpawnGroupList, String biomeName) {
        for (WeightedMobSpawnGroup mobSpawnGroup : mobSpawnGroupList) {
            Identifier entityId = Identifier.tryParse(mobSpawnGroup.internalName());
            Optional<EntityType<?>> entityType = entityId == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
            if (entityType.isPresent()) {
                IntProvider count = mobSpawnGroup.getMin() == mobSpawnGroup.getMax()
                        ? ConstantInt.of(mobSpawnGroup.getMin())
                        : UniformInt.of(mobSpawnGroup.getMin(), mobSpawnGroup.getMax());
                // The category-explicit overload is deprecated, but OTG files spawns under the .bc category,
                // not the entity's own category, exactly like the 1.21.1 addSpawn(category, SpawnerData).
                mobSpawnInfoBuilder.addSpawn(entityType.get(), entityClassification, mobSpawnGroup.getWeight(), count);
            } else {
                OTGLog.error(LogCategory.MOBS,
                    "Could not find entity for mob: {} in BiomeConfig {}", mobSpawnGroup.getMob(), biomeName);
            }
        }
    }

    private static int getSkyColorForTemp(float temp) {
        float skyColor = temp / 3.0F;
        skyColor = Mth.clamp(skyColor, -1.0F, 1.0F);
        return Mth.hsvToRgb(0.62222224F - skyColor * 0.05F, 0.5F + skyColor * 0.1F, 1.0F);
    }
}
