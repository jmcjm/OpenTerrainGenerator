package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks portal positions per (dimension, portal key) so the teleporter can reuse
 * the portal the player came from instead of scanning blocks (a sparse block
 * scan misses 1-block-thick portal planes). Every portal is created either by
 * ignition or by the teleporter, so both register here. Persisted through
 * {@link io.github.jmcjm.bte.dimensions.BTEWorldStorage} when the dimension manager
 * is available. The key is the portal's color, with the destination behind it when
 * several destinations share the color, see {@link PortalTarget#portalKey()}.
 */
public final class SharedPortalRegistry {

    private static final Map<String, List<BlockPos>> RUNTIME = new ConcurrentHashMap<>();

    private SharedPortalRegistry() {}

    private static String key(ResourceKey<Level> level, String portalKey) {
        return level.identifier() + "|" + portalKey.toLowerCase().trim();
    }

    /**
     * Registers the portal whose lowest row of portal blocks starts at {@code pos} and has {@code width} blocks in
     * {@code direction}, in place of any broken portal that is still registered in that row.
     */
    public static void register(ResourceKey<Level> level, String portalKey, BlockPos pos, Direction direction, int width) {
        for (Map.Entry<String, List<BlockPos>> entry : RUNTIME.entrySet()) {
            if (!entry.getKey().startsWith(key(level, ""))) continue;
            List<BlockPos> others = entry.getValue();
            synchronized (others) {
                for (int i = 0; i < width; i++) {
                    others.remove(pos.relative(direction, i));
                }
            }
        }
        List<BlockPos> positions = RUNTIME.computeIfAbsent(key(level, portalKey), k -> new ArrayList<>());
        synchronized (positions) {
            positions.add(pos.immutable());
        }
        persist();
    }

    public static void unregister(ResourceKey<Level> level, String portalKey, BlockPos pos) {
        List<BlockPos> positions = RUNTIME.get(key(level, portalKey));
        if (positions != null) {
            synchronized (positions) {
                positions.remove(pos);
            }
            persist();
        }
    }

    public static List<BlockPos> get(ResourceKey<Level> level, String portalKey) {
        List<BlockPos> positions = RUNTIME.get(key(level, portalKey));
        if (positions == null) {
            return List.of();
        }
        synchronized (positions) {
            return List.copyOf(positions);
        }
    }

    /** All positions known in a level, by portal key. */
    public static Map<String, List<BlockPos>> getAll(ResourceKey<Level> level) {
        String prefix = key(level, "");
        Map<String, List<BlockPos>> result = new HashMap<>();
        for (String key : RUNTIME.keySet()) {
            if (key.startsWith(prefix)) {
                String portalKey = key.substring(prefix.length());
                result.put(portalKey, get(level, portalKey));
            }
        }
        return result;
    }

    public static void load(Map<String, List<String>> stored) {
        RUNTIME.clear();
        for (var entry : stored.entrySet()) {
            List<BlockPos> positions = new ArrayList<>();
            for (String s : entry.getValue()) {
                String[] parts = s.split(",");
                if (parts.length == 3) {
                    try {
                        positions.add(new BlockPos(
                                Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            RUNTIME.put(entry.getKey(), positions);
        }
    }

    /** Forgets all portals of a level, e.g. when its dimension is deleted. */
    public static void removeLevel(ResourceKey<Level> level) {
        String prefix = level.identifier() + "|";
        if (RUNTIME.keySet().removeIf(k -> k.startsWith(prefix))) {
            persist();
        }
    }

    public static void clear() {
        RUNTIME.clear();
    }

    private static void persist() {
        DimensionManager manager = BTECommandRegistrar.getDimensionManager();
        if (manager == null) {
            return;
        }
        Map<String, List<String>> out = new ConcurrentHashMap<>();
        for (var entry : RUNTIME.entrySet()) {
            List<String> positions = new ArrayList<>();
            synchronized (entry.getValue()) {
                for (BlockPos pos : entry.getValue()) {
                    positions.add(pos.getX() + "," + pos.getY() + "," + pos.getZ());
                }
            }
            out.put(entry.getKey(), positions);
        }
        manager.persistPortals(out);
    }
}
