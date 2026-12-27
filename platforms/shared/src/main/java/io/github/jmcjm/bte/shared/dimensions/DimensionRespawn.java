package io.github.jmcjm.bte.shared.dimensions;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.portals.WorldPresetPortalResolver;
import net.minecraft.server.level.ServerLevel;

/** The {@code RespawnInDimension} setting of a WorldPreset. */
public final class DimensionRespawn {

    private DimensionRespawn() {}

    /** Whether a player without a respawn point of their own respawns in {@code level} after dying there. */
    public static boolean staysIn(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator gen)) return false;

        // Only override if YAML explicitly enables RespawnInDimension for this dimension
        WorldPresetConfig activeWorldPreset = WorldPresetPortalResolver.getActiveWorldPreset();
        if (activeWorldPreset == null) return false;

        String presetFolder = gen.getPreset() != null ? gen.getPreset().getFolderName() : null;
        WorldPresetConfig.BTEDimension dimEntry = WorldPresetPortalResolver.findDimensionEntry(activeWorldPreset, presetFolder);
        return dimEntry != null && Boolean.TRUE.equals(dimEntry.RespawnInDimension);
    }
}
