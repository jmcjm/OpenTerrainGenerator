package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * A resolved portal destination: the dimension's level key plus the effective portal
 * configuration (DimensionPreset settings with WorldPreset YAML overrides for BTE
 * dimensions; YAML-only for non-BTE dimensions).
 *
 * @param portalKey what stands for this destination in the portal registry: its color, or "color|dimension id"
 *                  when another destination already has that color
 */
public record PortalTarget(
        ResourceKey<Level> levelKey,
        @Nullable String presetFolderName,
        String portalKey,
        List<LocalMaterialData> frameBlocks,
        String ignitionSource,
        int minWidth,
        int maxWidth,
        int minHeight,
        int maxHeight,
        EntityType<?> mob
) {
    static String portalKey(String color, ResourceKey<Level> levelKey) {
        return color + "|" + levelKey.identifier();
    }

    /** The color of the portal block that {@code portalKey} asks for. */
    public static String colorOf(String portalKey) {
        int separator = portalKey.indexOf('|');
        return separator < 0 ? portalKey : portalKey.substring(0, separator);
    }

    /** The id of the dimension in {@code portalKey}, or null when the color alone stands for it. */
    static @Nullable String dimensionOf(String portalKey) {
        int separator = portalKey.indexOf('|');
        return separator < 0 ? null : portalKey.substring(separator + 1);
    }

    /** True for dimensions backed by a non-BTE generator (no DimensionPreset). */
    public boolean isNonBTE() {
        return presetFolderName == null;
    }
}
