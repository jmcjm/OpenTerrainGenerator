package io.github.jmcjm.bte.shared.biome;

import com.mojang.datafixers.util.Pair;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeResolver;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayers;
import io.github.jmcjm.bte.gen.biome.layers.util.CachingLayerSampler;
import io.github.jmcjm.bte.interfaces.IClimateSampler;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.interfaces.ILayerSource;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntBiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Getter
public abstract class SharedBTEBiomeProvider extends BiomeSource implements ILayerSource, NoiseBiomeResolver, IBTEBiomeProvider {
    private final String presetFolderName;
    private final CountDownLatch latch = new CountDownLatch(1);
    private long seed;
    private ThreadLocal<CachingLayerSampler> layer;
    private final Int2ObjectOpenHashMap<Holder<Biome>> keyLookup = new Int2ObjectOpenHashMap<>();
    private volatile UndergroundBiomeResolver undergroundResolver;
    private volatile ToIntBiFunction<Integer, Integer> surfaceHeightEstimator;
    private volatile ToIntBiFunction<Integer, Integer> solidSurfaceHeightEstimator;
    /** Cache token of {@link #solidSurfaceHeightEstimator}, see {@link UndergroundBiomeResolver#nextSolidSurfaceEpoch}. */
    private volatile int solidSurfaceEpoch;
    private volatile int solidSurfaceCeilingY = 64;
    private volatile IClimateSampler climateSampler;

    protected SharedBTEBiomeProvider(String presetFolderName, long seed) {
        this.presetFolderName = presetFolderName;
        this.seed = seed;
    }

    @Override
    public ILayerSampler getSampler() {
        return layer.get();
    }

    @Override
    protected @NotNull Stream<Holder<Biome>> collectPossibleBiomes() {
        var iBiomes = BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(presetFolderName);
        if (iBiomes == null) {
            BTELog.error(LogCategory.BIOME_REGISTRY,
                    "Biome mapping for preset {} is null.", presetFolderName);
            return Stream.empty();
        }
        for (int bteBiomeID = 0; bteBiomeID < iBiomes.length; bteBiomeID++) {
            keyLookup.put(bteBiomeID, ((SharedBiome) iBiomes[bteBiomeID]).getBiomeHolder());
        }
        // The underground resolver is built in setSeed only, once the seed and the climate sampler are final:
        // vanilla may collect the possible biomes earlier, and a resolver built then would have no sampler.
        return Stream.of(iBiomes).map(iBiome -> ((SharedBiome) iBiome).getBiomeHolder());
    }

