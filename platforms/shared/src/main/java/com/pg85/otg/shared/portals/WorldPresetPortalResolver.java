package com.pg85.otg.shared.portals;

import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.config.dimensions.WorldPresetConfig.OTGDimension;
import com.pg85.otg.config.io.ConfigReadLocation;
import com.pg85.otg.exceptions.InvalidConfigException;
import com.pg85.otg.exceptions.UnresolvedMaterialException;
import com.pg85.otg.interfaces.IMaterialReader;
import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.dimensions.DimensionManager;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.materials.LocalMaterialData;

import org.jspecify.annotations.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Resolves WorldPreset YAML portal overrides and gating.
 * R1: YAML dimension entry portal fields override DimensionPreset defaults.
 * R2: Only dimension presets listed in the active YAML get portals.
 */
public final class WorldPresetPortalResolver {

    private WorldPresetPortalResolver() {}

    /**
     * Returns the active WorldPresetConfig, or null if none is active
     * (no YAML detected, or DimensionManager not yet initialized).
     */
    public static @Nullable WorldPresetConfig getActiveWorldPreset() {
        DimensionManager manager = OTGCommandRegistrar.getDimensionManager();
        if (manager == null) return null;
        return manager.getActiveWorldPresetConfig();
    }

    /**
     * Returns the set of preset folder names referenced by the active WorldPreset YAML.
     * Null means no gating (all presets allowed — backward compat when no YAML is active).
     */
    public static @Nullable Set<String> getAllowedPresetFolders(@Nullable WorldPresetConfig config) {
        if (config == null) return null;

        Set<String> allowed = new HashSet<>();
        if (config.Overworld != null && config.Overworld.PresetFolderName != null) {
            allowed.add(config.Overworld.PresetFolderName);
        }
        if (config.Nether != null && config.Nether.PresetFolderName != null) {
            allowed.add(config.Nether.PresetFolderName);
        }
        if (config.End != null && config.End.PresetFolderName != null) {
            allowed.add(config.End.PresetFolderName);
        }
        if (config.Dimensions != null) {
            for (OTGDimension dim : config.Dimensions) {
                if (dim.PresetFolderName != null) {
                    allowed.add(dim.PresetFolderName);
                }
            }
        }
        return allowed;
    }

    /**
     * Finds the OTGDimension entry in the WorldPreset config that matches the given
     * preset folder name. Searches custom Dimensions first, then Nether, End, Overworld.
     * Portal settings on Overworld are typically irrelevant (portals go TO custom dims,
     * not to the overworld), but we still check it as a fallback.
     */
    public static @Nullable OTGDimension findDimensionEntry(WorldPresetConfig config, String presetFolderName) {
        if (config.Dimensions != null) {
            for (OTGDimension dim : config.Dimensions) {
                if (presetFolderName.equals(dim.PresetFolderName)) {
                    return dim;
                }
            }
        }
        if (config.Nether != null && presetFolderName.equals(config.Nether.PresetFolderName)) {
            return config.Nether;
        }
        if (config.End != null && presetFolderName.equals(config.End.PresetFolderName)) {
            return config.End;
        }
        if (config.Overworld != null && presetFolderName.equals(config.Overworld.PresetFolderName)) {
            return config.Overworld;
        }
        return null;
    }

    /**
     * Reads the portal block overrides of every dimension entry once, when the WorldPreset loads. An id that does
     * not resolve is reported once under the YAML file and left out; an entry left with no block has no override.
     */
    public static Map<OTGDimension, ArrayList<LocalMaterialData>> readPortalBlocks(WorldPresetConfig config, @Nullable Path file,
            IMaterialReader reader) {
        Map<OTGDimension, ArrayList<LocalMaterialData>> result = new IdentityHashMap<>();
        String fileLabel = file != null ? file.toString() : String.valueOf(config.DisplayName);
        List<OTGDimension> entries = new ArrayList<>();
        Collections.addAll(entries, config.Overworld, config.Nether, config.End);
        if (config.Dimensions != null) {
            entries.addAll(config.Dimensions);
        }
        for (OTGDimension entry : entries) {
            if (entry == null) continue;
            ArrayList<LocalMaterialData> blocks = parsePortalBlocks(entry.PortalBlocks, fileLabel, reader);
            if (blocks != null) {
                result.put(entry, blocks);
            }
        }
        return result;
    }

    /**
     * The portal blocks the entry overrides, or null for "no override, use the DimensionPreset default".
     */
    public static @Nullable ArrayList<LocalMaterialData> portalBlocksOf(OTGDimension entry) {
        DimensionManager manager = OTGCommandRegistrar.getDimensionManager();
        return manager == null ? null : manager.getActivePortalBlocks(entry);
    }

    private static @Nullable ArrayList<LocalMaterialData> parsePortalBlocks(@Nullable String portalBlocksStr, String fileLabel,
            IMaterialReader reader) {
        if (portalBlocksStr == null || portalBlocksStr.isBlank()) return null;

        ArrayList<LocalMaterialData> blocks = new ArrayList<>();
        Object previousLocation = ConfigReadLocation.enter(fileLabel, -1);
        try {
            for (String part : portalBlocksStr.split(",")) {
                String trimmed = part.trim();
                if (trimmed.isEmpty()) continue;
                try {
                    LocalMaterialData material = reader.readMaterial(trimmed);
                    if (material != null) {
                        blocks.add(material);
                    }
                } catch (UnresolvedMaterialException e) {
                    // Reported by the reader, once per file and id.
                } catch (InvalidConfigException e) {
                    OTGLog.warn("Failed to parse portal block '{}' in {}: {}", trimmed, fileLabel, e.getMessage());
                }
            }
        } finally {
            ConfigReadLocation.restore(previousLocation);
        }
        return blocks.isEmpty() ? null : blocks;
    }

    public static boolean hasOverride(@Nullable String value) {
        return value != null && !value.isBlank();
    }
}
