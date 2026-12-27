package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads every BTE dimension's structure data in the background right after the server starts.
 * <p>
 * The cache is otherwise built lazily by the first chunk decoration in a dimension, which is slow on
 * a large world. When the server thread waits on that decoration (a portal or teleport forcing a chunk
 * load), the whole server freezes and players fall through terrain that never arrives.
 */
public final class StructureCacheWarmer {
    private StructureCacheWarmer() {
    }

    public static void warmAll(MinecraftServer server) {
        List<SharedBTEChunkGenerator> generators = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            ChunkGenerator generator = level.getChunkSource().getGenerator();
            if (generator instanceof SharedBTEChunkGenerator bteGen) {
                generators.add(bteGen);
            }
        }
        if (generators.isEmpty()) {
            return;
        }

        Path worldSaveFolder = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).getParent();
        Thread thread = new Thread(() -> warm(generators, worldSaveFolder), "BTE structure cache warmup");
        thread.setDaemon(true);
        // Chunk generation and the server thread matter more than finishing this early.
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static void warm(List<SharedBTEChunkGenerator> generators, Path worldSaveFolder) {
        // Sequential on purpose: concurrent loads thrash the disk and finish slower than one at a time.
        for (SharedBTEChunkGenerator generator : generators) {
            String presetName = generator.getPreset() != null
                    ? generator.getPreset().getFolderName()
                    : "unknown";
            try {
                long start = System.nanoTime();
                generator.getStructureCache(worldSaveFolder);
                BTELog.info(LogCategory.STRUCTURE_PLOTTING, "Preloaded structure data for {} in {}ms",
                        presetName, (System.nanoTime() - start) / 1_000_000L);
            } catch (Exception e) {
                // A failed preload only means the next decoration loads it the slow way.
                BTELog.error("Failed to preload structure data for {}: {}", presetName, e.getMessage());
            }
        }
    }
}
