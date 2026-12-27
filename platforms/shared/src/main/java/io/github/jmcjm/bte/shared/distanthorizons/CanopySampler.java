package io.github.jmcjm.bte.shared.distanthorizons;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.customobject.resource.ICustomObjectResource;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.gen.FarColumn;
import io.github.jmcjm.bte.gen.resource.BambooResource;
import io.github.jmcjm.bte.gen.resource.BasaltColumnResource;
import io.github.jmcjm.bte.gen.resource.BoulderResource;
import io.github.jmcjm.bte.gen.resource.CactusResource;
import io.github.jmcjm.bte.gen.resource.IBasicResource;
import io.github.jmcjm.bte.gen.resource.IceSpikeResource;
import io.github.jmcjm.bte.gen.resource.IcebergResource;
import io.github.jmcjm.bte.gen.resource.PlantResource;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.ThreadSafeLRUCache;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.IcebergFeature;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;

/**
 * Finds out what a biome looks like from afar by letting it decorate a small flat world once: its trees, BO2/BO3
 * objects, boulders and vanilla features, placed by the same code as in real chunks. Each sample is taken when the first
 * column needs it, on a {@link SamplingThread}, and the ones used most are kept.
 */
final class CanopySampler {
    /** Many trees have a lowest and a highest altitude, so each stretch of this height above the water gets its own sample. */
    private static final int BAND_HEIGHT = 32;
    /** Deeper water has no trees; swamps have them in water this deep. */
    static final int SHALLOW_WATER_DEPTH = 2;
    private static final int SAMPLE_WATER_DEPTH = 30;
    /** How much of an iceberg under water is drawn; only the part near the surface can be seen. */
    private static final int ICEBERG_DRAUGHT = 6;
    private static final int CHUNKS = Canopy.SIZE / 16;
    /** Patches of different ground are much wider than this, and trees only ask what they stand on. */
    private static final int GROUND_STEP = 4;
    /**
     * A large preset needs some 1600 samples for an area of 20000 blocks. With a limit below what is being drawn, the
     * same samples would be taken over and over.
     */
    private static final int MAX_SAMPLES = 2048;
    /** Samples with every single block are several times larger, and only drawn close to the player. */
    private static final int MAX_FINE_SAMPLES = 256;
    /** Far longer than any sample takes; whoever is not done by then waits for something that will not come. */
    private static final long TIME_LIMIT_SECONDS = 60;
    private static final long CHECK_INTERVAL_MILLIS = 100;

    /** Grows with the threads that wait for a sample, and idle threads end by themselves. */
    private static final ExecutorService SAMPLING_THREADS = Executors.newCachedThreadPool(SamplingThread::new);

    private static final List<Class<? extends IBasicResource>> VISIBLE_RESOURCES = List.of(
            BoulderResource.class, IceSpikeResource.class, CactusResource.class, BambooResource.class, BasaltColumnResource.class,
            IcebergResource.class, PlantResource.class);
    private static final List<GenerationStep.Decoration> VISIBLE_STEPS = List.of(
            GenerationStep.Decoration.LOCAL_MODIFICATIONS, GenerationStep.Decoration.SURFACE_STRUCTURES,
            GenerationStep.Decoration.VEGETAL_DECORATION);

    private enum Ground { DRY, SHALLOW, DEEP }

    private record Key(IBiome biome, int band, Ground ground) {}

    private final SharedBTEChunkGenerator generator;
    private final ServerLevel level;
    private final BooleanSupplier closed;
    private final ThreadSafeLRUCache<Key, CompletableFuture<Canopy>> samples = new ThreadSafeLRUCache<>(MAX_SAMPLES);
    /** The same for the finest level of detail. */
    private final ThreadSafeLRUCache<Key, CompletableFuture<Canopy>> fineSamples = new ThreadSafeLRUCache<>(MAX_FINE_SAMPLES);

    /** @param closed true once nobody needs the terrain any more; ends the wait for a sample */
    CanopySampler(SharedBTEChunkGenerator generator, ServerLevel level, BooleanSupplier closed) {
        this.generator = generator;
        this.level = level;
        this.closed = closed;
    }

