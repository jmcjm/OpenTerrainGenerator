package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.util.biome.WeightedMobSpawnGroup;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Builder
@Getter
public class MobSettings extends ConfigSection {
    private final List<WeightedMobSpawnGroup> monsters;
    private final List<WeightedMobSpawnGroup> creatures;
    private final List<WeightedMobSpawnGroup> waterCreatures;
    private final List<WeightedMobSpawnGroup> ambientCreatures;
    private final List<WeightedMobSpawnGroup> axolotls;
    private final List<WeightedMobSpawnGroup> undergroundWaterCreatures;
    private final List<WeightedMobSpawnGroup> waterAmbientCreatures;
    private final List<WeightedMobSpawnGroup> miscCreatures;
    private final String inheritMobsBiomeName;

    @Override
    public String getSectionName() {
        return "Biome Mob Settings";
    }

    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_MONSTERS = Settings.mobGroupListSetting(
            "SpawnMonsters",
            t -> ((MobSettings)t).getMonsters(),
            "The monsters (blazes, cave spiders, creepers, drowned, elder guardians, ender dragons, endermen, endermites, evokers, ghasts, giants,",
            "guardians, hoglins, husks, illusioners, magma cubes, phantoms, piglins, pillagers, ravagers, shulkers, silverfishes, skeletons, slimes,",
            "spiders, strays, vexes, vindicators, witches, zoglins, zombies, zombie villagers, zombified piglins) that spawn in this biome.",
            "For instance [{\"mob\": \"minecraft:spider\", \"weight\": 100, \"min\": 4, \"max\": 4}, {\"mob\": \"minecraft:zombie\", \"weight\": 100, \"min\": 4, \"max\": 4}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_CREATURES = Settings.mobGroupListSetting(
            "SpawnCreatures",
            t -> ((MobSettings)t).getCreatures(),
            "The friendly creatures (bees, cats, chickens, cows, donkeys, foxes, horses, llama, mooshrooms, mules, ocelots, panda's, parrots,",
            "pigs, polar bears, rabbits, sheep, skeleton horses, striders, trader llama's, turtles, wandering traders, wolves, zombie horses)",
            "that spawn in this biome.",
            "For instance [{\"mob\": \"minecraft:sheep\", \"weight\": 12, \"min\": 4, \"max\": 4}, {\"mob\": \"minecraft:pig\", \"weight\": 10, \"min\": 4, \"max\": 4}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_WATER_CREATURES = Settings.mobGroupListSetting(
            "SpawnWaterCreatures",
            t -> ((MobSettings)t).getWaterCreatures(),
            "The water creatures (squids and dolphins) that spawn in this biome",
            "For instance [{\"mob\": \"minecraft:squid\", \"weight\": 10, \"min\": 4, \"max\": 4}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_AMBIENT_CREATURES = Settings.mobGroupListSetting(
            "SpawnAmbientCreatures",
            t -> ((MobSettings)t).getAmbientCreatures(),
            "The ambient creatures (only bats in vanila) that spawn in this biome",
            "For instance [{\"mob\": \"minecraft:bat\", \"weight\": 10, \"min\": 8, \"max\": 8}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_AXOLOTLS = Settings.mobGroupListSetting(
            "SpawnAxolotls",
            t -> ((MobSettings)t).getAxolotls(),
            "The axolotls that spawn in this biome (only axolotls in vanilla, in lush caves)",
            "For instance [{\"mob\": \"minecraft:axolotl\", \"weight\": 10, \"min\": 4, \"max\": 6}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_UNDERGROUND_WATER_CREATURES = Settings.mobGroupListSetting(
            "SpawnUndergroundWaterCreatures",
            t -> ((MobSettings)t).getUndergroundWaterCreatures(),
            "The underground water creatures (only glow squids in vanilla) that spawn in this biome",
            "For instance [{\"mob\": \"minecraft:glow_squid\", \"weight\": 10, \"min\": 4, \"max\": 6}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_WATER_AMBIENT_CREATURES = Settings.mobGroupListSetting(
            "SpawnWaterAmbientCreatures",
            t -> ((MobSettings)t).getWaterAmbientCreatures(),
            "The ambient water creatures (cod, pufferfish, salmon, tropical fish) that spawn in this biome",
            "For instance [{\"mob\": \"minecraft:cod\", \"weight\": 10, \"min\": 8, \"max\": 8}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<List<WeightedMobSpawnGroup>> SPAWN_MISC_CREATURES = Settings.mobGroupListSetting(
            "SpawnMiscCreatures",
            t -> ((MobSettings)t).getMiscCreatures(),
            "The miscellaneous creatures (iron golems, snow golems and villagers) that spawn in this biome",
            "For instance [{\"mob\": \"minecraft:villager\", \"weight\": 10, \"min\": 8, \"max\": 8}]",
            "Use the \"/bte entities\" console command to get a list of possible mobs and mob categories.",
            "Use the \"/bte biome -m\" console command to get the list of registered mobs for a biome."
    );
    public static final Setting<String> INHERIT_MOBS_BIOME_NAME = Settings.stringSetting(
            "InheritMobsBiomeName", "",
            t -> ((MobSettings)t).getInheritMobsBiomeName(),
            "Inherit the internal mobs list of another biome. Inherited mobs can be overridden using",
            "the mob spawn settings in this biome config. Any mob type defined in this biome config",
            "will override inherited mob settings for the same mob in the same mob category.",
            "Use this setting to inherit mob spawn lists from other biomes.",
            "Accepts both BTE and non-BTE (vanilla or other mods') biomes. See also: BiomeDictTags."
    );

    public static MobSettings getMobSettings(SettingsMap reader) {
        MobSettingsBuilder builder = MobSettings.builder();

        builder.monsters(reader.getSetting(SPAWN_MONSTERS));
        builder.creatures(reader.getSetting(SPAWN_CREATURES));
        builder.waterCreatures(reader.getSetting(SPAWN_WATER_CREATURES));
        builder.ambientCreatures(reader.getSetting(SPAWN_AMBIENT_CREATURES));
        builder.axolotls(reader.getSetting(SPAWN_AXOLOTLS));
        builder.undergroundWaterCreatures(reader.getSetting(SPAWN_UNDERGROUND_WATER_CREATURES));
        builder.waterAmbientCreatures(reader.getSetting(SPAWN_WATER_AMBIENT_CREATURES));
        builder.miscCreatures(reader.getSetting(SPAWN_MISC_CREATURES));
        builder.inheritMobsBiomeName(reader.getSetting(INHERIT_MOBS_BIOME_NAME));

        return builder.build();
    }
}
