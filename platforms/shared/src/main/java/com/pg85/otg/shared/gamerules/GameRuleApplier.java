package com.pg85.otg.shared.gamerules;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.config.settings.preset.GameRuleSettings;
import com.pg85.otg.util.OTGLog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;

import org.jspecify.annotations.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Creates MC GameRules from OTG config (DimensionPresetConfig + optional WorldPresetConfig override).
 *
 * OTG config keeps the pre-26.1 rule names; this class maps them onto the registry-backed 26.x rules
 * the same way vanilla's GameRuleRegistryFix migrates level.dat.
 */
public final class GameRuleApplier {

    // vanilla 1.21.1 default of the removed spawnChunkRadius rule
    private static final int LEGACY_SPAWN_CHUNK_RADIUS_DEFAULT = 2;
    // fire_spread_radius_around_player value that GameRuleRegistryFix assigns to doFireTick=true
    private static final int FIRE_TICK_RADIUS = 128;

    // Pre-26.1 rule names (as persisted by older OTG versions) -> 26.x rule ids, after GameRuleRegistryFix.
    private static final Map<String, String> LEGACY_RULE_IDS = Map.ofEntries(
        Map.entry("allowEnteringNetherUsingPortals", "allow_entering_nether_using_portals"),
        Map.entry("announceAdvancements", "show_advancement_messages"),
        Map.entry("blockExplosionDropDecay", "block_explosion_drop_decay"),
        Map.entry("commandBlockOutput", "command_block_output"),
        Map.entry("enableCommandBlocks", "command_blocks_work"),
        Map.entry("commandBlocksEnabled", "command_blocks_work"),
        Map.entry("commandModificationBlockLimit", "max_block_modifications"),
        Map.entry("disableElytraMovementCheck", "elytra_movement_check"),
        Map.entry("disablePlayerMovementCheck", "player_movement_check"),
        Map.entry("disableRaids", "raids"),
        Map.entry("doDaylightCycle", "advance_time"),
        Map.entry("doEntityDrops", "entity_drops"),
        Map.entry("doImmediateRespawn", "immediate_respawn"),
        Map.entry("doInsomnia", "spawn_phantoms"),
        Map.entry("doLimitedCrafting", "limited_crafting"),
        Map.entry("doMobLoot", "mob_drops"),
        Map.entry("doMobSpawning", "spawn_mobs"),
        Map.entry("doPatrolSpawning", "spawn_patrols"),
        Map.entry("doTileDrops", "block_drops"),
        Map.entry("doTraderSpawning", "spawn_wandering_traders"),
        Map.entry("doVinesSpread", "spread_vines"),
        Map.entry("doWardenSpawning", "spawn_wardens"),
        Map.entry("doWeatherCycle", "advance_weather"),
        Map.entry("drowningDamage", "drowning_damage"),
        Map.entry("enderPearlsVanishOnDeath", "ender_pearls_vanish_on_death"),
        Map.entry("fallDamage", "fall_damage"),
        Map.entry("fireDamage", "fire_damage"),
        Map.entry("forgiveDeadPlayers", "forgive_dead_players"),
        Map.entry("freezeDamage", "freeze_damage"),
        Map.entry("globalSoundEvents", "global_sound_events"),
        Map.entry("keepInventory", "keep_inventory"),
        Map.entry("lavaSourceConversion", "lava_source_conversion"),
        Map.entry("locatorBar", "locator_bar"),
        Map.entry("logAdminCommands", "log_admin_commands"),
        Map.entry("maxCommandChainLength", "max_command_sequence_length"),
        Map.entry("maxCommandForkCount", "max_command_forks"),
        Map.entry("maxEntityCramming", "max_entity_cramming"),
        Map.entry("minecartMaxSpeed", "max_minecart_speed"),
        Map.entry("mobExplosionDropDecay", "mob_explosion_drop_decay"),
        Map.entry("mobGriefing", "mob_griefing"),
        Map.entry("naturalRegeneration", "natural_health_regeneration"),
        Map.entry("playersNetherPortalCreativeDelay", "players_nether_portal_creative_delay"),
        Map.entry("playersNetherPortalDefaultDelay", "players_nether_portal_default_delay"),
        Map.entry("playersSleepingPercentage", "players_sleeping_percentage"),
        Map.entry("projectilesCanBreakBlocks", "projectiles_can_break_blocks"),
        Map.entry("pvp", "pvp"),
        Map.entry("randomTickSpeed", "random_tick_speed"),
        Map.entry("reducedDebugInfo", "reduced_debug_info"),
        Map.entry("sendCommandFeedback", "send_command_feedback"),
        Map.entry("showDeathMessages", "show_death_messages"),
        Map.entry("snowAccumulationHeight", "max_snow_accumulation_height"),
        Map.entry("spawnMonsters", "spawn_monsters"),
        Map.entry("spawnRadius", "respawn_radius"),
        Map.entry("spawnerBlocksEnabled", "spawner_blocks_work"),
        Map.entry("spectatorsGenerateChunks", "spectators_generate_chunks"),
        Map.entry("tntExplodes", "tnt_explodes"),
        Map.entry("tntExplosionDropDecay", "tnt_explosion_drop_decay"),
        Map.entry("universalAnger", "universal_anger"),
        Map.entry("waterSourceConversion", "water_source_conversion")
    );
    private static final Set<String> LEGACY_INVERTED = Set.of("disableElytraMovementCheck", "disablePlayerMovementCheck", "disableRaids");
    // Pre-26.1 rules with no 26.x counterpart; doFireTick/allowFireTicksAwayFromPlayer are folded into the fire radius.
    private static final Set<String> LEGACY_DROPPED = Set.of(
        "spawnChunkRadius", "entitiesWithPassengersCanUsePortals", "gameLoopFunction", "doFireTick", "allowFireTicksAwayFromPlayer");

