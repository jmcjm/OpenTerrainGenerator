package com.pg85.otg.shared.portals;

import com.pg85.otg.OTG;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.config.dimensions.WorldPresetConfig.OTGDimension;
import com.pg85.otg.config.settings.preset.PortalColors;
import com.pg85.otg.config.settings.preset.PortalSettings;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.dimensions.DimensionKeys;
import com.pg85.otg.shared.util.EntityTypeResolver;
import com.pg85.otg.util.DimensionNameUtils;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds the list of portal destinations for the active world: every OTG DimensionPreset
 * (with YAML overrides and gating) plus non-OTG dimensions defined in the active
 * WorldPreset YAML (portal config comes solely from the YAML entry).
 *
 * Color collisions are resolved deterministically (sorted iteration + getNextColor), so
 * every caller sees the same effective color for a given target.
 */
public final class PortalTargetResolver {

    // Defaults for non-OTG entries, mirroring PortalSettings setting defaults
    // (PortalMinWidth=2, PortalMaxWidth=21, PortalMinHeight=3, PortalMaxHeight=21).
    private static final int DEFAULT_MIN_WIDTH = 2;
    private static final int DEFAULT_MAX_WIDTH = 21;
    private static final int DEFAULT_MIN_HEIGHT = 3;
    private static final int DEFAULT_MAX_HEIGHT = 21;
    private static final String DEFAULT_IGNITION_SOURCE = "minecraft:flint_and_steel";

    // The targets are resolved for every use of a portal; an unknown mob is reported once.
    private static final Set<String> REPORTED_MOBS = ConcurrentHashMap.newKeySet();

    private PortalTargetResolver() {}

    public static List<PortalTarget> resolveTargets() {
        List<PortalTarget> targets = new ArrayList<>();
        List<String> usedColors = new ArrayList<>();

        WorldPresetConfig activeWorldPreset = WorldPresetPortalResolver.getActiveWorldPreset();
        Set<String> allowedPresets = WorldPresetPortalResolver.getAllowedPresetFolders(activeWorldPreset);

        List<DimensionPreset> presets = new ArrayList<>(OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets());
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
                OTGDimension dimEntry = WorldPresetPortalResolver.findDimensionEntry(activeWorldPreset, preset.getFolderName());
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

            targets.add(new PortalTarget(
                    DimensionKeys.otg(preset.getFolderName()),
                    preset.getFolderName(),
                    claimColor(rawColor, usedColors),
                    frameBlocks,
                    ignitionSource,
                    portalSettings.getPortalMinWidth(),
                    portalSettings.getPortalMaxWidth(),
                    portalSettings.getPortalMinHeight(),
                    portalSettings.getPortalMaxHeight(),
                    mobType(mob, preset.getFolderName())
            ));
        }

        // Non-OTG dimensions from the active WorldPreset YAML (portal config = YAML only)
        if (activeWorldPreset != null && activeWorldPreset.Dimensions != null) {
            for (OTGDimension dim : activeWorldPreset.Dimensions) {
                if (!dim.isNonOTG()) continue;

                ArrayList<LocalMaterialData> frameBlocks = WorldPresetPortalResolver.portalBlocksOf(dim);
                if (frameBlocks == null) {
                    OTGLog.info("Non-OTG dimension '{}' has no PortalBlocks — no OTG portal for it", dim.DimensionName);
                    continue;
                }

                String ignitionSource = WorldPresetPortalResolver.hasOverride(dim.PortalIgnitionSource)
                        ? dim.PortalIgnitionSource : DEFAULT_IGNITION_SOURCE;

                targets.add(new PortalTarget(
                        DimensionKeys.otg(dim.DimensionName),
                        null,
                        claimColor(dim.PortalColor, usedColors),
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

        return targets;
    }

    public static Optional<PortalTarget> findByColor(String portalColor) {
        String normalized = DimensionNameUtils.normalizeColor(portalColor);
        return resolveTargets().stream()
                .filter(t -> t.color().equals(normalized))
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
                OTGLog.warn("PortalMob '{}' of {} is not an entity type, using minecraft:zombified_piglin", mob, dimension);
            }
            return EntityTypes.ZOMBIFIED_PIGLIN;
        });
    }

    private static String claimColor(String rawColor, List<String> usedColors) {
        String color = DimensionNameUtils.normalizeColor(rawColor);
        // A portal block exists only for colors in PortalColors.COLORS. An unknown color
        // would silently resolve to the "default" block, whose own color then no longer
        // matches this target's color — breaking the teleport round-trip. Coerce + warn.
        if (!PortalColors.isValidColor(color)) {
            OTGLog.warn("Invalid PortalColor '{}' — valid colors: {}. Using 'default'",
                rawColor, PortalColors.COLORS);
            color = PortalColors.COLORS.get(0);
        }
        while (usedColors.contains(color)) {
            color = PortalColors.getNextColor(color);
        }
        usedColors.add(color);
        return color;
    }
}
