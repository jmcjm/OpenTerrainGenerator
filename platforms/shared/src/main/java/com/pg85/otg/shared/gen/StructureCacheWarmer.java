package com.pg85.otg.shared.gen;

import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads every OTG dimension's structure data in the background right after the server starts.
 * <p>
 * The cache is otherwise built lazily by the first chunk decoration in a dimension, which on a
 * large world takes ~30 seconds. When that first decoration happens to be one the server thread
 * is waiting on - a portal or teleport forcing a chunk load - the whole server freezes for the
 * duration and players fall through terrain that never arrives.
 */
public final class StructureCacheWarmer {
    private StructureCacheWarmer() {
    }

    public static void warmAll(MinecraftServer server) {
        List<SharedOTGChunkGenerator> generators = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (generator instanceof SharedOTGChunkGenerator otgGen) {
                generators.add(otgGen);
            }
        }
        if (generators.isEmpty()) {
            return;
        }

        Path worldSaveFolder = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).getParent();
        Thread thread = new Thread(() -> warm(generators, worldSaveFolder), "OTG structure cache warmup");
        thread.setDaemon(true);
        // Chunk generation and the server thread matter more than finishing this early.
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void warm(List<SharedOTGChunkGenerator> generators, Path worldSaveFolder) {
        // Sequential on purpose: concurrent loads thrash the disk and finished slower than one
        // load at a time when six of them raced each other in production.
        for (SharedOTGChunkGenerator generator : generators) {
            String presetName = generator.getPreset() != null
                    ? generator.getPreset().getFolderName()
                    : "unknown";
            try {
                long start = System.nanoTime();
                generator.getStructureCache(worldSaveFolder);
                OTGLog.info(LogCategory.STRUCTURE_PLOTTING, "Preloaded structure data for {} in {}ms",
                        presetName, (System.nanoTime() - start) / 1_000_000L);
            } catch (Exception e) {
                // A failed preload only means the next decoration loads it the slow way.
                OTGLog.error("Failed to preload structure data for {}: {}", presetName, e.getMessage());
            }
        }
    }
}