    private GameRuleApplier() {}

    /**
     * Creates a new GameRules instance populated from DimensionPresetConfig settings
     * with optional WorldPresetConfig overrides (single layer).
     */
    public static GameRules createGameRules(
            @Nullable GameRuleSettings presetRules,
            WorldPresetConfig.@Nullable GameRules overrides,
            MinecraftServer server
    ) {
        return createGameRules(presetRules, overrides, null, server);
    }

    /**
     * Creates GameRules with 3-layer override hierarchy:
     * 1. DimensionPresetConfig.ini GameRules (base; vanilla defaults for non-OTG dimensions)
     * 2. WorldPreset YAML world-level GameRules (override)
     * 3. WorldPreset YAML per-dimension GameRules (override)
     *
     * Each layer only overrides non-null fields.
     */
    public static GameRules createGameRules(
            @Nullable GameRuleSettings presetRules,
            WorldPresetConfig.@Nullable GameRules worldLevelOverrides,
            WorldPresetConfig.@Nullable GameRules dimensionOverrides,
            MinecraftServer server
    ) {
        GameRules rules = newDefaultRules();

        // Layer 1: base from DimensionPresetConfig.ini (only if preset opts in).
        // Null presetRules (non-OTG dimension) leaves vanilla defaults as the base.
        if (presetRules != null && presetRules.isOverrideGameRules()) {
            applyFromPreset(rules, presetRules, server);
        }

        // Layer 2: world-level overrides from WorldPreset YAML
        if (worldLevelOverrides != null) {
            applyFromWorldPresetConfig(rules, worldLevelOverrides, server);
        }

        // Layer 3: per-dimension overrides from WorldPreset YAML
        if (dimensionOverrides != null) {
            applyFromWorldPresetConfig(rules, dimensionOverrides, server);
        }

        return rules;
    }

    // All registered rules regardless of feature flags, like the pre-26.1 GameRules() did:
    // a rule missing from the map makes GameRules.get() throw.
    private static GameRules newDefaultRules() {
        return new GameRules(FeatureFlags.REGISTRY.allFlags());
    }

