package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig.BTEDimension;
import io.github.jmcjm.bte.config.settings.preset.PortalColors;
import io.github.jmcjm.bte.config.settings.preset.PortalSettings;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.util.EntityTypeResolver;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Builds the list of portal destinations for the active world: every BTE DimensionPreset
 * (with YAML overrides and gating) plus non-BTE dimensions defined in the active
 * WorldPreset YAML (portal config comes solely from the YAML entry).
 *
 * Color collisions are resolved deterministically (sorted iteration + getNextColor), so
 * every caller sees the same effective color for a given target. Once every color is taken,
 * the remaining targets keep their configured color and add their dimension to the portal key.
 */
public final class PortalTargetResolver {

    // Defaults for non-BTE entries, mirroring PortalSettings setting defaults
    // (PortalMinWidth=2, PortalMaxWidth=21, PortalMinHeight=3, PortalMaxHeight=21).
    private static final int DEFAULT_MIN_WIDTH = 2;
    private static final int DEFAULT_MAX_WIDTH = 21;
    private static final int DEFAULT_MIN_HEIGHT = 3;
    private static final int DEFAULT_MAX_HEIGHT = 21;
    private static final String DEFAULT_IGNITION_SOURCE = "minecraft:flint_and_steel";

    // The targets are resolved for every use of a portal; an unknown mob is reported once.
    private static final Set<String> REPORTED_MOBS = ConcurrentHashMap.newKeySet();

    private static final Set<String> REPORTED_SHARED_COLORS = ConcurrentHashMap.newKeySet();

    private PortalTargetResolver() {}

    public static List<PortalTarget> resolveTargets() {
        return resolveTargets(WorldPresetPortalResolver.getActiveWorldPreset(),
                BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets());
    }

    static List<PortalTarget> resolveTargets(@Nullable WorldPresetConfig activeWorldPreset, Collection<DimensionPreset> installedPresets) {
        List<PortalTarget> targets = new ArrayList<>();
        Set<String> usedColors = new HashSet<>();

        Set<String> allowedPresets = WorldPresetPortalResolver.getAllowedPresetFolders(activeWorldPreset);

        List<DimensionPreset> presets = new ArrayList<>(installedPresets);
        presets.sort(Comparator.comparing(DimensionPreset::getFolderName));

        for (DimensionPreset preset : presets) {
            if (preset.getConfig() == null) continue;
            if (allowedPresets != null && !allowedPresets.contains(preset.getFolderName())) continue;

            PortalSettings portalSettings = preset.getConfig().getPortalSettings();
            if (portalSettings == null) continue;

            List<LocalMaterialData> frameBlocks = portalSettings.getPortalBlocks();
            String ignitionSource = portalSettings.getPortalIgnitionSource();
            String rawColor = portalSettings.getPortalColor();
            String mob = portalSettings.getPortalMob();

            if (activeWorldPreset != null) {
                BTEDimension dimEntry = WorldPresetPortalResolver.findDimensionEntry(activeWorldPreset, preset.getFolderName());
                if (dimEntry != null) {
                    ArrayList<LocalMaterialData> overrideBlocks = WorldPresetPortalResolver.portalBlocksOf(dimEntry);
                    if (overrideBlocks != null) {
                        frameBlocks = overrideBlocks;
                    }
                    if (WorldPresetPortalResolver.hasOverride(dimEntry.PortalColor)) {
                        rawColor = dimEntry.PortalColor;
                    }
                    if (WorldPresetPortalResolver.hasOverride(dimEntry.PortalIgnitionSource)) {
                        ignitionSource = dimEntry.PortalIgnitionSource;
                    }
                    if (WorldPresetPortalResolver.hasOverride(dimEntry.PortalMob)) {
                        mob = dimEntry.PortalMob;
                    }
                }
            }

            if (frameBlocks == null || frameBlocks.isEmpty()) continue;

            ResourceKey<Level> levelKey = DimensionKeys.bte(preset.getFolderName());
            targets.add(new PortalTarget(
                    levelKey,
                    preset.getFolderName(),
                    claimKey(rawColor, levelKey, usedColors),
                    frameBlocks,
                    ignitionSource,
                    portalSettings.getPortalMinWidth(),
                    portalSettings.getPortalMaxWidth(),
                    portalSettings.getPortalMinHeight(),
                    portalSettings.getPortalMaxHeight(),
                    mobType(mob, preset.getFolderName())
            ));
        }

        // Non-BTE dimensions from the active WorldPreset YAML (portal config = YAML only)
        if (activeWorldPreset != null && activeWorldPreset.Dimensions != null) {
            for (BTEDimension dim : activeWorldPreset.Dimensions) {
                if (!dim.isNonBTE()) continue;

                ArrayList<LocalMaterialData> frameBlocks = WorldPresetPortalResolver.portalBlocksOf(dim);
                if (frameBlocks == null) {
                    BTELog.info("Non-OTG dimension '{}' has no PortalBlocks — no OTG portal for it", dim.DimensionName);
                    continue;
                }

                String ignitionSource = WorldPresetPortalResolver.hasOverride(dim.PortalIgnitionSource)
                        ? dim.PortalIgnitionSource : DEFAULT_IGNITION_SOURCE;

                ResourceKey<Level> levelKey = DimensionKeys.bte(dim.DimensionName);
                targets.add(new PortalTarget(
                        levelKey,
                        null,
                        claimKey(dim.PortalColor, levelKey, usedColors),
                        frameBlocks,
                        ignitionSource,
                        DEFAULT_MIN_WIDTH,
                        DEFAULT_MAX_WIDTH,
                        DEFAULT_MIN_HEIGHT,
                        DEFAULT_MAX_HEIGHT,
                        mobType(dim.PortalMob, dim.DimensionName)
                ));
            }
        }

        reportSharedColors(targets);
        return targets;
    }

