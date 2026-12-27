package io.github.jmcjm.bte.shared.commands;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.structures.bo4.Bo4PlotResult;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/** Looks for a place for a BO4 structure in land that is not generated yet, in short slices between the ticks of the server. */
final class Bo4SpawnSearch {
    private static final int MAX_RADIUS = 1000;
    private static final int MAX_SECONDS = 30;
    private static final long SLICE_NANOS = TimeUnit.MILLISECONDS.toNanos(20);
    // Minecraft makes a tick longer as long as tasks are waiting, so the next slice must not wait in its queue.
    private static final Executor PAUSE = CompletableFuture.delayedExecutor(50, TimeUnit.MILLISECONDS);

    private final CommandSourceStack source;
    private final ServerLevel level;
    private final LocalWorldGenRegion region;
    private final CustomStructureCache structures;
    private final BO4 bo4;
    private final ChunkCoordinate center;
    private final long start = System.nanoTime();

    private int radius = 1;
    private int offsetX = -1;
    private int offsetZ = -1;
    private int slices;
    private int busySlices;

    /** @param region any region of the level: plotting only asks it for the seed, the biomes and the bare terrain */
    Bo4SpawnSearch(CommandSourceStack source, ServerLevel level, LocalWorldGenRegion region, CustomStructureCache structures,
                   BO4 bo4, ChunkCoordinate center) {
        this.source = source;
        this.level = level;
        this.region = region;
        this.structures = structures;
        this.bo4 = bo4;
        this.center = center;
    }

    /** @return the result of the command: 0 if the search has already failed, otherwise 1 */
    int run() {
        this.source.sendSuccess(() -> Component.literal("Plotting BO4 structure " + this.bo4.getName() + " within " + MAX_RADIUS
                + " chunks of player. This can take up to " + MAX_SECONDS + " seconds."), false);
        return searchSlice() ? 1 : 0;
    }

    private void continueSearch() {
        MinecraftServer server = this.level.getServer();
        if (server.isRunning() && server.getLevel(this.level.dimension()) == this.level) {
            searchSlice();
        }
    }

    private boolean searchSlice() {
        long sliceStart = System.nanoTime();
        this.slices++;
        try {
            while (this.radius <= MAX_RADIUS && System.nanoTime() - this.start < TimeUnit.SECONDS.toNanos(MAX_SECONDS)) {
                ChunkCoordinate chunk = ChunkCoordinate.fromChunkCoords(
                        this.center.getChunkX() + this.offsetX, this.center.getChunkZ() + this.offsetZ);
                if (!this.level.hasChunk(chunk.getChunkX(), chunk.getChunkZ())) {
                    Bo4PlotResult result = plot(chunk);
                    if (result.isBusy()) {
                        this.busySlices++;
                        pause();
                        return true;
                    }
                    if (result.start() != null) {
                        int x = result.start().getBlockX();
                        int z = result.start().getBlockZ();
                        this.source.sendSuccess(() -> Component.literal(this.bo4.getName() + " was plotted at [" + x + ", ~, " + z + "]. "
                                + "Use /tp @s " + x + " ~ " + z + " to teleport there."), true);
                        return true;
                    }
                }
                nextChunk();
                if (System.nanoTime() - sliceStart >= SLICE_NANOS) {
                    pause();
                    return true;
                }
            }
        } catch (Exception e) {
            this.source.sendFailure(Component.literal("Error spawning BO4: " + e.getMessage()));
            BTELog.error(LogCategory.CUSTOM_OBJECTS, "Failed to spawn BO4 structure", e);
            return false;
        }
        int searched = this.radius - 1;
        String message = this.bo4.getName() + " could not be plotted: "
                + (searched == 0 ? "the search did not get past the chunks next to you" : "no place for it within " + searched + " chunks");
        message += this.busySlices * 2 > this.slices
                ? ". OTG was busy with the structures of new chunks most of the time, so try again when fewer chunks generate."
                : ". Check the height, water and frequency settings of the BO4, or try again further away, where the land is not generated yet.";
        this.source.sendFailure(Component.literal(message));
        return false;
    }

    private void pause() {
        PAUSE.execute(() -> this.level.getServer().execute(this::continueSearch));
    }

    /** Goes along the edge of the square of the current radius, then on to the next one. */
    private void nextChunk() {
        boolean fullColumn = Math.abs(this.offsetX) == this.radius;
        this.offsetZ += fullColumn ? 1 : 2 * this.radius;
        if (this.offsetZ > this.radius) {
            this.offsetZ = -this.radius;
            this.offsetX++;
            if (this.offsetX > this.radius) {
                this.radius++;
                this.offsetX = -this.radius;
                this.offsetZ = -this.radius;
            }
        }
    }

    private Bo4PlotResult plot(ChunkCoordinate chunk) {
        return this.structures.tryPlotBo4Structure(this.region, this.bo4, new ArrayList<>(), chunk, BTE.getEngine().getBTERootFolder(),
                BTE.getEngine().getCustomObjectManager(), BTE.getEngine().getDimensionPresetLoader().getMaterialReader(),
                BTE.getEngine().getCustomObjectResourcesManager(), BTE.getEngine().getModLoadedChecker(), false);
    }
}
