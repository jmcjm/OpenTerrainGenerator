package com.pg85.otg.shared.distanthorizons;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributeReader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.LevelTickAccess;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * A small flat world of one biome that wraps around at its edges, for trees and objects to be placed in. Everything
 * written stays in this object, and entities, block entities and scheduled ticks are dropped. Used by one
 * {@link SamplingThread}, for which the real level behind {@link #getLevel()} has no chunks and no structures.
 */
final class SampleLevel implements WorldGenLevel {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int MASK = Canopy.SIZE - 1;

    private final ServerLevel level;
    private final Holder<Biome> biome;
    private final int seaLevel;
    private final RandomSource random;
    private final ChunkAccess emptyChunk;
    private final int minY;
    private final int height;
    /** The terrain, by column and by index from the bottom of the world; one array can serve many columns. */
    private final BlockState[][] terrain = new BlockState[Canopy.SIZE * Canopy.SIZE][];
    private final int[] terrainTop = new int[Canopy.SIZE * Canopy.SIZE];
    private final int[] groundTop = new int[Canopy.SIZE * Canopy.SIZE];
    private final int[] highest = new int[Canopy.SIZE * Canopy.SIZE];
    private final Int2ObjectOpenHashMap<BlockState> placed = new Int2ObjectOpenHashMap<>();
    private long subTicks;

    /** @param emptyChunk handed to everybody who asks for a chunk; nothing may be read from it but its emptiness */
    SampleLevel(ServerLevel level, Holder<Biome> biome, int seaLevel, RandomSource random, ChunkAccess emptyChunk) {
        this.level = level;
        this.biome = biome;
        this.seaLevel = seaLevel;
        this.random = random;
        this.emptyChunk = emptyChunk;
        this.minY = level.getMinY();
        this.height = level.getHeight();
    }

    private static int column(int blockX, int blockZ) {
        return (blockX & MASK) * Canopy.SIZE + (blockZ & MASK);
    }

    private int key(int column, int index) {
        return column * this.height + index;
    }

    /** @param groundTop index above the highest solid block, {@code top} above the highest block that is not air */
    void setTerrain(int blockX, int blockZ, BlockState[] blocks, int groundTop, int top) {
        int column = column(blockX, blockZ);
        this.terrain[column] = blocks;
        this.groundTop[column] = groundTop;
        this.terrainTop[column] = top;
        this.highest[column] = top;
    }

    /**
     * What stands above the ground of a column, without plants that have no body.
     *
     * @param floating counts heights from the water surface instead, and looks as deep as {@code draught} below it
     */
    Canopy.@Nullable Stack stackAt(int blockX, int blockZ, boolean floating, int draught) {
        int column = column(blockX, blockZ);
        int start = floating ? Math.max(this.terrainTop[column] - draught, this.groundTop[column]) : this.groundTop[column];
        int bottom = -1;
        int top = -1;
        BlockState[] blocks = new BlockState[Math.max(this.highest[column] - start, 0)];
        for (int i = 0; i < blocks.length; i++) {
            BlockState state = this.placed.get(key(column, start + i));
            if (state != null && FarTerrain.isVisibleFromAfar(state)) {
                blocks[i] = FarTerrain.simplify(state);
                bottom = bottom < 0 ? i : bottom;
                top = i + 1;
            }
        }
        int offset = floating ? start - this.terrainTop[column] : 0;
        return top < 0 ? null : new Canopy.Stack(bottom + offset, Arrays.copyOfRange(blocks, bottom, top));
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        int index = pos.getY() - this.minY;
        if (index < 0 || index >= this.height) {
            return AIR;
        }
        int column = column(pos.getX(), pos.getZ());
        BlockState state = this.placed.get(key(column, index));
        return state != null ? state : this.terrain[column][index];
    }

    @Override
    public boolean setBlock(BlockPos pos, BlockState state, int updateFlags, int updateLimit) {
        int index = pos.getY() - this.minY;
        if (index < 0 || index >= this.height) {
            return false;
        }
        int column = column(pos.getX(), pos.getZ());
        this.placed.put(key(column, index), state);
        if (!state.isAir()) {
            this.highest[column] = Math.max(this.highest[column], index + 1);
        }
        return true;
    }

    @Override
    public boolean removeBlock(BlockPos pos, boolean movedByPiston) {
        return setBlock(pos, AIR, 3, 0);
    }

    @Override
    public boolean destroyBlock(BlockPos pos, boolean dropResources, @Nullable Entity breaker, int updateLimit) {
        return !getBlockState(pos).isAir() && setBlock(pos, AIR, 3, updateLimit);
    }

    /** As in a chunk that is being decorated: the maps for world generation keep the bare terrain, the others follow. */
    @Override
    public int getHeight(Heightmap.Types type, int blockX, int blockZ) {
        int column = column(blockX, blockZ);
        if (type == Heightmap.Types.WORLD_SURFACE_WG) {
            return this.minY + this.terrainTop[column];
        }
        if (type == Heightmap.Types.OCEAN_FLOOR_WG) {
            return this.minY + this.groundTop[column];
        }
        Predicate<BlockState> counts = type.isOpaque();
        for (int index = this.highest[column] - 1; index >= 0; index--) {
            BlockState state = this.placed.get(key(column, index));
            if (counts.test(state != null ? state : this.terrain[column][index])) {
                return this.minY + index + 1;
            }
        }
        return this.minY;
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Override
    public boolean isStateAtPosition(BlockPos pos, Predicate<BlockState> predicate) {
        return predicate.test(getBlockState(pos));
    }

    @Override
    public boolean isFluidAtPosition(BlockPos pos, Predicate<FluidState> predicate) {
        return predicate.test(getFluidState(pos));
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public @Nullable ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus status, boolean loadOrGenerate) {
        // Null sends the biome lookups of LevelReader to getUncachedBiome.
        return loadOrGenerate ? this.emptyChunk : null;
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return true;
    }

    @Override
    public Holder<Biome> getUncachedBiome(int x, int y, int z) {
        return this.biome;
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        return layer == LightLayer.SKY ? 15 : 0;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darkening) {
        return 15 - darkening;
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return this.level.getLightEngine();
    }

    @Override
    public ServerLevel getLevel() {
        return this.level;
    }

    @Override
    public @Nullable MinecraftServer getServer() {
        return this.level.getServer();
    }

    @Override
    public ChunkSource getChunkSource() {
        return this.level.getChunkSource();
    }

    @Override
    public RegistryAccess registryAccess() {
        return this.level.registryAccess();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return this.level.enabledFeatures();
    }

    @Override
    public EnvironmentAttributeReader environmentAttributes() {
        return EnvironmentAttributeReader.EMPTY;
    }

    @Override
    public LevelData getLevelData() {
        return this.level.getLevelData();
    }

    @Override
    public DifficultyInstance getCurrentDifficultyAt(BlockPos pos) {
        return new DifficultyInstance(this.level.getDifficulty(), 0L, 0L, 0.0F);
    }

    @Override
    public WorldBorder getWorldBorder() {
        return this.level.getWorldBorder();
    }

    @Override
    public DimensionType dimensionType() {
        return this.level.dimensionType();
    }

    @Override
    public long getSeed() {
        return this.level.getSeed();
    }

    @Override
    public RandomSource getRandom() {
        return this.random;
    }

    @Override
    public int getSeaLevel() {
        return this.seaLevel;
    }

    @Override
    public int getMinY() {
        return this.minY;
    }

    @Override
    public int getHeight() {
        return this.height;
    }

    @Override
    public int getSkyDarken() {
        return 0;
    }

    @Override
    public boolean isClientSide() {
        return false;
    }

    @Override
    public long nextSubTickCount() {
        return this.subTicks++;
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return BlackholeTickAccess.emptyLevelList();
    }

    @Override
    public boolean addFreshEntity(Entity entity) {
        return false;
    }

    @Override
    public void addFreshEntityWithPassengers(Entity entity) {
    }

    @Override
    public List<Entity> getEntities(@Nullable Entity except, AABB box, @Nullable Predicate<? super Entity> selector) {
        return List.of();
    }

    @Override
    public <T extends Entity> List<T> getEntities(EntityTypeTest<Entity, T> type, AABB box, Predicate<? super T> selector) {
        return List.of();
    }

    @Override
    public List<? extends Player> players() {
        return List.of();
    }

    @Override
    public void playSound(@Nullable Entity except, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
    }

    @Override
    public void addParticle(ParticleOptions particle, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
    }

    @Override
    public void levelEvent(@Nullable Entity source, int type, BlockPos pos, int data) {
    }

    @Override
    public void gameEvent(Holder<GameEvent> gameEvent, Vec3 position, GameEvent.Context context) {
    }
}
