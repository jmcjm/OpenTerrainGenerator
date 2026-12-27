package io.github.jmcjm.bte.shared.distanthorizons;

import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGeneratorReturnType;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig;
import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The world generator Distant Horizons uses in a BTE dimension. The finest level of detail stays with Distant Horizons,
 * which makes it from chunks, so near terrain has the trees, structures and caves of the real world; everything coarser
 * is {@link FarTerrain}. The first error hands the whole dimension back to Distant Horizons.
 */
final class BteLodGenerator implements IDhApiWorldGenerator {
    /** Below the default of the API, so that a generator another mod registers on purpose wins. */
    private static final int PRIORITY = 5;
    private static final int FULL_LIGHT = 15;
    /** Ground under an overhang gets light from the side. */
    private static final int OVERHANG_LIGHT = 10;

    private final IDhApiLevelWrapper wrapper;
    private final String dimension;
    private final int height;
    private final FarTerrain terrain;
    private final Map<BlockState, IDhApiBlockStateWrapper> blocks = new ConcurrentHashMap<>();
    private final Map<Holder<Biome>, IDhApiBiomeWrapper> biomes = new ConcurrentHashMap<>();
    private final AtomicBoolean off = new AtomicBoolean();
    private volatile boolean closed;
    private @Nullable IDhApiWorldGenerator chunkPath;

    BteLodGenerator(IDhApiLevelWrapper wrapper, ServerLevel level, SharedBTEChunkGenerator generator, String dimension) {
        this.wrapper = wrapper;
        this.dimension = dimension;
        this.height = level.getHeight();
        this.terrain = new FarTerrain(generator, level, () -> this.closed || !level.getServer().isRunning());
    }

    /** Created on first use, because Distant Horizons is still loading the level when this generator is registered. */
    private synchronized IDhApiWorldGenerator chunkPath() {
        if (this.chunkPath == null) {
            this.chunkPath = DhChunkPath.create(this.wrapper);
        }
        return this.chunkPath;
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    @Override
    public byte getSmallestDataDetailLevel() {
        return chunkPath().getSmallestDataDetailLevel();
    }

    /** Follows the generator plan of the player: with chunks only, Distant Horizons asks for nothing coarse. */
    @Override
    public byte getLargestDataDetailLevel() {
        return chunkPath().getLargestDataDetailLevel();
    }

    @Override
    public EDhApiWorldGeneratorReturnType getReturnType() {
        return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
    }

    @Override
    public boolean runApiValidation() {
        return false;
    }

    @Override
    public void preGeneratorTaskStart() {
        // Distant Horizons closes its queue and starts a new one with the same generator when its settings change.
        this.closed = false;
        chunkPath().preGeneratorTaskStart();
    }

    @Override
    public CompletableFuture<Void> generateLod(int chunkPosMinX, int chunkPosMinZ, int lodPosX, int lodPosZ, byte detailLevel,
                                               IDhApiFullDataSource data, EDhApiDistantGeneratorMode mode,
                                               ExecutorService threadPool, Consumer<IDhApiFullDataSource> result) {
        if (this.off.get() || detailLevel == 0 && isMadeFromChunks(mode)) {
            return chunkPath().generateLod(chunkPosMinX, chunkPosMinZ, lodPosX, lodPosZ, detailLevel, data, mode, threadPool, result);
        }
        return CompletableFuture.supplyAsync(() -> draw(chunkPosMinX * 16, chunkPosMinZ * 16, detailLevel, data), threadPool)
                .thenCompose(drawn -> {
                    if (drawn) {
                        result.accept(data);
                        return CompletableFuture.completedFuture(null);
                    }
                    return chunkPath().generateLod(chunkPosMinX, chunkPosMinZ, lodPosX, lodPosZ, detailLevel, data, mode, threadPool, result);
                });
    }

    /** The same decision Distant Horizons takes for its own generator; without chunks it would draw the wrong ground. */
    private static boolean isMadeFromChunks(EDhApiDistantGeneratorMode mode) {
        IDhApiWorldGenerationConfig config = DhApi.Delayed.configs.worldGenerator();
        EDhApiGeneratorPlan plan = config.GeneratorPlan().getValue();
        return plan.chunkGenEnabled && !(plan.surfaceGenEnabled && mode == EDhApiDistantGeneratorMode.PRE_EXISTING_ONLY);
    }

    /** @return false if BTE's terrain is switched off now and Distant Horizons has to do this area */
    private boolean draw(int startX, int startZ, int detail, IDhApiFullDataSource data) {
        try {
            List<DhApiTerrainDataPoint> points = new ArrayList<>();
            this.terrain.generate(startX, startZ, detail, data.getWidthInDataColumns(), (x, z, biome, column) -> {
                if (this.closed) {
                    throw new CancellationException();
                }
                points.clear();
                addPoints(points, column, this.biomes.computeIfAbsent(biome, this::wrapBiome));
                data.setApiDataPointColumn(x, z, EDhApiWorldGenerationStep.SURFACE, points);
            });
            return true;
        } catch (CancellationException e) {
            throw e;
        } catch (Exception | LinkageError | StackOverflowError | AssertionError e) {
            if (this.closed) {
                // The level is going away under this task, which says nothing about the generator.
                throw new CancellationException();
            }
            if (!this.off.getAndSet(true)) {
                DistantHorizonsSupport.logOff(this.dimension, e);
            }
            return false;
        }
    }

    /** Runs of equal blocks from the top of the world down, with the light a real chunk would have there. */
    private void addPoints(List<DhApiTerrainDataPoint> points, BlockState[] column, IDhApiBiomeWrapper biome) {
        int skyLight = FULL_LIGHT;
        boolean buried = false;
        int top = Math.min(column.length, this.height);
        while (top > 0) {
            BlockState state = column[top - 1];
            int bottom = top - 1;
            while (bottom > 0 && column[bottom - 1] == state) {
                bottom--;
            }
            boolean ground = state.canOcclude() && !(state.getBlock() instanceof LeavesBlock);
            points.add(DhApiTerrainDataPoint.create((byte) 0, state.getLightEmission(), ground && buried ? 0 : skyLight,
                    bottom, top, this.blocks.computeIfAbsent(state, this::wrapBlock), biome));
            if (ground) {
                skyLight = Math.min(skyLight, OVERHANG_LIGHT);
            } else if (state.liquid()) {
                skyLight = Math.max(0, skyLight - (top - bottom));
            }
            buried = ground;
            top = bottom;
        }
    }

    private IDhApiBlockStateWrapper wrapBlock(BlockState state) {
        return state.isAir() ? DhApi.Delayed.wrapperFactory.getAirBlockStateWrapper()
                : DhApi.Delayed.wrapperFactory.getBlockStateWrapper(new Object[] {state}, this.wrapper);
    }

    private IDhApiBiomeWrapper wrapBiome(Holder<Biome> biome) {
        return DhApi.Delayed.wrapperFactory.getBiomeWrapper(new Object[] {biome}, this.wrapper);
    }

    @Override
    public synchronized void close() {
        this.closed = true;
        if (this.chunkPath != null) {
            this.chunkPath.close();
            this.chunkPath = null;
        }
    }
}