    /**
     * Vanilla's search, draws and answer, but a position whose match does not depend on the surface height skips
     * the solid surface estimate, a terrain noise column: stronghold rings sample about 400k positions.
     */
    @Override
    public @Nullable Pair<BlockPos, Holder<Biome>> findBiomeHorizontal(int x, int y, int z, int radius, int step,
                                                                       Predicate<Holder<Biome>> allowed,
                                                                       RandomSource random, boolean findClosest,
                                                                       RandomState randomState) {
        if (this.getLayer() == null) {
            throw new IllegalStateException("Layer is null. Seed was not set properly.");
        }
        UndergroundBiomeResolver resolver = this.undergroundResolver;
        if (resolver == null || !resolver.hasUndergroundBiomes()) {
            return super.findBiomeHorizontal(x, y, z, radius, step, allowed, random, findClosest, randomState);
        }
        byte[] acceptedById = new byte[keyLookup.size()];
        IntPredicate accepted = id -> {
            if (id < 0 || id >= acceptedById.length) {
                Holder<Biome> biome = keyLookup.get(id);
                return biome != null && allowed.test(biome);
            }
            if (acceptedById[id] == 0) {
                Holder<Biome> biome = keyLookup.get(id);
                acceptedById[id] = (byte) (biome != null && allowed.test(biome) ? 1 : 2);
            }
            return acceptedById[id] == 1;
        };
        ILayerSampler surfaceLayer = this.getLayer().get();

        int quartX = QuartPos.fromBlock(x);
        int quartZ = QuartPos.fromBlock(z);
        int quartRadius = QuartPos.fromBlock(radius);
        int quartY = QuartPos.fromBlock(y);
        Pair<BlockPos, Holder<Biome>> result = null;
        int found = 0;
        for (int r = findClosest ? 0 : quartRadius; r <= quartRadius; r += step) {
            int dzStart = SharedConstants.DEBUG_ONLY_GENERATE_HALF_THE_WORLD
                    || SharedConstants.debugGenerateSquareTerrainWithoutNoise ? 0 : -r;
            for (int dz = dzStart; dz <= r; dz += step) {
                boolean zEdge = Math.abs(dz) == r;
                for (int dx = -r; dx <= r; dx += step) {
                    if (findClosest && Math.abs(dx) != r && !zEdge) {
                        continue;
                    }
                    int noiseX = quartX + dx;
                    int noiseZ = quartZ + dz;
                    int surfaceBiomeId = surfaceLayer.sample(noiseX, noiseZ);
                    UndergroundBiomeResolver.Column column = column(resolver, noiseX, noiseZ);
                    Holder<Biome> biome = null;
                    boolean match;
                    boolean surfaceAccepted = accepted.test(surfaceBiomeId);
                    // An underground id without a holder resolves to the surface biome.
                    if (keyLookup.get(surfaceBiomeId) != null && resolver.canOnlyResolveTo(surfaceBiomeId,
                            noiseX << 2, quartY << 2, noiseZ << 2, column,
                            id -> keyLookup.get(id) == null || accepted.test(id) == surfaceAccepted)) {
                        match = surfaceAccepted;
                    } else {
                        biome = resolveNoiseBiome(surfaceBiomeId, resolver, column, noiseX, quartY, noiseZ, null);
                        match = allowed.test(biome);
                    }
                    if (match) {
                        if (result == null || random.nextInt(found + 1) == 0) {
                            if (biome == null) {
                                biome = resolveNoiseBiome(surfaceBiomeId, resolver, column, noiseX, quartY, noiseZ, null);
                            }
                            BlockPos pos = new BlockPos(QuartPos.toBlock(noiseX), y, QuartPos.toBlock(noiseZ));
                            if (findClosest) {
                                return Pair.of(pos, biome);
                            }
                            result = Pair.of(pos, biome);
                        }
                        found++;
                    }
                }
            }
        }
        return result;
    }

    @Override
    public @Nullable Pair<BlockPos, Holder<Biome>> findBiomeHorizontal(int i, int j, int k, int l, Predicate<Holder<Biome>> predicate, RandomSource randomSource, RandomState randomState) {
        if (this.getLayer() == null) {
            throw new IllegalStateException("Layer is null. Seed was not set properly.");
        }
        return super.findBiomeHorizontal(i, j, k, l, predicate, randomSource, randomState);
    }

