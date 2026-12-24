package com.pg85.otg.shared.dimensions;

import com.pg85.otg.config.settings.preset.SpawnSettings;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelData;
import org.jspecify.annotations.Nullable;

/** The {@code FixedSpawnPoint}, {@code SpawnPointX/Y/Z} and {@code SpawnPointAngle} settings of a preset. */
public final class FixedSpawnPoint {

    private FixedSpawnPoint() {}

    /** The position the preset sets, or null without {@code FixedSpawnPoint: true}. */
    public static @Nullable BlockPos position(DimensionPreset preset) {
        SpawnSettings settings = preset.getConfig().getSpawnSettings();
        return settings.isSpawnPointSet()
                ? new BlockPos(settings.getSpawnPointX(), settings.getSpawnPointY(), settings.getSpawnPointZ()) : null;
    }

    /** The spawn point the preset of {@code level} sets, or null when it sets none. */
    public static LevelData.@Nullable RespawnData of(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof SharedOTGChunkGenerator generator)) {
            return null;
        }
        BlockPos position = position(generator.getPreset());
        if (position == null) {
            return null;
        }
        // Vanilla puts players on the surface; the height counts where it finds none, and for the compass.
        return LevelData.RespawnData.of(level.dimension(), position.atY(Math.clamp(position.getY(), level.getMinY(), level.getMaxY())),
                generator.getPreset().getConfig().getSpawnSettings().getSpawnPointAngle(), 0);
    }

    /** The spawn point of a new world, or null when vanilla has to search for one. */
    public static LevelData.@Nullable RespawnData forNewWorld(ServerLevel level) {
        LevelData.RespawnData spawn = of(level);
        if (spawn != null) {
            OTGLog.info(LogCategory.MAIN, "Spawn point of {} set to {}, angle {}, as in the preset",
                    level.dimension().identifier(), spawn.pos().toShortString(), spawn.yaw());
        }
        return spawn;
    }

    /**
     * Where players arrive in {@code level}: the server's respawn point in its own dimension, where /setworldspawn may
     * have moved it, and the preset's fixed spawn point in every other one.
     */
    public static LevelData.RespawnData arrivalPoint(ServerLevel level) {
        LevelData.RespawnData world = level.getRespawnData();
        LevelData.RespawnData fixed = world.dimension().equals(level.dimension()) ? null : of(level);
        return fixed != null ? fixed : world;
    }
}
