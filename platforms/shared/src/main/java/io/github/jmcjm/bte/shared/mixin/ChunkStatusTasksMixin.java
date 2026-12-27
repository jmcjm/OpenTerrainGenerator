package io.github.jmcjm.bte.shared.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.jmcjm.bte.shared.platform.WorldChunkDecoration;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;

import java.util.concurrent.CompletableFuture;

/** Marks the chunks that the world decorates and keeps, so that BTE can tell them from chunks that others generate and throw away. */
@Mixin(ChunkStatusTasks.class)
public abstract class ChunkStatusTasksMixin {

    @WrapMethod(method = "generateFeatures", require = 1)
    private static CompletableFuture<ChunkAccess> bte$markChunkOfWorld(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> chunks, ChunkAccess chunk, Operation<CompletableFuture<ChunkAccess>> original) {
        WorldChunkDecoration.start(chunk);
        try {
            return original.call(context, step, chunks, chunk);
        } finally {
            WorldChunkDecoration.end();
        }
    }
}
