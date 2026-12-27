package io.github.jmcjm.bte.shared.gamerules;

import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds per-dimension GameRules. The mixin on ServerLevel.getGameRules()
 * dispatches here for BTE dimensions.
 */
public final class GameRuleManager {
    private static final Map<ResourceKey<Level>, GameRules> dimensionRules = new ConcurrentHashMap<>();

    private GameRuleManager() {}

    public static @Nullable GameRules getGameRules(ResourceKey<Level> dimension) {
        return dimensionRules.get(dimension);
    }

    public static void register(ResourceKey<Level> dimension, GameRules rules) {
        dimensionRules.put(dimension, rules);
        BTELog.info("Registered custom GameRules for dimension {}", dimension.identifier());
    }

    /** Takes rules read from BTE's storage, which {@link #register} set in an earlier session. */
    public static void restore(ResourceKey<Level> dimension, Map<String, Object> stored) {
        register(dimension, GameRuleApplier.fromMap(stored));
    }

    /** Called when the rules of a dimension were written to BTE's storage. Only Paper has to remember that. */
    public static void stored(ResourceKey<Level> dimension, Map<String, Object> stored) {
    }

    public static void unregister(ResourceKey<Level> dimension) {
        if (dimensionRules.remove(dimension) != null) {
            BTELog.info("Unregistered custom GameRules for dimension {}", dimension.identifier());
        }
    }

    public static boolean hasCustomRules(ResourceKey<Level> dimension) {
        return dimensionRules.containsKey(dimension);
    }

    public static void clear() {
        int count = dimensionRules.size();
        dimensionRules.clear();
        if (count > 0) {
            BTELog.info("Cleared {} dimension GameRules entries", count);
        }
    }
}
