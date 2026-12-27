package io.github.jmcjm.bte.client.preview.biome;

import io.github.jmcjm.bte.shared.gen.DetachedLevel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.storage.LevelData;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A few chunks that go through the steps of a world: biomes, terrain, decoration. There is no server behind it, so
 * {@link #getLevel()} is null.
 */
public final class PreviewLevel extends DetachedLevel {
    // As WorldGenRegion seeds the random numbers of a chunk that is being decorated.
    private static final Identifier DECORATION_RANDOM = Identifier.withDefaultNamespace("worldgen_region_random");
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final PreviewChunkGenerator generator;
    private final RandomState randomState;
    private final RegistryAccess registries;
    private final PalettedContainerFactory containers;
    private final DimensionType dimensionType;
    private final long seed;
    private final StructureManager noStructures;
    private final WorldBorder worldBorder = new WorldBorder();
    private final LevelData levelData = new ClientLevel.ClientLevelData(Difficulty.NORMAL, false, false);
    private final Map<ChunkPos, ProtoChunk> chunks = new ConcurrentHashMap<>();
    private RandomSource random = RandomSource.create(0L);
    private ChunkPos decorated = ChunkPos.ZERO;

    PreviewLevel(PreviewChunkGenerator generator, RandomState randomState, RegistryAccess registries, PalettedContainerFactory containers,
                 DimensionType dimensionType, long seed) {
        this.generator = generator;
        this.randomState = randomState;
        this.registries = registries;
        this.containers = containers;
        this.dimensionType = dimensionType;
        this.seed = seed;
        this.noStructures = new StructureManager(this, new WorldOptions(seed, false, false), null);
    }

    public ChunkGenerator generator() {
        return this.generator;
    }

    PalettedContainerFactory containers() {
        return this.containers;
    }

    CompletableFuture<ChunkAccess> buildTerrain(ChunkPos pos) {
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, this, this.containers, null);
        this.chunks.put(pos, chunk);
        NoiseBiomeResolver biomes = this.generator.getBiomeSource().createUncachedResolver(this.randomState);
        return this.generator.createBiomes(biomes, this.randomState, chunk)
                .thenCompose(c -> {
                    chunk.setPersistedStatus(ChunkStatus.BIOMES);
                    return this.generator.buildTerrain(c, Blender.empty(), this.randomState, this.noStructures, null,
                            c.collectBiomesInPalette(new HashSet<>()));
                })
                .thenApply(c -> {
                    Heightmap.primeHeightmaps(c, ChunkStatus.FINAL_HEIGHTMAPS);
                    Heightmap.copyHeightmap(c, Heightmap.Types.WORLD_SURFACE, Heightmap.Types.WORLD_SURFACE_WG);
                    Heightmap.copyHeightmap(c, Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.OCEAN_FLOOR_WG);
                    chunk.setPersistedStatus(ChunkStatus.TERRAIN);
                    return c;
                });
    }

    /** The eight chunks around it need their terrain. */
    void decorate(ChunkPos pos) {
        this.decorated = pos;
        this.random = this.randomState.getOrCreateRandomFactory(DECORATION_RANDOM).at(pos.getWorldPosition());
        ProtoChunk chunk = this.chunks.get(pos);
        this.generator.applyBiomeDecoration(this, chunk, this.noStructures);
        chunk.setPersistedStatus(ChunkStatus.FEATURES);
    }

    private @Nullable ProtoChunk chunkAt(BlockPos pos) {
        return this.chunks.get(new ChunkPos(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())));
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        ProtoChunk chunk = chunkAt(pos);
        return chunk == null ? AIR : chunk.getBlockState(pos);
    }

    @Override
    public boolean ensureCanWrite(BlockPos pos) {
        return this.decorated.getChessboardDistance(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) <= 1;
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, int updateFlags, int updateLimit) {
        ProtoChunk chunk = ensureCanWrite(pos) ? chunkAt(pos) : null;
        if (chunk == null) {
            return false;
        }
        chunk.setBlockState(pos, state, updateFlags);
        return true;
    }

    @Override
    public int getHeight(Heightmap.Types type, int x, int z) {
        ProtoChunk chunk = this.chunks.get(new ChunkPos(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)));
        return chunk == null ? getMinY() : chunk.getHeight(type, x & 15, z & 15) + 1;
    }

    @Override
    public @Nullable ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate) {
        ProtoChunk chunk = this.chunks.get(new ChunkPos(chunkX, chunkZ));
        if (chunk == null && loadOrGenerate) {
            throw new IllegalStateException("Chunk " + chunkX + ", " + chunkZ + " is not part of the preview");
        }
        return chunk;
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return this.chunks.containsKey(new ChunkPos(chunkX, chunkZ));
    }

    @Override
    public Holder<Biome> getUncachedBiome(int x, int y, int z) {
        return this.generator.getBiomeSource().createUncachedResolver(this.randomState)
                .getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
    }

    @Override
    public ServerLevel getLevel() {
        return null;
    }

    @Override
    public @Nullable MinecraftServer getServer() {
        return null;
    }

    @Override
    public ChunkSource getChunkSource() {
        throw new UnsupportedOperationException("A preview has no chunk source");
    }

    @Override
    public LevelLightEngine getLightEngine() {
        throw new UnsupportedOperationException("A preview has no light engine");
    }

    @Override
    public LevelData getLevelData() {
        return this.levelData;
    }

    @Override
    public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
        return new DifficultyInstance(Difficulty.NORMAL, 0L, 0L, 0.0F);
    }

    @Override
    public RegistryAccess registryAccess() {
        return this.registries;
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return FeatureFlags.DEFAULT_FLAGS;
    }

    @Override
    public WorldBorder getWorldBorder() {
        return this.worldBorder;
    }

    @Override
    public DimensionType dimensionType() {
        return this.dimensionType;
    }

    @Override
    public long getSeed() {
        return this.seed;
    }

    @Override
    public RandomSource getRandom() {
        return this.random;
    }

    @Override
    public int getSeaLevel() {
        return this.generator.getSeaLevel();
    }

    @Override
    public int getMinY() {
        return this.generator.getMinY();
    }

    @Override
    public int getHeight() {
        return this.generator.getGenDepth();
    }
}
