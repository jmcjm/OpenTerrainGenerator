package io.github.jmcjm.bte.shared.mixin;

import io.github.jmcjm.bte.shared.distanthorizons.SamplingThread;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CompletableFuture;

/** A level has no chunks for a {@link SamplingThread}, which would otherwise wait for the server thread. */
@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
    @Shadow
    @Final
    private ServerLevel level;

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noChunkForSamples(int x, int z, ChunkStatus status, boolean loadOrGenerate, CallbackInfoReturnable<ChunkAccess> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(loadOrGenerate ? SamplingThread.emptyChunk(this.level, x, z) : null);
        }
    }

    @Inject(method = "getChunkFuture", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noChunkFutureForSamples(int x, int z, ChunkStatus status, boolean loadOrGenerate,
            CallbackInfoReturnable<CompletableFuture<ChunkResult<ChunkAccess>>> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(loadOrGenerate
                    ? CompletableFuture.completedFuture(ChunkResult.of(SamplingThread.emptyChunk(this.level, x, z)))
                    : GenerationChunkHolder.UNLOADED_CHUNK_FUTURE);
        }
    }

    @Inject(method = "getChunkNow", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noLoadedChunkForSamples(int x, int z, CallbackInfoReturnable<LevelChunk> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getChunkForLighting", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$noLightChunkForSamples(int x, int z, CallbackInfoReturnable<LightChunk> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "hasChunk", at = @At("HEAD"), cancellable = true, require = 1)
    private void bte$hasNoChunkForSamples(int x, int z, CallbackInfoReturnable<Boolean> cir) {
        if (SamplingThread.isCurrent()) {
            cir.setReturnValue(false);
        }
    }
}
