package io.github.jmcjm.bte.shared.gamerules;

import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Paper version of the class of this name in {@code platforms/shared}. Paper has game rules per level and saves
 * them with it, so BTE's rules are written into the level once and the level's own rules are the live copy.
 */
public final class GameRuleManager {
    private static final NamespacedKey STORED_RULES = new NamespacedKey("otg", "stored_gamerules");
    private static final Set<ResourceKey<Level>> managed = ConcurrentHashMap.newKeySet();

    private GameRuleManager() {}

    /** The rules of a dimension BTE manages, or null for any other dimension. */
    public static @Nullable GameRules getGameRules(ResourceKey<Level> dimension) {
        ServerLevel level = managed.contains(dimension) ? MinecraftServer.getServer().getLevel(dimension) : null;
        return level != null ? level.getGameRules() : null;
    }

    public static void register(ResourceKey<Level> dimension, GameRules rules) {
        ServerLevel level = MinecraftServer.getServer().getLevel(dimension);
        if (level == null) {
            BTELog.warn("Dimension {} is not loaded, its GameRules are not applied", dimension.identifier());
            return;
        }
        apply(rules, level);
        managed.add(dimension);
        BTELog.info("Applied custom GameRules to dimension {}", dimension.identifier());
    }

    private static void apply(GameRules rules, ServerLevel level) {
        GameRules target = level.getGameRules();
        target.availableRules().forEach(rule -> copy(rules, target, rule, level));
    }

    private static <T> void copy(GameRules from, GameRules to, GameRule<T> rule, ServerLevel level) {
        T value = from.get(rule);
        if (!value.equals(to.get(rule))) {
            to.set(rule, value, level);
        }
    }

    /**
     * The level saves its rules itself, so they normally win over BTE's stored copy. The copy wins when it is not the one
     * this level last wrote: the world comes from the mod, or was back there, and the mod keeps its rules only in the copy.
     */
    public static void restore(ResourceKey<Level> dimension, Map<String, Object> stored) {
        ServerLevel level = MinecraftServer.getServer().getLevel(dimension);
        if (level == null) {
            return;
        }
        managed.add(dimension);
        if (!content(stored).equals(level.getWorld().getPersistentDataContainer().get(STORED_RULES, PersistentDataType.STRING))) {
            apply(GameRuleApplier.fromMap(stored), level);
            stored(dimension, stored);
            BTELog.info("Took over the GameRules of dimension {} from the mod", dimension.identifier());
        }
    }

    /** Remembers in the level what BTE's storage holds. The level saves it together with its rules. */
    public static void stored(ResourceKey<Level> dimension, Map<String, Object> stored) {
        ServerLevel level = MinecraftServer.getServer().getLevel(dimension);
        if (level != null) {
            level.getWorld().getPersistentDataContainer().set(STORED_RULES, PersistentDataType.STRING, content(stored));
        }
    }

    private static String content(Map<String, Object> stored) {
        return new TreeMap<>(stored).toString();
    }

    public static void unregister(ResourceKey<Level> dimension) {
        managed.remove(dimension);
    }

    public static boolean hasCustomRules(ResourceKey<Level> dimension) {
        return managed.contains(dimension);
    }

    public static void clear() {
        managed.clear();
    }
}