    /**
     * @param groundY    Y of the highest ground block
     * @param waterDepth blocks of water on it. In more than {@link #SHALLOW_WATER_DEPTH} only icebergs are found, with
     *                   heights that count from the water surface.
     * @param detail     the finest level of detail that is read from the result
     * @throws CancellationException if the dimension closes before the sample is ready
     */
    Canopy get(IBiome biome, int groundY, int waterDepth, int detail) {
        Ground ground = waterDepth == 0 ? Ground.DRY : waterDepth <= SHALLOW_WATER_DEPTH ? Ground.SHALLOW : Ground.DEEP;
        int band = ground == Ground.DRY ? Math.floorDiv(groundY - shoreY(biome), BAND_HEIGHT) : 0;
        Key key = new Key(biome, band, ground);
        ThreadSafeLRUCache<Key, CompletableFuture<Canopy>> cache = detail == 0 ? this.fineSamples : this.samples;
        CompletableFuture<Canopy> sample = cache.computeIfAbsent(key, missing -> ground == Ground.DEEP && !hasIcebergs(biome)
                ? CompletableFuture.completedFuture(Canopy.NONE)
                : CompletableFuture.supplyAsync(() -> take(biome, band, ground, Math.min(detail, 1)), SAMPLING_THREADS));
        if (sample.state() == CompletableFuture.State.SUCCESS) {
            return sample.resultNow();
        }
        try {
            return await(biome, sample);
        } finally {
            if (sample.isCompletedExceptionally()) {
                cache.remove(key);
            }
        }
    }

    private Canopy await(IBiome biome, CompletableFuture<Canopy> sample) {
        long start = System.nanoTime();
        while (true) {
            try {
                return sample.get(CHECK_INTERVAL_MILLIS, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                if (this.closed.getAsBoolean()) {
                    throw new CancellationException();
                }
                if (System.nanoTime() - start > TimeUnit.SECONDS.toNanos(TIME_LIMIT_SECONDS)) {
                    throw new IllegalStateException("Biome " + biome.getBiomeSettings().getIdentitySettings().getBiomeName()
                            + " was not sampled within " + TIME_LIMIT_SECONDS + " seconds");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CancellationException();
            } catch (ExecutionException e) {
                switch (e.getCause()) {
                    case Error error -> throw error;
                    case RuntimeException exception -> throw exception;
                    default -> throw new IllegalStateException(e.getCause());
                }
            }
        }
    }

    /** Y of the lowest ground that is not under the biome's water. */
    private static int shoreY(IBiome biome) {
        return biome.getBiomeSettings().getSurfaceSettings().getWaterLevelMax() - 1;
    }

    private boolean hasIcebergs(IBiome biome) {
        for (Object resource : ((BiomeConfig) biome.getBiomeSettings()).getResourceQueue()) {
            if (resource instanceof IcebergResource) {
                return true;
            }
        }
        return features(((SharedBiome) biome).getBiomeHolder()).stream().flatMap(HolderSet::stream).anyMatch(CanopySampler::isIceberg);
    }

    private static boolean isIceberg(Holder<PlacedFeature> feature) {
        return feature.value().feature().value() instanceof IcebergFeature;
    }

    private List<HolderSet<PlacedFeature>> features(Holder<Biome> biome) {
        return GameInternals.generationSettingsGetter(this.generator).apply(biome).features();
    }

    private Canopy take(IBiome biome, int band, Ground ground, int finest) {
        long start = System.nanoTime();
        int minY = this.generator.getMinY();
        int altitude = switch (ground) {
            case DRY -> band * BAND_HEIGHT + BAND_HEIGHT / 2;
            case SHALLOW -> -1;
            case DEEP -> -SAMPLE_WATER_DEPTH;
        };
        int groundY = Math.clamp(shoreY(biome) + altitude, minY, this.generator.getBteWorldInfo().maxY());

        long seed = this.level.getSeed() ^ biome.getBiomeSettings().getIdentitySettings().getBiomeName().hashCode() * 31L + band;
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(seed));
        Holder<Biome> holder = ((SharedBiome) biome).getBiomeHolder();
        SampleLevel sample = new SampleLevel(this.level, holder, this.generator.getSeaLevel(), random, chunkAt(0, 0));
        fillTerrain(sample, biome, groundY - minY + 1, new Random(seed));

        List<String> failed = new ArrayList<>();
        for (int chunkX = 0; chunkX < CHUNKS; chunkX++) {
            for (int chunkZ = 0; chunkZ < CHUNKS; chunkZ++) {
                placeResources(sample, biome, ground, chunkX, chunkZ, seed, failed);
                placeFeatures(sample, holder, ground, chunkX, chunkZ, random, seed, failed);
            }
        }
        if (!failed.isEmpty()) {
            BTELog.warn(LogCategory.MAIN, "Distant terrain of biome {} is drawn without {}",
                    biome.getBiomeSettings().getIdentitySettings().getBiomeName(), String.join(", ", failed));
        }

        Canopy.Stack[] stacks = new Canopy.Stack[Canopy.SIZE * Canopy.SIZE];
        for (int x = 0; x < Canopy.SIZE; x++) {
            for (int z = 0; z < Canopy.SIZE; z++) {
                stacks[x * Canopy.SIZE + z] = sample.stackAt(x, z, ground == Ground.DEEP, ICEBERG_DRAUGHT);
            }
        }
        BTELog.info(LogCategory.PERFORMANCE, "Sampled what biome {} places on ground at Y {} for distant terrain in {} ms",
                biome.getBiomeSettings().getIdentitySettings().getBiomeName(), groundY, (System.nanoTime() - start) / 1_000_000);
        return new Canopy(stacks, finest);
    }

    private void fillTerrain(SampleLevel sample, IBiome biome, int groundTop, Random random) {
        FarColumn column = new FarColumn(this.generator.getBteWorldInfo());
        column.clearSolid();
        column.addSolid(0, groundTop);
        for (int x = 0; x < Canopy.SIZE; x += GROUND_STEP) {
            for (int z = 0; z < Canopy.SIZE; z += GROUND_STEP) {
                this.generator.getInternalGenerator().buildFarColumn(column, biome, x, z, random);
                BlockState[] blocks = FarTerrain.toBlockStates(column);
                int top = FarTerrain.topOf(blocks);
                int ground = FarTerrain.groundBelow(blocks, top, biome, this.generator.getMinY());
                for (int i = 0; i < GROUND_STEP * GROUND_STEP; i++) {
                    sample.setTerrain(x + i / GROUND_STEP, z + i % GROUND_STEP, blocks, ground, top);
                }
            }
        }
    }

    private ChunkAccess chunkAt(int chunkX, int chunkZ) {
        return new ProtoChunk(new ChunkPos(chunkX, chunkZ), UpgradeData.EMPTY, this.level, this.level.palettedContainerFactory(), null);
    }

    /** BTE's resources that can be seen from afar, in the order of the biome config. Structures arrive with real chunks. */
    private void placeResources(SampleLevel sample, IBiome biome, Ground ground, int chunkX, int chunkZ, long seed, List<String> failed) {
        if (!BTE.getEngine().getPluginConfig().getDecorationEnabled()) {
            return;
        }
        BTEEngine engine = BTE.getEngine();
        Path worldFolder = this.level.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).getParent();
        CustomStructureCache structures = this.generator.getStructureCache(worldFolder).forThrowawayChunks();
        SampleRegion region = new SampleRegion(this.generator, sample, chunkAt(chunkX, chunkZ), biome);
        Random random = new Random(seed + chunkX * 341873128712L + chunkZ * 132897987541L);
        for (Object resource : ((BiomeConfig) biome.getBiomeSettings()).getResourceQueue()) {
            String name = resource.getClass().getSimpleName();
            if (failed.contains(name) || ground == Ground.DEEP && !(resource instanceof IcebergResource)) {
                continue;
            }
            try {
                if (resource instanceof ICustomObjectResource objects) {
                    objects.processForChunkDecoration(structures, region, random, engine.getBTERootFolder(), engine.getCustomObjectManager(),
                            BTEMaterialReader.get(), engine.getCustomObjectResourcesManager(), engine.getModLoadedChecker());
                } else if (resource instanceof IBasicResource basic && VISIBLE_RESOURCES.contains(resource.getClass())) {
                    basic.processForChunkDecoration(region, random);
                }
            } catch (RuntimeException e) {
                failed.add(name);
            }
        }
    }

