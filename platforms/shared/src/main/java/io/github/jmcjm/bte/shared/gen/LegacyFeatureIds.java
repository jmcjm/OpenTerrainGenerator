package io.github.jmcjm.bte.shared.gen;

import java.util.Map;

/**
 * Maps vanilla feature ids that existed in 1.21.1 and were renamed by a later
 * Minecraft version to their 26.3 id, so that .bc resources written for 1.21.1
 * (for example {@code Registry(minecraft:trees_birch_and_oak,VEGETAL_DECORATION)})
 * keep spawning their feature.
 *
 * Only renames are listed: removed or split features resolve to themselves, so the
 * caller's "not found" handling applies. The renamed ids are the same for configured
 * and placed features, so one map serves both registries.
 */
public final class LegacyFeatureIds {
    private static final String MINECRAFT_NAMESPACE = "minecraft:";

    private static final Map<String, String> RENAMED = Map.of(
        // 1.21.5: the plain variants were replaced by leaf litter ones.
        "oak_bees_0002", "oak_bees_0002_leaf_litter",
        "fancy_oak_bees_0002", "fancy_oak_bees_0002_leaf_litter",
        "trees_birch_and_oak", "trees_birch_and_oak_leaf_litter",
        // 26.1: identical simple_block of short grass under a new id.
        "single_piece_of_grass", "grass"
    );

    private LegacyFeatureIds() {
    }

    /**
     * @param id a feature id, with or without the {@code minecraft:} namespace
     * @return the 26.3 id for a renamed vanilla feature (always namespaced),
     * otherwise {@code id} unchanged
     */
    public static String resolve(String id) {
        if (id == null) {
            return null;
        }
        String path;
        if (id.startsWith(MINECRAFT_NAMESPACE)) {
            path = id.substring(MINECRAFT_NAMESPACE.length());
        } else if (id.indexOf(':') < 0) {
            path = id;
        } else {
            return id;
        }
        String renamed = RENAMED.get(path);
        return renamed != null ? MINECRAFT_NAMESPACE + renamed : id;
    }
}
