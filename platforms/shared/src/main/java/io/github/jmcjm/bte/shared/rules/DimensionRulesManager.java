package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The {@link DimensionRules} of the running server. They are read from the presets and the WorldPreset at every start,
 * so they also change in worlds that exist already. A dimension that sets nothing has no entry.
 */
public final class DimensionRulesManager {
    private static Map<ResourceKey<Level>, DimensionRules> rules = Map.of();
    private static boolean hasGravity;
    private static boolean hasVisitRules;
    private static final Set<String> reported = new HashSet<>();

    private DimensionRulesManager() {}

    /** Reads the rules of all dimensions that are loaded. */
    public static void load(MinecraftServer server, @Nullable WorldPresetConfig world) {
        Map<ResourceKey<Level>, DimensionRules> loaded = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            DimensionRules found = read(level, world);
            if (found.changesAnything()) {
                loaded.put(level.dimension(), found);
            }
        }
        rules = Map.copyOf(loaded);
        boolean hadGravity = hasGravity;
        hasGravity = loaded.values().stream().anyMatch(found -> found.gravity() != 1);
        hasVisitRules = loaded.values().stream().anyMatch(DimensionRules::hasVisitRules);
        if (hadGravity && !hasGravity) {
            // The players of a deleted dimension stand in another one and still have its gravity.
            DimensionGravity.tick(server);
        }
        rules.forEach((dimension, found) -> {
            report(server, dimension, "DimensionBelow", found.below());
            report(server, dimension, "DimensionAbove", found.above());
        });
    }

    private static DimensionRules read(ServerLevel level, @Nullable WorldPresetConfig world) {
        WorldPresetConfig.BTEDimension entry = world == null ? null : entry(level.dimension(), world);
        // As for the GameRules: the world-level block counts for the dimensions that the WorldPreset describes.
        boolean isDescribed = entry != null && (entry.hasPreset() || entry.isNonBTE());
        return DimensionRules.of(level.dimension().identifier().toString(),
                level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator ? generator.getPreset().getConfig() : null,
                level.getMinY(), level.getMaxY() + 1, level.registryAccess(),
                isDescribed ? world.DimensionRules : null, isDescribed ? entry.DimensionRules : null);
    }

    private static WorldPresetConfig.@Nullable BTEDimension entry(ResourceKey<Level> dimension, WorldPresetConfig world) {
        if (dimension == Level.OVERWORLD) return world.Overworld;
        if (dimension == Level.NETHER) return world.Nether;
        if (dimension == Level.END) return world.End;
        if (world.Dimensions == null) return null;
        return world.Dimensions.stream().filter(entry -> {
            String name = entry.hasPreset() ? entry.PresetFolderName : entry.DimensionName;
            return name != null && dimension.equals(DimensionKeys.bte(DimensionNameUtils.normalizeName(name)));
        }).findFirst().orElse(null);
    }

    private static void report(MinecraftServer server, ResourceKey<Level> dimension, String setting, @Nullable String name) {
        if (name != null && DimensionTravel.find(server, name) == null && reported.add(dimension.identifier() + setting)) {
            BTELog.warn("{} of {} is {}, and this world has no such dimension. Nothing happens there until it has one",
                    setting, dimension.identifier(), name);
        }
    }

    public static @Nullable DimensionRules get(ResourceKey<Level> dimension) {
        return rules.get(dimension);
    }

    static boolean hasVisitRules() {
        return hasVisitRules;
    }

    public static boolean canPlayersBreak(Level level) {
        DimensionRules found = rules.get(level.dimension());
        return found == null || found.canPlayersBreak();
    }

    public static boolean canPlayersPlace(Level level) {
        DimensionRules found = rules.get(level.dimension());
        return found == null || found.canPlayersPlace();
    }

    public static boolean canExplosionsBreak(Level level) {
        DimensionRules found = rules.get(level.dimension());
        return found == null || found.canExplosionsBreak();
    }

    public static void beforeLevelsTick(MinecraftServer server) {
        if (hasGravity) {
            DimensionGravity.tick(server);
        }
    }

    public static void afterLevelsTick(MinecraftServer server) {
        if (!rules.isEmpty()) {
            rules.forEach((dimension, found) -> DimensionTravel.tick(server, dimension, found));
        }
    }

    public static void clear() {
        rules = Map.of();
        hasGravity = hasVisitRules = false;
        reported.clear();
    }
}
