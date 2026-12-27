package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.MobSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.shared.util.EntityTypeResolver;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.WeightedMobSpawnGroup;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;

import java.util.*;

public class MobInheritanceHandler {
    private final Set<String> processedBiomes = new HashSet<>();
    private final Registry<Biome> biomeRegistry;
    private final List<BiomeConfig> biomeConfigs;
    private List<String> inheritanceChain;

    private MobInheritanceHandler(Registry<Biome> biomeRegistry, List<BiomeConfig> biomeConfigs) {
        this.biomeRegistry = biomeRegistry;
        this.biomeConfigs = biomeConfigs;
    }

    public static void handleMobInheritance(Registry<Biome> biomeRegistry, List<BiomeConfig> biomeConfigs) {
        MobInheritanceHandler handler = new MobInheritanceHandler(biomeRegistry, biomeConfigs);
        for (BiomeConfig biomeConfig : biomeConfigs) {
            handler.inheritanceChain = new ArrayList<>();
            try {
                handler.handleMobInheritance(biomeConfig);
            } catch (InvalidConfigException e) {
                BTELog.error(LogCategory.CONFIGS, "Error while handling mob inheritance for biome " + biomeConfig.getIdentitySettings().getBiomeName() + ": " + e.getMessage());
            }
        }
    }

    private void handleMobInheritance(BiomeConfig biomeConfig) throws InvalidConfigException {
        String biomeName = biomeConfig.getIdentitySettings().getBiomeName();
        if (alreadyProcessed(biomeName)) return;

        String parentName = biomeConfig.getMobSettings().getInheritMobsBiomeName();
        if (parentName.isBlank()) {
            biomeConfig.setMergedMobSettings(biomeConfig.getMobSettings());
            return;
        }

        MobSettings child = biomeConfig.getMobSettings();
        MobSettings parent;

        if (parentName.startsWith("bte:") || !parentName.contains(":")) {
            parent = getBTEMobSettings(biomeConfig, parentName);
        } else {
            parent = getVanillaMobSettings(biomeConfig, parentName);
        }

        if (parent == null) {
            biomeConfig.setMergedMobSettings(child);
            return;
        }

        biomeConfig.setMergedMobSettings(
                MobSettings.builder()
                        .monsters(combine("monster", child.getMonsters(), parent.getMonsters()))
                        .creatures(combine("creature", child.getCreatures(), parent.getCreatures()))
                        .waterCreatures(combine("water creature", child.getWaterCreatures(), parent.getWaterCreatures()))
                        .ambientCreatures(combine("ambient creature", child.getAmbientCreatures(), parent.getAmbientCreatures()))
                        .axolotls(combine("axolotl", child.getAxolotls(), parent.getAxolotls()))
                        .undergroundWaterCreatures(combine("underground water creature", child.getUndergroundWaterCreatures(), parent.getUndergroundWaterCreatures()))
                        .waterAmbientCreatures(combine("water ambient creature", child.getWaterAmbientCreatures(), parent.getWaterAmbientCreatures()))
                        .miscCreatures(combine("misc creatures", child.getMiscCreatures(), parent.getMiscCreatures()))
                        .build()
        );

    }

    /** A mob the biome names itself replaces the inherited one, so a biome can change or lower what it inherits. */
    private List<WeightedMobSpawnGroup> combine(String type, List<WeightedMobSpawnGroup> child, List<WeightedMobSpawnGroup> parent) {
        Set<Object> ownMobs = new HashSet<>();
        for (WeightedMobSpawnGroup group : child) {
            ownMobs.add(mobKey(group));
        }
        List<WeightedMobSpawnGroup> combined = new ArrayList<>(child);
        for (WeightedMobSpawnGroup group : parent) {
            if (!ownMobs.contains(mobKey(group))) {
                combined.add(group);
            }
        }
        if (combined.isEmpty()) {
            BTELog.info(LogCategory.CONFIGS, "No " + type + " spawn data found for biome " + inheritanceChain.get(inheritanceChain.size() - 1));
        }
        return combined;
    }