    /** Vanilla and modded features: those of template biomes and the {@code Registry()} resources of all others. */
    private void placeFeatures(SampleLevel sample, Holder<Biome> biome, Ground ground, int chunkX, int chunkZ, WorldgenRandom random,
                               long seed, List<String> failed) {
        List<HolderSet<PlacedFeature>> steps = features(biome);
        FeaturePlacer placer = new FeaturePlacer(sample, this.generator);
        BlockPos origin = new BlockPos(chunkX * 16, this.generator.getMinY(), chunkZ * 16);
        long decorationSeed = random.setDecorationSeed(seed, origin.getX(), origin.getZ());
        for (GenerationStep.Decoration step : VISIBLE_STEPS) {
            if (step.ordinal() >= steps.size()) {
                continue;
            }
            int index = 0;
            for (Holder<PlacedFeature> feature : steps.get(step.ordinal())) {
                String name = feature.unwrapKey().map(key -> key.identifier().toString()).orElse("a feature without a name");
                random.setFeatureSeed(decorationSeed, index++, step.ordinal());
                if (failed.contains(name) || ground == Ground.DEEP && !isIceberg(feature)) {
                    continue;
                }
                try {
                    placer.placeWithBiomeCheck(feature.value(), random, origin);
                } catch (RuntimeException e) {
                    // A feature of another mod may need more of a level than this one has.
                    failed.add(name);
                    placer = new FeaturePlacer(sample, this.generator);
                }
            }
        }
    }
}
