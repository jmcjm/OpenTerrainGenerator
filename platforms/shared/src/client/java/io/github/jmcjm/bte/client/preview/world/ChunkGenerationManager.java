package io.github.jmcjm.bte.client.preview.world;

import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

public class ChunkGenerationManager {

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicInteger completedChunks = new AtomicInteger(0);
    private volatile int totalChunks;

    /**
     * Generates chunks in spiral order and feeds them to previewWorld. Blocks until done or cancelled;
     * must run on the server thread, and onProgress may be called from it.
     */
    public void generate(ServerLevel level, PreviewWorld previewWorld, int radiusChunks,
                         ChunkStatus status, BiConsumer<Integer, Integer> onProgress,
                         Runnable onChunkReady) {
        cancelled.set(false);
        completedChunks.set(0);

        List<ChunkPos> positions = spiralOrder(radiusChunks);
        totalChunks = positions.size();

        ServerChunkCache chunkCache = level.getChunkSource();

        for (ChunkPos pos : positions) {
            if (cancelled.get()) break;

            ChunkAccess chunk = chunkCache.getChunk(pos.x(), pos.z(), status, true);
            if (chunk != null) {
                previewWorld.addChunkFromAccess(chunk);
                int done = completedChunks.incrementAndGet();
                onProgress.accept(done, totalChunks);
                onChunkReady.run();
            }
        }
    }

    public void cancel() {
        cancelled.set(true);
    }

    public float getProgress() {
        int total = totalChunks;
        return total > 0 ? (float) completedChunks.get() / total : 0f;
    }

    public int getTotalChunks() {
        return totalChunks;
    }

    public int getCompletedChunks() {
        return completedChunks.get();
    }

    /** Spiral from (0,0) outward, clipped to [-radius, radius) on both axes: (2r)² positions. */
    static List<ChunkPos> spiralOrder(int radius) {
        int diameter = radius * 2;
        List<ChunkPos> result = new ArrayList<>(diameter * diameter);
        int x = 0, z = 0;
        int dx = 0, dz = -1;
        int side = diameter + 1;
        int maxSteps = side * side;

        for (int i = 0; i < maxSteps; i++) {
            if (x >= -radius && x < radius && z >= -radius && z < radius) {
                result.add(new ChunkPos(x, z));
            }
            if (x == z || (x < 0 && x == -z) || (x > 0 && x == 1 - z)) {
                int temp = dx;
                dx = -dz;
                dz = temp;
            }
            x += dx;
            z += dz;
        }
        return result;
    }
}