    // Presets write the same mob as Zombie, zombie or minecraft:zombie.
    private static Object mobKey(WeightedMobSpawnGroup group) {
        Optional<EntityType<?>> type = EntityTypeResolver.resolve(group.getMob());
        return type.isPresent() ? type.get() : group.getMob().trim().toLowerCase(Locale.ROOT);
    }

    private MobSettings getBTEMobSettings(BiomeConfig biomeConfig, String parentName) throws InvalidConfigException {
        BiomeConfig parent = biomeConfigs.stream().filter(b -> b.getIdentitySettings().getBiomeName().equals(parentName)).findFirst().orElse(null);
        if (parent == null) {
            parent = biomeConfigs.stream().filter(b -> b.getRegistryKey().toResourceLocationString().equalsIgnoreCase(parentName)).findFirst().orElse(null);
        }
        if (parent == null) {
            BTELog.error("Parent biome " + parentName + " not found for biome " + biomeConfig.getIdentitySettings().getBiomeName());
            return null;
        } else {
            handleMobInheritance(parent);
            return parent.getMergedMobSettings();
        }
    }

    private MobSettings getVanillaMobSettings(BiomeConfig biomeConfig, String parentName) {
        Optional<Biome> optionalParent = biomeRegistry.getOptional(ResourceKey.create(Registries.BIOME, Identifier.parse(parentName.toLowerCase(Locale.ROOT))));
        if (optionalParent.isPresent()) {
            MobSettings.MobSettingsBuilder builder = MobSettings.builder();
            Biome parent = optionalParent.get();
            // 26.3 stores a biome's spawns in the NATURAL_MOB_SPAWNS environment attribute.
            MobSpawnSettings parentSpawns = parent.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            for (MobCategory category : MobCategory.values()) {
                switch (category) {
                    case MONSTER -> builder.monsters(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.MONSTER).unwrap())
                    );
                    case CREATURE -> builder.creatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.CREATURE).unwrap())
                    );
                    case WATER_CREATURE -> builder.waterCreatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.WATER_CREATURE).unwrap())
                    );
                    case AMBIENT -> builder.ambientCreatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.AMBIENT).unwrap())
                    );
                    case AXOLOTLS -> builder.axolotls(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.AXOLOTLS).unwrap())
                    );
                    case UNDERGROUND_WATER_CREATURE -> builder.undergroundWaterCreatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.UNDERGROUND_WATER_CREATURE).unwrap())
                    );
                    case WATER_AMBIENT -> builder.waterAmbientCreatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.WATER_AMBIENT).unwrap())
                    );
                    case MISC -> builder.miscCreatures(
                            mapToMobSpawnGroup(parentSpawns.getMobsToSpawn(MobCategory.MISC).unwrap())
                    );
                }
            }
            return builder.build();
        }
        BTELog.warn("Parent biome " + parentName + " not found for biome " + biomeConfig.getIdentitySettings().getBiomeName());
        return null;
    }

    private List<WeightedMobSpawnGroup> mapToMobSpawnGroup(List<Weighted<MobSpawnSettings.SpawnerData>> spawnerData) {
        List<WeightedMobSpawnGroup> mobSpawnGroups = new ArrayList<>();
        for (Weighted<MobSpawnSettings.SpawnerData> weighted : spawnerData) {
            MobSpawnSettings.SpawnerData data = weighted.value();
            mobSpawnGroups.add(new WeightedMobSpawnGroup(
                    BuiltInRegistries.ENTITY_TYPE.getKey(data.type()).toString(),
                    weighted.weight(),
                    data.count().minInclusive(),
                    data.count().maxInclusive()));
        }
        return mobSpawnGroups;
    }

    private boolean alreadyProcessed(String biomeName) throws InvalidConfigException {
        inheritanceChain.add(biomeName);
        if (inheritanceChain.stream().filter(biomeName::equals).count() > 1) {
            throw new InvalidConfigException("Biome inheritance loop detected: " + String.join(" -> ", inheritanceChain));
        }

        if (processedBiomes.contains(biomeName)) {
            return true;
        }
        processedBiomes.add(biomeName);
        return false;
    }
}