    private static void applyFromPreset(GameRules rules, GameRuleSettings s, MinecraftServer server) {
        // Boolean rules
        setFireTick(rules, s.isDoFireTick(), server);
        rules.set(GameRules.MOB_GRIEFING, s.isMobGriefing(), server);
        rules.set(GameRules.KEEP_INVENTORY, s.isKeepInventory(), server);
        rules.set(GameRules.SPAWN_MOBS, s.isDoMobSpawning(), server);
        rules.set(GameRules.MOB_DROPS, s.isDoMobLoot(), server);
        rules.set(GameRules.BLOCK_DROPS, s.isDoTileDrops(), server);
        rules.set(GameRules.ENTITY_DROPS, s.isDoEntityDrops(), server);
        rules.set(GameRules.COMMAND_BLOCK_OUTPUT, s.isCommandBlockOutput(), server);
        rules.set(GameRules.NATURAL_HEALTH_REGENERATION, s.isNaturalRegeneration(), server);
        rules.set(GameRules.ADVANCE_TIME, s.isDoDaylightCycle(), server);
        rules.set(GameRules.LOG_ADMIN_COMMANDS, s.isLogAdminCommands(), server);
        rules.set(GameRules.SHOW_DEATH_MESSAGES, s.isShowDeathMessages(), server);
        rules.set(GameRules.SEND_COMMAND_FEEDBACK, s.isSendCommandFeedback(), server);
        rules.set(GameRules.SPECTATORS_GENERATE_CHUNKS, s.isSpectatorsGenerateChunks(), server);
        rules.set(GameRules.ELYTRA_MOVEMENT_CHECK, !s.isDisableElytraMovementCheck(), server);
        rules.set(GameRules.ADVANCE_WEATHER, s.isDoWeatherCycle(), server);
        rules.set(GameRules.LIMITED_CRAFTING, s.isDoLimitedCrafting(), server);
        rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, s.isAnnounceAdvancements(), server);
        rules.set(GameRules.RAIDS, !s.isDisableRaids(), server);
        rules.set(GameRules.SPAWN_PHANTOMS, s.isDoInsomnia(), server);
        rules.set(GameRules.DROWNING_DAMAGE, s.isDrowningDamage(), server);
        rules.set(GameRules.FALL_DAMAGE, s.isFallDamage(), server);
        rules.set(GameRules.FIRE_DAMAGE, s.isFireDamage(), server);
        rules.set(GameRules.SPAWN_PATROLS, s.isDoPatrolSpawning(), server);
        rules.set(GameRules.SPAWN_WANDERING_TRADERS, s.isDoTraderSpawning(), server);
        rules.set(GameRules.FORGIVE_DEAD_PLAYERS, s.isForgiveDeadPlayers(), server);
        rules.set(GameRules.UNIVERSAL_ANGER, s.isUniversalAnger(), server);
        rules.set(GameRules.PROJECTILES_CAN_BREAK_BLOCKS, s.isProjectilesCanBreakBlocks(), server);
        rules.set(GameRules.REDUCED_DEBUG_INFO, s.isReducedDebugInfo(), server);
        rules.set(GameRules.IMMEDIATE_RESPAWN, s.isDoImmediateRespawn(), server);
        rules.set(GameRules.FREEZE_DAMAGE, s.isFreezeDamage(), server);
        rules.set(GameRules.SPAWN_WARDENS, s.isDoWardenSpawning(), server);
        rules.set(GameRules.BLOCK_EXPLOSION_DROP_DECAY, s.isBlockExplosionDropDecay(), server);
        rules.set(GameRules.MOB_EXPLOSION_DROP_DECAY, s.isMobExplosionDropDecay(), server);
        rules.set(GameRules.TNT_EXPLOSION_DROP_DECAY, s.isTntExplosionDropDecay(), server);
        rules.set(GameRules.WATER_SOURCE_CONVERSION, s.isWaterSourceConversion(), server);
        rules.set(GameRules.LAVA_SOURCE_CONVERSION, s.isLavaSourceConversion(), server);
        rules.set(GameRules.GLOBAL_SOUND_EVENTS, s.isGlobalSoundEvents(), server);
        rules.set(GameRules.SPREAD_VINES, s.isDoVinesSpread(), server);
        rules.set(GameRules.ENDER_PEARLS_VANISH_ON_DEATH, s.isEnderPearlsVanishOnDeath(), server);

