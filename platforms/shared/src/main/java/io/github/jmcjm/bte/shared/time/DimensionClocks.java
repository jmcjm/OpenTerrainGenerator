package io.github.jmcjm.bte.shared.time;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A time for every dimension on Fabric and NeoForge; Paper has it already. Each dimension gets a clock manager with all
 * clocks of the game, saved in its own folder in the file that Paper uses too. The overworld keeps the one of the
 * server. A dimension whose type names no clock, such as the Nether, follows the overworld until a time group takes it in.
 * A world that starts without a dimension of BTE stays as Minecraft makes it: all its dimensions follow the server.
 * The client needs no mod: it gets the clocks of the dimension it is in, under the names it knows.
 */
public final class DimensionClocks {

    /** Implemented by {@code ServerLevel}. */
    public interface Owner {
        /** The clock manager of this dimension, made now if it follows the overworld. */
        ServerClockManager bte$ownClocks();

        /** Whether this dimension had no clocks of its own before this session. */
        boolean bte$hasNewClocks();
    }

    /** Implemented by {@code ServerClockManager} and its clocks. */
    public interface Owned {
        void bte$setLevel(ServerLevel level);
    }

    private DimensionClocks() {}

    /** The answer never changes for a level: a dimension made by command counts for the other ones from the next start on. */
    public static boolean hasOwnTime(ServerLevel level) {
        return level.dimension() != Level.OVERWORLD && level.dimensionType().defaultClock().isPresent()
                && (isOfBTE(level.dimension(), level.getChunkSource().getGenerator()) || startedWithBTE(level.getServer()));
    }

    /** Whether the world had a dimension of BTE when the server started. All dimensions of a recognised WorldPreset count. */
    private static boolean startedWithBTE(MinecraftServer server) {
        return server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).entrySet().stream()
                .anyMatch(stem -> isOfBTE(stem.getKey(), stem.getValue().generator()));
    }

    private static boolean isOfBTE(ResourceKey<?> dimension, ChunkGenerator generator) {
        return generator instanceof SharedBTEChunkGenerator || Constants.MOD_ID_SHORT.equals(dimension.identifier().getNamespace());
    }

    public static boolean areSeparate(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.clockManager() != server.clockManager()) return true;
        }
        return false;
    }

    /**
     * Up to alpha-1.3 only the {@code advance_time} of the overworld had an effect, so the one of another dimension may
     * say something that never was true. A dimension that gets its clocks in an older world goes on as it was.
     */
    public static void takeOverRule(MinecraftServer server) {
        if (server.overworld().getGameTime() == 0) return;
        boolean advances = server.overworld().getGameRules().get(GameRules.ADVANCE_TIME);
        for (ServerLevel level : server.getAllLevels()) {
            if (((Owner) level).bte$hasNewClocks() && level.getGameRules().get(GameRules.ADVANCE_TIME) != advances) {
                GameInternals.setLevelGameRule(level, GameRules.ADVANCE_TIME, advances);
            }
        }
    }

    /**
     * Called before the first dimension of BTE is made in a world whose dimensions follow the server. Times from an
     * earlier dimension of BTE, or from Paper, would come back at the next start.
     */
    public static void forgetOldTimes(MinecraftServer server) {
        if (areSeparate(server)) return;
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension() == Level.OVERWORLD) continue;
            Path data = DimensionType.getStorageFolder(level.dimension(), server.getWorldPath(LevelResource.ROOT)).resolve("data");
            for (Identifier id : List.of(ServerClockManager.TYPE.id(), OwnTimeRules.FILE)) {
                Path file = id.withSuffix(".dat").resolveAgainst(data);
                try {
                    Files.deleteIfExists(file);
                } catch (IOException e) {
                    BTELog.warn("Could not delete the old time of {}, {}: {}", level.dimension().identifier(), file, e.getMessage());
                }
            }
        }
    }

    /** Reads the clocks of a dimension. One that has none saved starts with the present time of the overworld. */
    public static ServerClockManager open(ServerLevel level) {
        MinecraftServer server = level.getServer();
        SavedDataStorage storage = level.getDataStorage();
        ServerClockManager saved = storage.get(ServerClockManager.TYPE);
        ServerClockManager clocks = saved != null ? saved : ServerClockManager.TYPE.constructor().get();
        ((Owned) clocks).bte$setLevel(level);
        clocks.init(server);
        GameInternals.clocks(clocks).values().forEach(clock -> ((Owned) clock).bte$setLevel(level));
        if (saved == null) {
            server.clockManager().packState().clocks().forEach((definition, state) -> clocks.getInstance(definition).loadFrom(state));
            storage.set(ServerClockManager.TYPE, clocks);
        }
        return clocks;
    }

    /** The server ticks the clocks of the overworld itself. */
    public static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            ServerClockManager clocks = level.clockManager();
            if (clocks != server.clockManager()) {
                clocks.tick();
            }
        }
    }

    /** Sends {@code clocks} to the players in the dimensions that follow them. */
    public static void send(MinecraftServer server, ServerClockManager clocks) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.clockManager() == clocks) {
                level.players().forEach(DimensionClocks::send);
            }
        }
    }

    public static void send(ServerPlayer player) {
        player.connection.send(player.level().clockManager().createFullSyncPacket());
    }
}