    /** The target a portal with {@code portalKey} leads to. A key that names a dimension means it whatever its color is now. */
    public static Optional<PortalTarget> findByPortalKey(String portalKey) {
        String normalized = DimensionNameUtils.normalizeColor(portalKey);
        String dimension = PortalTarget.dimensionOf(normalized);
        return resolveTargets().stream()
                .filter(t -> dimension == null ? t.portalKey().equals(normalized)
                        : t.levelKey().identifier().toString().equals(dimension))
                .findFirst();
    }

    public static Optional<PortalTarget> findByLevelKey(ResourceKey<Level> levelKey) {
        return resolveTargets().stream()
                .filter(t -> t.levelKey().equals(levelKey))
                .findFirst();
    }

    public static Optional<PortalTarget> findByPresetFolder(String presetFolderName) {
        return resolveTargets().stream()
                .filter(t -> presetFolderName.equals(t.presetFolderName()))
                .findFirst();
    }

    private static EntityType<?> mobType(@Nullable String mob, String dimension) {
        if (!WorldPresetPortalResolver.hasOverride(mob)) {
            return EntityTypes.ZOMBIFIED_PIGLIN;
        }
        return EntityTypeResolver.resolve(mob).orElseGet(() -> {
            if (REPORTED_MOBS.add(dimension + " " + mob)) {
                BTELog.warn("PortalMob '{}' of {} is not an entity type, using minecraft:zombified_piglin", mob, dimension);
            }
            return EntityTypes.ZOMBIFIED_PIGLIN;
        });
    }

    private static String claimKey(String rawColor, ResourceKey<Level> levelKey, Set<String> usedColors) {
        String color = DimensionNameUtils.normalizeColor(rawColor);
        // A portal block exists only for colors in PortalColors.COLORS. An unknown color
        // would silently resolve to the "default" block, whose own color then no longer
        // matches this target's color — breaking the teleport round-trip. Coerce + warn.
        if (!PortalColors.isValidColor(color)) {
            BTELog.warn("Invalid PortalColor '{}' — valid colors: {}. Using 'default'",
                rawColor, PortalColors.COLORS);
            color = PortalColors.COLORS.get(0);
        }
        if (usedColors.size() == PortalColors.COLORS.size()) {
            return PortalTarget.portalKey(color, levelKey);
        }
        while (usedColors.contains(color)) {
            color = PortalColors.getNextColor(color);
        }
        usedColors.add(color);
        return color;
    }

    private static void reportSharedColors(List<PortalTarget> targets) {
        String shared = targets.stream()
                .filter(t -> PortalTarget.dimensionOf(t.portalKey()) != null)
                .map(t -> t.levelKey().identifier() + " (" + PortalTarget.colorOf(t.portalKey()) + ")")
                .collect(Collectors.joining(", "));
        if (!shared.isEmpty() && REPORTED_SHARED_COLORS.add(shared)) {
            BTELog.info("{} dimensions have OTG portals and there are {} portal colors, so these share a color with another dimension: {}. Their portals still lead to the right one",
                    targets.size(), PortalColors.COLORS.size(), shared);
        }
    }
}
