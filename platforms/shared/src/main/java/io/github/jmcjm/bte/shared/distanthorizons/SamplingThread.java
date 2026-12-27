package io.github.jmcjm.bte.shared.distanthorizons;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * A thread that only takes samples of biomes for {@link CanopySampler}. Trees and features of other mods can reach the
 * real level through {@code WorldGenLevel.getLevel()}; on this thread that level has no chunks and no structures, and
 * says so at once instead of waiting for the server thread. {@code ServerChunkCacheMixin} and {@code StructureCheckMixin}
 * see to that.
 * <p>A daemon thread, so that a mod that waits for the server in yet another way cannot keep the process alive.
 */
public final class SamplingThread extends Thread {
    /** Distant Horizons knows its own threads by this prefix and drops block ticks for the real level on them. */
    private static final String NAME = "DH-BTE biome sampler";

    SamplingThread(Runnable work) {
        super(work, NAME);
        setDaemon(true);
    }

    public static boolean isCurrent() {
        return Thread.currentThread() instanceof SamplingThread;
    }

    /** Stands in for a chunk of the real level where the caller does not expect null. */
    public static LevelChunk emptyChunk(ServerLevel level, int chunkX, int chunkZ) {
        return new EmptyLevelChunk(level, new ChunkPos(chunkX, chunkZ),
                level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS));
    }
}
