package io.github.jmcjm.bte.shared.dimensions;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** The parts of {@link PlatformDimensionHelper} that work the same on every platform. */
public abstract class BaseDimensionHelper implements PlatformDimensionHelper {

    @Override
    public Path getWorldPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT);
    }

    @Override
    public Path getDatapackPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR);
    }

    @Override
    public void teleportToOverworldSpawn(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        BlockPos spawn = overworld.getRespawnData().pos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
    }

    @Override
    public void teleportToDimension(ServerPlayer player, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.bte(dimensionName);
        ServerLevel level = player.level().getServer().getLevel(dimKey);
        if (level != null) {
            BlockPos safeSpawn = PlatformDimensionHelper.findSafeSpawn(level);
            player.teleportTo(level, safeSpawn.getX() + 0.5, safeSpawn.getY(), safeSpawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        } else {
            BTELog.warn("Cannot teleport to dimension {} - not loaded (server restart may be required)", dimensionName);
        }
    }

    @Override
    public List<ServerPlayer> getPlayersInDimension(MinecraftServer server, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.bte(dimensionName);
        ServerLevel level = server.getLevel(dimKey);
        if (level == null) {
            return List.of();
        }
        return level.players();
    }

    @Override
    public boolean isDimensionLoaded(MinecraftServer server, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.bte(dimensionName);
        return server.getLevel(dimKey) != null;
    }

    @Override
    public void purgeWorldData(MinecraftServer server, String name) throws Exception {
        Path dimensionFolder = getWorldPath(server)
                .resolve("dimensions")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve(name);

        if (Files.exists(dimensionFolder)) {
            Files.walk(dimensionFolder)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            BTELog.error("Failed to delete {}: {}", path, e.getMessage());
                        }
                    });
            BTELog.info("Purged world data for dimension {}", name);
        }
    }
}