        // Integer rules
        setInt(rules, GameRules.RANDOM_TICK_SPEED, s.getRandomTickSpeed(), server);
        setInt(rules, GameRules.RESPAWN_RADIUS, s.getSpawnRadius(), server);
        setInt(rules, GameRules.MAX_ENTITY_CRAMMING, s.getMaxEntityCramming(), server);
        setInt(rules, GameRules.MAX_COMMAND_SEQUENCE_LENGTH, s.getMaxCommandChainLength(), server);
        setInt(rules, GameRules.MAX_COMMAND_FORKS, s.getMaxCommandForkCount(), server);
        setInt(rules, GameRules.MAX_BLOCK_MODIFICATIONS, s.getCommandModificationBlockLimit(), server);
        setInt(rules, GameRules.PLAYERS_NETHER_PORTAL_DEFAULT_DELAY, s.getPlayersNetherPortalDefaultDelay(), server);
        setInt(rules, GameRules.PLAYERS_NETHER_PORTAL_CREATIVE_DELAY, s.getPlayersNetherPortalCreativeDelay(), server);
        setInt(rules, GameRules.PLAYERS_SLEEPING_PERCENTAGE, s.getPlayersSleepingPercentage(), server);
        setInt(rules, GameRules.MAX_SNOW_ACCUMULATION_HEIGHT, s.getSnowAccumulationHeight(), server);
        if (s.getSpawnChunkRadius() != LEGACY_SPAWN_CHUNK_RADIUS_DEFAULT) {
            warnSpawnChunkRadiusIgnored();
        }
    }

    // Only applies fields explicitly set in YAML (non-null). Unset fields keep preset values.
    private static void applyFromWorldPresetConfig(GameRules rules, WorldPresetConfig.GameRules dc, MinecraftServer server) {
        // Boolean overrides — null means "not specified, keep preset value"
        if (dc.DoFireTick != null) setFireTick(rules, dc.DoFireTick, server);
        if (dc.MobGriefing != null) rules.set(GameRules.MOB_GRIEFING, dc.MobGriefing, server);
        if (dc.KeepInventory != null) rules.set(GameRules.KEEP_INVENTORY, dc.KeepInventory, server);
        if (dc.DoMobSpawning != null) rules.set(GameRules.SPAWN_MOBS, dc.DoMobSpawning, server);
        if (dc.DoMobLoot != null) rules.set(GameRules.MOB_DROPS, dc.DoMobLoot, server);
        if (dc.DoTileDrops != null) rules.set(GameRules.BLOCK_DROPS, dc.DoTileDrops, server);
        if (dc.DoEntityDrops != null) rules.set(GameRules.ENTITY_DROPS, dc.DoEntityDrops, server);
        if (dc.CommandBlockOutput != null) rules.set(GameRules.COMMAND_BLOCK_OUTPUT, dc.CommandBlockOutput, server);
        if (dc.NaturalRegeneration != null) rules.set(GameRules.NATURAL_HEALTH_REGENERATION, dc.NaturalRegeneration, server);
        if (dc.DoDaylightCycle != null) rules.set(GameRules.ADVANCE_TIME, dc.DoDaylightCycle, server);
        if (dc.LogAdminCommands != null) rules.set(GameRules.LOG_ADMIN_COMMANDS, dc.LogAdminCommands, server);
        if (dc.ShowDeathMessages != null) rules.set(GameRules.SHOW_DEATH_MESSAGES, dc.ShowDeathMessages, server);
        if (dc.SendCommandFeedback != null) rules.set(GameRules.SEND_COMMAND_FEEDBACK, dc.SendCommandFeedback, server);
        if (dc.SpectatorsGenerateChunks != null) rules.set(GameRules.SPECTATORS_GENERATE_CHUNKS, dc.SpectatorsGenerateChunks, server);
        if (dc.DisableElytraMovementCheck != null) rules.set(GameRules.ELYTRA_MOVEMENT_CHECK, !dc.DisableElytraMovementCheck, server);
        if (dc.DoWeatherCycle != null) rules.set(GameRules.ADVANCE_WEATHER, dc.DoWeatherCycle, server);
        if (dc.DoLimitedCrafting != null) rules.set(GameRules.LIMITED_CRAFTING, dc.DoLimitedCrafting, server);
        if (dc.AnnounceAdvancements != null) rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, dc.AnnounceAdvancements, server);
        if (dc.DisableRaids != null) rules.set(GameRules.RAIDS, !dc.DisableRaids, server);
        if (dc.DoInsomnia != null) rules.set(GameRules.SPAWN_PHANTOMS, dc.DoInsomnia, server);
        if (dc.DrowningDamage != null) rules.set(GameRules.DROWNING_DAMAGE, dc.DrowningDamage, server);
        if (dc.FallDamage != null) rules.set(GameRules.FALL_DAMAGE, dc.FallDamage, server);
        if (dc.FireDamage != null) rules.set(GameRules.FIRE_DAMAGE, dc.FireDamage, server);
        if (dc.DoPatrolSpawning != null) rules.set(GameRules.SPAWN_PATROLS, dc.DoPatrolSpawning, server);
        if (dc.DoTraderSpawning != null) rules.set(GameRules.SPAWN_WANDERING_TRADERS, dc.DoTraderSpawning, server);
        if (dc.ForgiveDeadPlayers != null) rules.set(GameRules.FORGIVE_DEAD_PLAYERS, dc.ForgiveDeadPlayers, server);
        if (dc.UniversalAnger != null) rules.set(GameRules.UNIVERSAL_ANGER, dc.UniversalAnger, server);
        if (dc.ProjectilesCanBreakBlocks != null) rules.set(GameRules.PROJECTILES_CAN_BREAK_BLOCKS, dc.ProjectilesCanBreakBlocks, server);
        if (dc.ReducedDebugInfo != null) rules.set(GameRules.REDUCED_DEBUG_INFO, dc.ReducedDebugInfo, server);
        if (dc.DoImmediateRespawn != null) rules.set(GameRules.IMMEDIATE_RESPAWN, dc.DoImmediateRespawn, server);
        if (dc.FreezeDamage != null) rules.set(GameRules.FREEZE_DAMAGE, dc.FreezeDamage, server);
        if (dc.DoWardenSpawning != null) rules.set(GameRules.SPAWN_WARDENS, dc.DoWardenSpawning, server);
        if (dc.BlockExplosionDropDecay != null) rules.set(GameRules.BLOCK_EXPLOSION_DROP_DECAY, dc.BlockExplosionDropDecay, server);
        if (dc.MobExplosionDropDecay != null) rules.set(GameRules.MOB_EXPLOSION_DROP_DECAY, dc.MobExplosionDropDecay, server);
        if (dc.TntExplosionDropDecay != null) rules.set(GameRules.TNT_EXPLOSION_DROP_DECAY, dc.TntExplosionDropDecay, server);
        if (dc.WaterSourceConversion != null) rules.set(GameRules.WATER_SOURCE_CONVERSION, dc.WaterSourceConversion, server);
        if (dc.LavaSourceConversion != null) rules.set(GameRules.LAVA_SOURCE_CONVERSION, dc.LavaSourceConversion, server);
        if (dc.GlobalSoundEvents != null) rules.set(GameRules.GLOBAL_SOUND_EVENTS, dc.GlobalSoundEvents, server);
        if (dc.DoVinesSpread != null) rules.set(GameRules.SPREAD_VINES, dc.DoVinesSpread, server);
        if (dc.EnderPearlsVanishOnDeath != null) rules.set(GameRules.ENDER_PEARLS_VANISH_ON_DEATH, dc.EnderPearlsVanishOnDeath, server);
        // Integer overrides
        if (dc.RandomTickSpeed != null) setInt(rules, GameRules.RANDOM_TICK_SPEED, dc.RandomTickSpeed, server);
        if (dc.SpawnRadius != null) setInt(rules, GameRules.RESPAWN_RADIUS, dc.SpawnRadius, server);
        if (dc.MaxEntityCramming != null) setInt(rules, GameRules.MAX_ENTITY_CRAMMING, dc.MaxEntityCramming, server);
        if (dc.MaxCommandChainLength != null) setInt(rules, GameRules.MAX_COMMAND_SEQUENCE_LENGTH, dc.MaxCommandChainLength, server);
        if (dc.MaxCommandForkCount != null) setInt(rules, GameRules.MAX_COMMAND_FORKS, dc.MaxCommandForkCount, server);
        if (dc.CommandModificationBlockLimit != null) setInt(rules, GameRules.MAX_BLOCK_MODIFICATIONS, dc.CommandModificationBlockLimit, server);
        if (dc.PlayersNetherPortalDefaultDelay != null) setInt(rules, GameRules.PLAYERS_NETHER_PORTAL_DEFAULT_DELAY, dc.PlayersNetherPortalDefaultDelay, server);
        if (dc.PlayersNetherPortalCreativeDelay != null) setInt(rules, GameRules.PLAYERS_NETHER_PORTAL_CREATIVE_DELAY, dc.PlayersNetherPortalCreativeDelay, server);
        if (dc.PlayersSleepingPercentage != null) setInt(rules, GameRules.PLAYERS_SLEEPING_PERCENTAGE, dc.PlayersSleepingPercentage, server);
        if (dc.SnowAccumulationHeight != null) setInt(rules, GameRules.MAX_SNOW_ACCUMULATION_HEIGHT, dc.SnowAccumulationHeight, server);
        if (dc.SpawnChunkRadius != null) warnSpawnChunkRadiusIgnored();
    }

    // doFireTick became fire_spread_radius_around_player: false -> 0 (no spread), true -> 128 (the old default behavior).
    private static void setFireTick(GameRules rules, boolean doFireTick, MinecraftServer server) {
        rules.set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, doFireTick ? FIRE_TICK_RADIUS : 0, server);
    }

    // 26.x integer rules carry a valid range (their codec rejects values outside it); clamp like GameRuleRegistryFix does.
    private static void setInt(GameRules rules, GameRule<Integer> rule, int value, MinecraftServer server) {
        int clamped = clampToRange(rule, value);
        if (clamped != value) {
            OTGLog.warn("GameRule {} value {} is out of range, using {}", rule.getIdentifier(), value, clamped);
        }
        rules.set(rule, clamped, server);
    }

    private static int clampToRange(GameRule<?> rule, int value) {
        if (rule.argument() instanceof IntegerArgumentType range) {
            return Mth.clamp(value, range.getMinimum(), range.getMaximum());
        }
        return value;
    }

    private static void warnSpawnChunkRadiusIgnored() {
        OTGLog.warn("GameRule SpawnChunkRadius no longer exists in this Minecraft version and is ignored");
    }

    /**
     * Serializes a GameRules instance to a map for persistence, keyed by rule id (e.g. "minecraft:keep_inventory").
     */
    public static Map<String, Object> toMap(GameRules rules) {
        Map<String, Object> map = new LinkedHashMap<>();
        rules.availableRules()
            .sorted((a, b) -> a.getIdentifier().compareTo(b.getIdentifier()))
            .forEach(rule -> map.put(rule.getIdentifier().toString(), toPersistedValue(rules, rule)));
        return map;
    }

    private static <T> Object toPersistedValue(GameRules rules, GameRule<T> rule) {
        T value = rules.get(rule);
        return value instanceof Boolean || value instanceof Integer ? value : rule.serialize(value);
    }

    /**
     * Deserializes a GameRules instance from a persisted map.
     * Accepts both 26.x rule ids and the pre-26.1 rule names older OTG versions persisted.
     * Unknown or invalid entries keep their vanilla default. Returns vanilla defaults if data is corrupt.
     */
    public static GameRules fromMap(Map<String, Object> map) {
        try {
            GameRules rules = newDefaultRules();
            int migrated = 0;
            for (var entry : map.entrySet()) {
                String key = entry.getKey();
                String raw = String.valueOf(entry.getValue());
                String legacyId = LEGACY_RULE_IDS.get(key);
                if (legacyId != null) {
                    String value = LEGACY_INVERTED.contains(key) ? String.valueOf(!Boolean.parseBoolean(raw)) : raw;
                    setFromString(rules, Identifier.withDefaultNamespace(legacyId), value);
                    migrated++;
                } else if (LEGACY_DROPPED.contains(key)) {
                    migrated++;
                } else {
                    Identifier id = Identifier.tryParse(key);
                    if (id != null) {
                        setFromString(rules, id, raw);
                    }
                }
            }
            if (map.containsKey("doFireTick")) {
                // GameRuleRegistryFix: doFireTick=false -> 0, allowFireTicksAwayFromPlayer=true -> -1 (unlimited), else 128
                boolean doFireTick = Boolean.parseBoolean(String.valueOf(map.get("doFireTick")));
                boolean awayFromPlayer = Boolean.parseBoolean(String.valueOf(map.getOrDefault("allowFireTicksAwayFromPlayer", "false")));
                rules.set(GameRules.FIRE_SPREAD_RADIUS_AROUND_PLAYER, !doFireTick ? 0 : awayFromPlayer ? -1 : FIRE_TICK_RADIUS, null);
            }
            if (migrated > 0) {
                OTGLog.info("Migrated {} pre-26.1 GameRule entries from storage", migrated);
            }
            return rules;
        } catch (Exception e) {
            OTGLog.error("Failed to deserialize GameRules from storage, using vanilla defaults: {}", e.getMessage());
            return newDefaultRules();
        }
    }

    private static void setFromString(GameRules rules, Identifier id, String raw) {
        GameRule<?> rule = BuiltInRegistries.GAME_RULE.getValue(id);
        if (rule != null) {
            setFromString(rules, rule, raw);
        }
    }

    private static <T> void setFromString(GameRules rules, GameRule<T> rule, String raw) {
        String value = raw;
        if (rule.argument() instanceof IntegerArgumentType) {
            try {
                value = String.valueOf(clampToRange(rule, Integer.parseInt(raw)));
            } catch (NumberFormatException ignored) {
                // left as-is; deserialize() rejects it below
            }
        }
        Optional<T> parsed = rule.deserialize(value).result();
        if (parsed.isPresent()) {
            rules.set(rule, parsed.get(), null);
        } else {
            OTGLog.warn("Ignoring invalid stored value '{}' for GameRule {}", raw, rule.getIdentifier());
        }
    }
}
