package io.github.jmcjm.bte.shared.platform;

import net.minecraft.world.level.chunk.ChunkAccess;
import org.jspecify.annotations.Nullable;

/** Which chunk the world's own chunk pipeline is decorating on the current thread; set by {@code ChunkStatusTasksMixin}. */
public final class WorldChunkDecoration {
    private static final ThreadLocal<ChunkAccess> RUNNING = new ThreadLocal<>();

    private WorldChunkDecoration() {}

    public static void start(ChunkAccess chunk) {
        RUNNING.set(chunk);
    }

    public static void end() {
        RUNNING.remove();
    }

    static boolean isRunningFor(@Nullable ChunkAccess chunk) {
        return chunk != null && RUNNING.get() == chunk;
    }
}