    /**
     * BTE biomes come from the layer sampler, not from climate noise, so the sampler is ignored
     * and every resolver is this provider.
     */
    @Override
    public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
        return this;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int i, int j, int k) {
        return resolveNoiseBiome(i, j, k, null);
    }

    /**
     * Same resulting set as the default in {@link NoiseBiomeResolver}, but a position whose possible biomes
     * are all in the set already skips the surface height estimate; structure placement calls this
     * thousands of times per /locate. Only reached because {@link #createResolver} returns {@code this}.
     */
    @Override
    public Set<Holder<Biome>> getBiomesWithin(int x, int y, int z, int radius) {
        int x0 = QuartPos.fromBlock(x - radius);
        int y0 = QuartPos.fromBlock(y - radius);
        int z0 = QuartPos.fromBlock(z - radius);
        int x1 = QuartPos.fromBlock(x + radius);
        int y1 = QuartPos.fromBlock(y + radius);
        int z1 = QuartPos.fromBlock(z + radius);
        Set<Holder<Biome>> biomeSet = new ObjectOpenHashSet<>();

        for (int noiseZ = z0; noiseZ <= z1; noiseZ++) {
            for (int noiseX = x0; noiseX <= x1; noiseX++) {
                for (int noiseY = y0; noiseY <= y1; noiseY++) {
                    biomeSet.add(this.resolveNoiseBiome(noiseX, noiseY, noiseZ, biomeSet));
                }
            }
        }

        return biomeSet;
    }

    /**
     * Vanilla's search and answer, but a position that cannot resolve to a searched biome skips the solid surface
     * estimate, a terrain noise column: /locate runs on the server thread.
     */
    @Override
    public @Nullable Pair<BlockPos, Holder<Biome>> findClosestBiome3d(BlockPos origin, int searchRadius,
                                                                      int sampleResolutionHorizontal,
                                                                      int sampleResolutionVertical,
                                                                      Predicate<Holder<Biome>> allowed,
                                                                      RandomState randomState, LevelReader level) {
        Set<Holder<Biome>> targets = this.possibleBiomes().stream().filter(allowed).collect(Collectors.toUnmodifiableSet());
        if (targets.isEmpty()) {
            return null;
        }
        UndergroundBiomeResolver resolver = this.undergroundResolver;
        boolean underground = resolver != null && resolver.hasUndergroundBiomes();
        IntPredicate isTarget = id -> {
            Holder<Biome> biome = keyLookup.get(id);
            return biome != null && targets.contains(biome);
        };
        IntPredicate notTarget = isTarget.negate();
        ILayerSampler surfaceLayer = this.getLayer().get();

        int radius = Math.floorDiv(searchRadius, sampleResolutionHorizontal);
        int[] ys = Mth.outFromOrigin(origin.getY(), level.getMinY() + 1, level.getMaxY() + 1, sampleResolutionVertical).toArray();
        for (BlockPos.MutableBlockPos offset : BlockPos.spiralAround(BlockPos.ZERO, radius, Direction.EAST, Direction.SOUTH)) {
            int x = origin.getX() + offset.getX() * sampleResolutionHorizontal;
            int z = origin.getZ() + offset.getZ() * sampleResolutionHorizontal;
            int noiseX = QuartPos.fromBlock(x);
            int noiseZ = QuartPos.fromBlock(z);
            int surfaceBiomeId = surfaceLayer.sample(noiseX, noiseZ);
            boolean surfaceIsTarget = isTarget.test(surfaceBiomeId);
            if (!underground && !surfaceIsTarget) {
                continue;
            }
            UndergroundBiomeResolver.Column column = underground ? column(resolver, noiseX, noiseZ) : null;
            for (int y : ys) {
                int noiseY = QuartPos.fromBlock(y);
                if (!surfaceIsTarget && resolver.canOnlyResolveTo(surfaceBiomeId, noiseX << 2, noiseY << 2, noiseZ << 2,
                        column, notTarget)) {
                    continue;
                }
                Holder<Biome> biome = resolveNoiseBiome(surfaceBiomeId, resolver, column, noiseX, noiseY, noiseZ, null);
                if (targets.contains(biome)) {
                    return Pair.of(new BlockPos(x, y, z), biome);
                }
            }
        }
        return null;
    }

    /**
     * @param known when not null, the biome may be answered with any biome of this set that the position
     *              can resolve to, as long as that answer cannot change the set
     */
    private Holder<Biome> resolveNoiseBiome(int noiseX, int noiseY, int noiseZ, @Nullable Set<Holder<Biome>> known) {
        int surfaceBiomeId = this.getLayer().get().sample(noiseX, noiseZ);
        UndergroundBiomeResolver resolver = this.undergroundResolver;
        UndergroundBiomeResolver.Column column = resolver != null && resolver.hasUndergroundBiomes()
                ? column(resolver, noiseX, noiseZ) : null;
        return resolveNoiseBiome(surfaceBiomeId, resolver, column, noiseX, noiseY, noiseZ, known);
    }

    private UndergroundBiomeResolver.Column column(UndergroundBiomeResolver resolver, int noiseX, int noiseZ) {
        int worldX = noiseX << 2;
        int worldZ = noiseZ << 2;
        int solidEpoch = solidSurfaceEpoch;
        ToIntBiFunction<Integer, Integer> solidEstimator = solidSurfaceHeightEstimator;
        return resolver.column(worldX, worldZ, solidEstimator != null ? solidEpoch : 0,
                () -> solidEstimator != null ? solidEstimator.applyAsInt(worldX, worldZ) : 64,
                solidEstimator != null ? this.solidSurfaceCeilingY : 64);
    }

    /** @param column null when the resolver places no underground biome */
    private Holder<Biome> resolveNoiseBiome(int surfaceBiomeId, @Nullable UndergroundBiomeResolver resolver,
                                            @Nullable UndergroundBiomeResolver.Column column,
                                            int noiseX, int noiseY, int noiseZ, @Nullable Set<Holder<Biome>> known) {
        if (column != null) {
            int worldY = noiseY << 2;
            int worldX = noiseX << 2;
            int worldZ = noiseZ << 2;

            if (known != null) {
                Holder<Biome> surface = keyLookup.get(surfaceBiomeId);
                if (known.contains(surface) && resolver.canOnlyResolveTo(surfaceBiomeId, worldX, worldY, worldZ, column,
                        id -> {
                            Holder<Biome> underground = keyLookup.get(id);
                            return underground == null || known.contains(underground);
                        })) {
                    return surface;
                }
            }

            // The surface estimate costs a terrain noise column, so the resolver only asks for it when the
            // region noise says the position could be underground.
            ToIntBiFunction<Integer, Integer> estimator = surfaceHeightEstimator;
            int undergroundBiomeId = resolver.resolve(surfaceBiomeId, worldX, worldY, worldZ,
                    () -> estimator != null ? estimator.applyAsInt(worldX, worldZ) : 64, column);
            if (undergroundBiomeId >= 0) {
                Holder<Biome> underground = keyLookup.get(undergroundBiomeId);
                if (underground != null) {
                    return underground;
                }
            }
        }

        return keyLookup.get(surfaceBiomeId);
    }

    private UndergroundBiomeResolver newUndergroundResolver(io.github.jmcjm.bte.interfaces.IBiome[] biomes, long seed) {
        var preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(presetFolderName);
        var placement = preset != null
                ? preset.getConfig().getGenerationSettings().getUndergroundBiomePlacement()
                : io.github.jmcjm.bte.constants.settings.UndergroundBiomePlacement.Noise3D;
        return new UndergroundBiomeResolver(biomes, seed, this.climateSampler, placement);
    }

    public void setSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator) {
        this.surfaceHeightEstimator = estimator;
    }

    /** @param ceilingY the highest value the estimator returns */
    public void setSolidSurfaceHeightEstimator(ToIntBiFunction<Integer, Integer> estimator, int ceilingY) {
        this.solidSurfaceCeilingY = ceilingY;
        this.solidSurfaceHeightEstimator = estimator;
        // Published after the estimator: a reader that sees the new epoch also sees the new estimator.
        this.solidSurfaceEpoch = UndergroundBiomeResolver.nextSolidSurfaceEpoch();
    }

    @Override
    public void setClimateSampler(IClimateSampler climateSampler) {
        this.climateSampler = climateSampler;
    }

    public void setSeed(long seed) {
        synchronized (this) {
            if (this.seed == seed && this.layer != null) {
                return;
            }
            if (this.seed != seed && this.layer != null) {
                BTELog.error(LogCategory.MAIN,
                        "Biome provider seed changed from {} to {}. This is unexpected and may lead to inconsistent biome generation.",
                        this.seed, seed);
            }
            this.seed = seed;
            // Build the underground resolver with the final seed and climate sampler so the biome
            // source's 3D regions match block placement: BTEChunkGenerator builds its own resolver
            // from this same seed.
            var iBiomesForResolver = BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(presetFolderName);
            if (iBiomesForResolver != null) {
                this.undergroundResolver = newUndergroundResolver(iBiomesForResolver, seed);
            }
            // Resolved once: a thread that builds its stack after a preset reload would otherwise sample another layout.
            BiomeLayerData generationData = BTE.getEngine().getDimensionPresetLoader().getPresetGenerationData().get(presetFolderName);
            layer = ThreadLocal.withInitial(() -> BiomeLayers.create(seed, generationData, BTE.getEngine().getLogger()));
            latch.countDown();
        }
    }
}
