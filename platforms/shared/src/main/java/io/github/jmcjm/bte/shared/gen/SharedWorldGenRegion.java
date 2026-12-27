package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.interfaces.IEntityFunction;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.interfaces.IUndergroundBiomeMap;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.Vec3;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.gen.DecorationArea;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.shared.util.EntityTypeResolver;
import io.github.jmcjm.bte.shared.util.SharedNBTHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import io.github.jmcjm.bte.util.minecraft.TreeType;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.CaveFeatures;
import net.minecraft.data.worldgen.features.EndFeatures;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.animal.AgeableWaterCreature;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.storage.TagValueInput;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public abstract class SharedWorldGenRegion extends LocalWorldGenRegion {
    private static final Logger LOGGER = LogUtils.getLogger();
    // Entity() runs for every copy of an object, so a broken one is reported once, not once per chunk.
    private static final Set<String> REPORTED_ENTITY_ERRORS = ConcurrentHashMap.newKeySet();

    // MonsterRoomFeature is a stateless record, so one instance serves every placement.
    private static final Feature MONSTER_ROOM = new MonsterRoomFeature();

    private final DimensionPresetConfig presetConfig;
    private final BTEWorldInfo bteWorldInfo;
    protected final WorldGenLevel worldGenLevel;
    private final PlacedShapes shapes;
    protected final ChunkGenerator chunkGenerator;
    private final int EMPTY;

    private IUndergroundBiomeMap undergroundMask;
    private int activeUndergroundBiomeId = -1;
    /** Columns of the decoration area that got a block, see {@link #freezeDecoratedNeighbours}. */
    private final BitSet writtenColumns = new BitSet(DecorationArea.WIDTH * DecorationArea.HEIGHT);

    protected SharedWorldGenRegion(
        String presetFolderName,
        IPluginConfig pluginConfig,
        DimensionPresetConfig presetConfig,
        BTEWorldInfo bteWorldInfo,
        WorldGenLevel worldGenLevel,
        ChunkAccess chunkAccess,
        ChunkGenerator chunkGenerator,
        BTEChunkGenerator internalGenerator
    ) {
        super(
            presetFolderName,
            pluginConfig,
            presetConfig,
            chunkAccess.getPos().x(),
            chunkAccess.getPos().z(),
            internalGenerator.getCachedBiomeProvider()
        );
        this.presetConfig = presetConfig;
        this.bteWorldInfo = bteWorldInfo;
        this.worldGenLevel = worldGenLevel;
        this.chunkGenerator = chunkGenerator;
        this.EMPTY = bteWorldInfo.getEmptyChunkIndex();
        this.shapes = new PlacedShapes(worldGenLevel, this::inWriteZone, this::neighboursInWriteZone, this::sectionMayConnect);
    }

    /** Block shapes wait for {@link #finishShapes()}, so they do not depend on the order blocks are written in. */
    public void deferShapes() {
        this.shapes.deferUntilFinish();
    }

    public void finishShapes() {
        chunksAround(this.decorationArea.getChunkBeingDecorated().getChunkX(), this.decorationArea.getChunkBeingDecorated().getChunkZ())
            .forEach(this.shapes::dropReplacedMarks);
        this.shapes.finish();
    }

    private List<ChunkAccess> chunksAround(int chunkX, int chunkZ) {
        List<ChunkAccess> chunks = new ArrayList<>(9);
        for (int x = chunkX - 1; x <= chunkX + 1; x++) {
            for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
                chunks.add(this.worldGenLevel.getChunk(x, z));
            }
        }
        return chunks;
    }

    @Override
    public void keepFluidStill(int x, int y, int z) {
        this.shapes.keepFluidStill(new BlockPos(x, y, z));
    }

    /** Lays snow and ice on one column. */
    public interface ColumnFreezer {
        void freeze(int x, int z);
    }

    /**
     * Objects reach into the chunks around the one being decorated. A chunk decorated earlier has had its snow and ice
     * by then, so the columns written there get theirs here. The other chunks freeze themselves later.
     *
     * @param freezers how a chunk is frozen, or null if it is not
     */
    public void freezeDecoratedNeighbours(Function<ChunkPos, @Nullable ColumnFreezer> freezers) {
        ChunkCoordinate own = this.decorationArea.getChunkBeingDecorated();
        for (int chunkX = 0; chunkX < 3; chunkX++) {
            for (int chunkZ = 0; chunkZ < 3; chunkZ++) {
                if (chunkX == 1 && chunkZ == 1) {
                    continue;
                }
                ChunkPos chunk = new ChunkPos(own.getChunkX() + chunkX - 1, own.getChunkZ() + chunkZ - 1);
                ColumnFreezer freezer = null;
                for (int i = 0; i < 256; i++) {
                    int x = chunkX * 16 + (i >> 4);
                    int z = chunkZ * 16 + (i & 15);
                    if (!this.writtenColumns.get(x * DecorationArea.HEIGHT + z)) {
                        continue;
                    }
                    if (freezer == null) {
                        if (!this.worldGenLevel.getChunk(chunk.x(), chunk.z()).getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)) {
                            break;
                        }
                        freezer = freezers.apply(chunk);
                        if (freezer == null) {
                            break;
                        }
                    }
                    freezer.freeze(this.decorationArea.getLeft() + x, this.decorationArea.getTop() + z);
                }
            }
        }
    }

    private void markWritten(int x, int z) {
        if (this.decorationArea != null && this.decorationArea.isInAreaBeingDecorated(x, z)) {
            this.writtenColumns.set((x - this.decorationArea.getLeft()) * DecorationArea.HEIGHT + z - this.decorationArea.getTop());
        }
    }

    protected LocalMaterialData fromBlockState(BlockState blockState) {
        return SharedMaterialData.ofBlockState(blockState);
    }

    protected BlockState toBlockState(LocalMaterialData material) {
        return ((SharedMaterialData) material).getState();
    }

    protected CompoundTag convertNBT(NamedBinaryTag tag) {
        return SharedNBTHelper.getNMSFromNBTTagCompound(tag);
    }

    protected abstract BTEChunkGenerator getInternalGenerator();

    protected abstract LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z);

    protected abstract int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow);

    @Override
    public BTEWorldInfo getWorldInfo() {
        return this.bteWorldInfo;
    }

    @Override
    public long getSeed() {
        long worldSeed = worldGenLevel.getSeed();
        return this.chunkGenerator instanceof SharedBTEChunkGenerator generator ? generator.bteSeed(worldSeed) : worldSeed;
    }

    @Override
    public ChunkCoordinate getSpawnChunk() {
        if (this.getConfig().getSpawnSettings().isSpawnPointSet()) {
            return ChunkCoordinate.fromBlockCoords(
                this.getConfig().getSpawnSettings().getSpawnPointX(),
                this.getConfig().getSpawnSettings().getSpawnPointZ()
            );
        } else {
            BlockPos spawnPos = this.worldGenLevel.getLevel().getRespawnData().pos();
            return ChunkCoordinate.fromBlockCoords(spawnPos.getX(), spawnPos.getZ());
        }
    }

    @Override
    public ICachedBiomeProvider getCachedBiomeProvider() {
        return getInternalGenerator().getCachedBiomeProvider();
    }

    @Override
    public IBiome getBiomeForDecoration(int x, int z) {
        // TOOD: Don't use this.decorationArea == null for worldgenregions
        // doing things outside of population, split up worldgenregion
        // into separate classes, one for decoration, one for non-decoration.
        return this.decorationBiomeCache != null ?
            this.decorationBiomeCache.getBiome(x, z) :
            this.getCachedBiomeProvider().getBiome(x, z);
    }

    @Override
    public BiomeSettings getBiomeConfigForDecoration(int worldX, int worldZ) {
        // TOOD: Don't use this.decorationArea == null for worldgenregions
        // doing things outside of population, split up worldgenregion
        // into separate classes, one for decoration, one for non-decoration.
        return this.decorationBiomeCache != null ?
            this.decorationBiomeCache.getBiomeConfig(worldX, worldZ) :
            this.getCachedBiomeProvider().getBiomeConfig(worldX, worldZ);
    }

    @Override
    public boolean placeTree(TreeType type, Random rand, int x, int y, int z) {
        if (isOutsideWorldHeight(y)) {
            return false;
        }
        BlockPos pos = new BlockPos(x, y, z);

        var r = worldGenLevel.registryAccess().lookup(Registries.FEATURE);
        if (r.isEmpty()) {
            BTELog.fatal("Failed to get registry for features.");
            return true; // keep it from trying again
        }
        var featureRegistry = r.get();

        try {
            Optional<Feature> tree;
            switch (type) {
                case Tree -> tree = featureRegistry.getOptional(TreeFeatures.OAK);
                case BigTree -> tree = featureRegistry.getOptional(TreeFeatures.FANCY_OAK);
                case Forest, Birch -> tree = featureRegistry.getOptional(TreeFeatures.BIRCH);
                case TallBirch -> tree = featureRegistry.getOptional(TreeFeatures.SUPER_BIRCH_BEES_0002);
                case HugeMushroom -> {
                    if (rand.nextBoolean()) {
                        tree = featureRegistry.getOptional(TreeFeatures.HUGE_BROWN_MUSHROOM);
                    } else {
                        tree = featureRegistry.getOptional(TreeFeatures.HUGE_RED_MUSHROOM);
                    }
                }
                case HugeRedMushroom -> tree = featureRegistry.getOptional(TreeFeatures.HUGE_RED_MUSHROOM);
                case HugeBrownMushroom -> tree = featureRegistry.getOptional(TreeFeatures.HUGE_BROWN_MUSHROOM);
                case SwampTree -> tree = featureRegistry.getOptional(TreeFeatures.SWAMP_OAK);
                case Taiga1 -> tree = featureRegistry.getOptional(TreeFeatures.PINE);
                case Taiga2 -> tree = featureRegistry.getOptional(TreeFeatures.SPRUCE);
                case JungleTree -> tree = featureRegistry.getOptional(TreeFeatures.MEGA_JUNGLE_TREE);
                case CocoaTree -> tree = featureRegistry.getOptional(TreeFeatures.JUNGLE_TREE);
                case GroundBush -> tree = featureRegistry.getOptional(TreeFeatures.JUNGLE_BUSH);
                case Acacia -> tree = featureRegistry.getOptional(TreeFeatures.ACACIA);
                case DarkOak -> tree = featureRegistry.getOptional(TreeFeatures.DARK_OAK);
                case HugeTaiga1 -> tree = featureRegistry.getOptional(TreeFeatures.MEGA_PINE);
                case HugeTaiga2 -> tree = featureRegistry.getOptional(TreeFeatures.MEGA_SPRUCE);
                case CrimsonFungi -> tree = featureRegistry.getOptional(TreeFeatures.CRIMSON_FUNGUS_PLANTED);
                case WarpedFungi -> tree = featureRegistry.getOptional(TreeFeatures.WARPED_FUNGUS_PLANTED);
                case ChorusPlant -> tree = featureRegistry.getOptional(EndFeatures.CHORUS_PLANT);
                case Mangrove -> tree = featureRegistry.getOptional(TreeFeatures.MANGROVE);
                case TallMangrove -> tree = featureRegistry.getOptional(TreeFeatures.TALL_MANGROVE);
                case Cherry -> tree = featureRegistry.getOptional(TreeFeatures.CHERRY);
                default -> throw new RuntimeException("Failed to handle tree of type " + type);
            }
            if (tree.isEmpty()) {
                return false;
            }
            Feature feature = tree.get();
            BooleanSupplier place = () -> feature.place(worldGenLevel, chunkGenerator, worldGenLevel.getRandom(), pos);
            if (!(this.worldGenLevel instanceof WorldGenRegion)) {
                return place.getAsBoolean();
            }
            ChunkCoordinate decorated = this.decorationArea.getChunkBeingDecorated();
            return GenerationTicks.withoutBlockTicks(chunksAround(decorated.getChunkX(), decorated.getChunkZ()), place);
        } catch (NullPointerException | IndexOutOfBoundsException ex) {
            treeFailed(type, ex);
            // Return true to prevent further attempts.
            return true;
        }
    }

    protected void treeFailed(TreeType type, RuntimeException failure) {
        BTELog.error(LogCategory.DECORATION, "Treegen caused an error: {}", (Object) failure.getStackTrace());
    }

    @Override
    public LocalMaterialData getMaterial(int x, int y, int z) {
        if (isOutsideBounds(x, y, z)) {
            return null;
        }

        return getMaterialDirect(x, y, z);
    }

    @Override
    public LocalMaterialData getMaterial(int x, int y, int z, Vec3 vec) {
        return getMaterial(x + vec.dx(), y + vec.dy(), z + vec.dz());
    }

    private boolean isOutsideBounds(int x, int y, int z) {
        return isOutsideWorldHeight(y) || isOutsideDecorationArea(x, z);
    }

    private boolean isOutsideWorldHeight(int y) {
        return y > bteWorldInfo.maxY() || y < bteWorldInfo.minY();
    }

    private boolean isOutsideDecorationArea(int x, int z) {
        return !this.decorationArea.isInAreaBeingDecorated(x, z);
    }

    @Override
    public LocalMaterialData getMaterialDirect(int x, int y, int z) {
        return fromBlockState(this.worldGenLevel.getBlockState(new BlockPos(x, y, z)));
    }

    @Override
    public int getBlockAboveLiquidHeight(int x, int z) {
        int highestY = getHighestBlockYAt(x, z, false, true, false, false, false);
        if (highestY > EMPTY) {
            return highestY + 1;
        } else {
            return EMPTY;
        }
    }

    @Override
    public int getHighestSolidBlockAt(int x, int z) {
        return getHighestBlockYAt(x, z, true, false, true, false, false);
    }

    @Override
    public int getHighestYAt(int x, int z) {
        return getHighestBlockYAt(x, z, true, true, false, false, false);
    }

    @Override
    public int getBlockAboveSolidHeight(int x, int z) {
        int highestY = getHighestBlockYAt(x, z, true, false, true, true, false);
        if (highestY > EMPTY) {
            return highestY + 1;
        } else {
            return EMPTY;
        }
    }

    @Override
    public int getHighestBlockAboveYAt(int x, int z) {
        int highestY = getHighestBlockYAt(x, z, true, true, false, false, false);
        if (highestY > EMPTY) {
            return highestY + 1;
        } else {
            return EMPTY;
        }
    }

    @Override
    public int getHighestBlockYAt(
        int x,
        int z,
        boolean findSolid,
        boolean findLiquid,
        boolean ignoreLiquid,
        boolean ignoreSnow,
        boolean ignoreLeaves
    ) {
        if (isOutsideDecorationArea(x, z)) {
            return EMPTY;
        }

        // Minecraft stops updating the _WG heightmaps when decoration starts, so they miss blocks placed since.
        int heightMapY = worldGenLevel.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);

        return getHighestBlockYAt(
            worldGenLevel,
            x,
            heightMapY,
            z,
            findSolid,
            findLiquid,
            ignoreLiquid,
            ignoreSnow,
            ignoreLeaves
        );
    }

    protected int getHighestBlockYAt(
        WorldGenLevel worldGenLevel,
        int internalX,
        int heightMapY,
        int internalZ,
        boolean findSolid,
        boolean findLiquid,
        boolean ignoreLiquid,
        boolean ignoreSnow,
        boolean ignoreLeaves
    ) {
        LocalMaterialData material;
        boolean isSolid;
        boolean isLiquid;
        BlockState blockState;
        Block block;

        for (int i = heightMapY; i >= 0; i--) {
            blockState = worldGenLevel.getBlockState(new BlockPos(internalX, i, internalZ));
            block = blockState.getBlock();
            material = fromBlockState(blockState);
            isLiquid = material.isLiquid();
            isSolid =
                (
                    (
                        material.isSolid() &&
                        (!ignoreLeaves || (!material.isLog() && !material.isLeaves()))
                    )
                    ||
                    (
                        !ignoreLeaves && material.isLeaves()
                    ) || (
                        !ignoreSnow &&
                        block == Blocks.SNOW
                    )
                );
            if (!(ignoreLiquid && isLiquid)) {
                if ((findSolid && isSolid) || (findLiquid && isLiquid)) {
                    return i;
                }
                if ((findSolid && isLiquid) || (findLiquid && isSolid)) {
                    return EMPTY;
                }
            }
        }

        // Can happen if this is a worldGenLevel filled with air
        return EMPTY;
    }

    @Override
    public int getHeightMapHeight(int x, int z) {
        return this.worldGenLevel.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
    }

    @Override
    public int getLightLevel(int x, int y, int z) {
        if (isOutsideBounds(x, y, z)) {
            return -1;
        }

        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        // Check if the chunk has been lit, otherwise cancel.
        if (worldGenLevel.getChunk(chunkX, chunkZ).getPersistedStatus().isOrAfter(ChunkStatus.LIGHT)) {
            // Get the light level of the block state? Different from old behaviour
            // TODO: Check that this does not break in 1.20
            return this.worldGenLevel.getLightEmission(new BlockPos(x, y, z));
        }
        return -1;
    }

    @Override
    public void beginUndergroundBiomeMask(IUndergroundBiomeMap map, int activeUndergroundBiomeId) {
        this.undergroundMask = map;
        this.activeUndergroundBiomeId = activeUndergroundBiomeId;
    }

    @Override
    public void endUndergroundBiomeMask() {
        this.undergroundMask = null;
        this.activeUndergroundBiomeId = -1;
    }

    private boolean maskedOut(int x, int y, int z) {
        IUndergroundBiomeMap m = this.undergroundMask;
        return m != null && m.getUndergroundBiomeId(x, y, z) != this.activeUndergroundBiomeId;
    }

    // TODO: Only used by resources using 3x3 decoration atm (so icebergs). Align all resources
    // to use 3x3, make them use the decoration cache and remove this method.
    @Override
    public void setBlockDirect(int x, int y, int z, LocalMaterialData material) {
        if (maskedOut(x, y, z)) return;
        if (material == null || material.isEmpty()) {
            return;
        }
        BiomeSettings biomeConfig = this.getCachedBiomeProvider().getBiomeConfig(x, z, true);
        if (biomeConfig.getSurfaceSettings().getReplacedBlocks() != null) {
            material = material.parseWithBiomeAndHeight(
                biomeConfig.biomeConfigsHaveReplacement(),
                biomeConfig.getSurfaceSettings().getReplacedBlocks(),
                y
            );
        }
        BlockState state = toBlockState(material);
        if (state == null) {
            return;
        }
        this.worldGenLevel.setBlock(new BlockPos(x, y, z), state, 18);
        markWritten(x, z);
    }

    @Override
    public void setBlock(int x, int y, int z, LocalMaterialData material) {
        if (maskedOut(x, y, z)) return;
        setBlock(x, y, z, material, null, null);
    }

    @Override
    public void setBlock(int x, int y, int z, LocalMaterialData material, NamedBinaryTag metaDataTag) {
        if (maskedOut(x, y, z)) return;
        setBlock(x, y, z, material, metaDataTag, null);
    }

    @Override
    public void setBlock(int x, int y, int z, LocalMaterialData material, ReplaceBlockMatrix replaceBlocksMatrix) {
        if (maskedOut(x, y, z)) return;
        setBlock(x, y, z, material, null, replaceBlocksMatrix);
    }

    /**
     * {@link Block#updateFromNeighbourShapes} that may change properties but never removes the block:
     * mid-placement, vanilla would delete a double plant half before its other half is written.
     */
    static BlockState updateShapeKeepingBlock(BlockState state, LevelAccessor level, ScheduledTickAccess ticks, BlockPos pos) {
        if (state.is(Blocks.VINE)) {
            return VineFaces.withoutLooseTop(state, level, pos);
        }
        BlockState result = state;
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        for (Direction direction : UPDATE_SHAPE_ORDER) {
            neighbour.setWithOffset(pos, direction);
            BlockState next = result.updateShape(level, ticks, pos, direction, neighbour,
                level.getBlockState(neighbour), level.getRandom());
            if (!next.isAir() && !(next.getBlock() instanceof LiquidBlock)) {
                result = next;
            }
        }
        return result;
    }

    // 1.12 objects store no species in an upper half, so both halves follow the lower one.
    private BlockState matchDoublePlantHalves(BlockState state, BlockPos pos) {
        if (!(state.getBlock() instanceof DoublePlantBlock)) {
            return state;
        }
        if (state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = this.worldGenLevel.getBlockState(pos.below());
            if (below.getBlock() instanceof DoublePlantBlock && below.getBlock() != state.getBlock()
                    && below.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
                return below.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
            }
        } else {
            BlockPos abovePos = pos.above();
            BlockState above = this.worldGenLevel.getBlockState(abovePos);
            if (above.getBlock() instanceof DoublePlantBlock && above.getBlock() != state.getBlock()
                    && above.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER
                    && !maskedOut(abovePos.getX(), abovePos.getY(), abovePos.getZ())) {
                this.worldGenLevel.setBlock(abovePos, state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 18);
            }
        }
        return state;
    }

    // BlockBehaviour.UPDATE_SHAPE_ORDER is protected.
    private static final Direction[] UPDATE_SHAPE_ORDER = {
        Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.DOWN, Direction.UP
    };

    private boolean sectionMayConnect(long section) {
        if (!inWriteZone(SectionPos.of(section).origin())) {
            return false;
        }
        ChunkAccess chunk = this.worldGenLevel.getChunk(SectionPos.x(section), SectionPos.z(section));
        int index = chunk.getSectionIndexFromSectionY(SectionPos.y(section));
        return index >= 0 && index < chunk.getSectionsCount() && chunk.getSection(index).maybeHas(PlacedShapes::connectsToNeighbours);
    }

    private boolean inWriteZone(BlockPos pos) {
        // A WorldGenRegion answers the same in ensureCanWrite, but logs an error for every position outside.
        return this.worldGenLevel instanceof WorldGenRegion region ? region.isWithinWriteZone(pos) : this.worldGenLevel.ensureCanWrite(pos);
    }

    /**
     * Since 26.1 a WorldGenRegion logs an ERROR ("Detected unsafe terrain read during worldgen")
     * for every read outside its write zone, so shapes are only recomputed when all horizontal
     * neighbours of {@code pos} are inside it.
     */
    private boolean neighboursInWriteZone(BlockPos pos) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (!inWriteZone(pos.relative(dir))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setBlock(
        int x,
        int y,
        int z,
        LocalMaterialData material,
        NamedBinaryTag nbt,
        ReplaceBlockMatrix replaceBlocksMatrix
    ) {
        if (maskedOut(x, y, z)) return;
        if (isOutsideWorldHeight(y)) {
            return;
        }
        if (material == null || material.isEmpty()) {
            return;
        }
        if (replaceBlocksMatrix != null) {
            material = material.parseWithBiomeAndHeight(
                this.presetConfig.isBiomeConfigsHaveReplacement(),
                replaceBlocksMatrix,
                y
            );
        }
        BlockPos pos = new BlockPos(x, y, z);
        BlockState placedState = toBlockState(material);
        if (placedState == null) {
            return;
        }
        placedState = matchDoublePlantHalves(placedState, pos);
        boolean opens = placedState.isAir() && neighboursInWriteZone(pos) && !this.worldGenLevel.getBlockState(pos).isAir();
        // Notify world: (2 | 16) == update client, don't update observers
        this.worldGenLevel.setBlock(pos, placedState, 18);
        markWritten(x, z);

        // Flag 18 skips neighbour updates, so connecting blocks (panes, bars, fences, walls) get their shape here.
        this.shapes.placed(pos, placedState);
        if (opens) {
            this.shapes.opened(pos);
        }

        if (material.isLiquid()) {
            // TODO: Do fluid ticks
        } else if (material.isMaterial(LocalMaterials.COMMAND_BLOCK)) {
            // TODO: Tick command blocks
        }

        if (nbt != null) {
            this.attachTag(x, y, z, nbt, worldGenLevel.getBlockState(pos));
        }
    }

    private void attachTag(int x, int y, int z, NamedBinaryTag Tag, BlockState state) {
        CompoundTag nms = convertNBT(Tag);
        nms.put("x", IntTag.valueOf(x));
        nms.put("y", IntTag.valueOf(y));
        nms.put("z", IntTag.valueOf(z));

        BlockEntity tileEntity = GameInternals.placedBlockEntity(this.worldGenLevel, new BlockPos(x, y, z), state);
        if (tileEntity != null) {
            try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(tileEntity.problemPath(), LOGGER)) {
                tileEntity.loadCustomOnly(TagValueInput.create(reporter, this.worldGenLevel.registryAccess(), nms));
            }
        } else {
            BTELog.error(LogCategory.CUSTOM_OBJECTS,
                "Skipping tile entity with id {}, cannot be placed at {},{},{}",
                nms.getStringOr("id", ""), x, y, z);
        }
    }

    public BlockEntity getBlockEntity(BlockPos blockPos) {
        return this.worldGenLevel.getBlockEntity(blockPos);
    }

    @Override
    public void spawnEntity(IEntityFunction entityData) {
        if (entityData.getY() < bteWorldInfo.minY() || entityData.getY() > bteWorldInfo.maxY()) {
            BTELog.error(LogCategory.CUSTOM_OBJECTS,
                "Failed to spawn mob for Entity() {}, y position out of bounds", entityData.makeString());
            return;
        }

        Optional<EntityType<?>> type = EntityTypeResolver.resolve(entityData.getResourceLocation());
        if (type.isEmpty()) {
            if (REPORTED_ENTITY_ERRORS.add("type " + entityData.getResourceLocation())) {
                BTELog.error(LogCategory.CUSTOM_OBJECTS,
                    "Could not parse mob for Entity() {}, mob type could not be found.", entityData.makeString());
            }
            return;
        }

        // Check for any .txt or .nbt file containing nbt data for the entity
        CompoundTag nbtTagCompound = null;
        String fileName = entityData.getNameTagOrNBTFileName();
        boolean hasNbtFile = fileName != null
            && (fileName.toLowerCase().trim().endsWith(".txt") || fileName.toLowerCase().trim().endsWith(".nbt"));
        if (hasNbtFile) {
            if (fileName.toLowerCase().trim().endsWith(".txt")) {
                try {
                    nbtTagCompound = TagParser.parseCompoundFully(entityData.getMetaData());
                } catch (Exception e) {
                    if (REPORTED_ENTITY_ERRORS.add("nbt " + fileName)) {
                        BTELog.error(LogCategory.CUSTOM_OBJECTS,
                            "Could not parse nbt for Entity() {}, file: {}: {}",
                            entityData.makeString(), fileName, e.getMessage());
                    }
                    return;
                }
                // Specify which type of entity to spawn
                nbtTagCompound.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type.get()).toString());
            } else if (entityData.getNBTTag() != null) {
                nbtTagCompound = convertNBT(entityData.getNBTTag());
            }
        }

        BlockPos blockPos = new BlockPos((int) entityData.getX(), entityData.getY(), (int) entityData.getZ());
        // Entity() offsets reach past the object's blocks; as in 1.12, an entity outside the chunks being
        // decorated is left out, since the generation region cannot hold it. /bte spawn works on the live
        // level, which can.
        if (this.worldGenLevel instanceof WorldGenRegion
            && !this.decorationArea.isInAreaBeingDecorated(blockPos.getX(), blockPos.getZ())) {
            return;
        }
        if (nbtTagCompound != null) {
            prepareNbt(nbtTagCompound, type.get(), blockPos, entityData.makeString());
        }
        for (int r = 0; r < entityData.getGroupSize(); r++) {
            Entity entity = createEntity(entityData, type.get(), nbtTagCompound);
            if (entity == null) {
                return;
            }

            // As in 1.12: never inside a solid block, and water animals (1.12's EntityWaterMob) and guardians
            // only in water. Asking whether a mob breathes under water would also refuse undead and armour stands.
            BlockState blockState = this.worldGenLevel.getBlockState(blockPos);
            boolean needsWater = entity instanceof WaterAnimal || entity instanceof AgeableWaterCreature || entity instanceof Guardian;
            if (fromBlockState(blockState).isSolid() || (needsWater && !blockState.getFluidState().is(FluidTags.WATER))) {
                BTELog.error(LogCategory.CUSTOM_OBJECTS,
                    "Could not spawn entity at {} {} {} for Entity() {}, a solid block was found or a water mob tried to spawn outside of water.",
                    entityData.getX(), entityData.getY(), entityData.getZ(), entityData.makeString());
                // Every member of the group would stand on the same block.
                return;
            }

            // 1.12 treats every EntityLiving (Mob here) this way; other entities (armour stands, item frames,
            // minecarts) are added exactly as their NBT describes them.
            if (entity instanceof Mob mob) {
                // Attach nametag if one was provided via Entity()
                if (fileName != null && !fileName.isEmpty() && !hasNbtFile) {
                    mob.setCustomName(Component.literal(fileName));
                }
                // Make sure Entity() mobs don't de-spawn, regardless of nbt data
                mob.setPersistenceRequired();
                // As in 1.12, only a mob without NBT is finalized: finalizeSpawn re-rolls what the NBT sets
                // (villager age, equipment, handedness).
                if (nbtTagCompound == null) {
                    mob.finalizeSpawn(
                        this.worldGenLevel,
                        this.worldGenLevel.getCurrentDifficultyAt(blockPos),
                        EntitySpawnReason.CHUNK_GENERATION,
                        null
                    );
                }
            }
            this.worldGenLevel.addFreshEntityWithPassengers(entity);
        }
    }

    private Entity createEntity(IEntityFunction entityData, EntityType<?> type, CompoundTag nbtTagCompound) {
        Entity entity = null;
        try {
            if (nbtTagCompound == null) {
                entity = type.create(this.worldGenLevel.getLevel(), EntitySpawnReason.CHUNK_GENERATION);
            } else {
                // Every entity of the tree is placed here: a passenger keeps no position of its own, and the
                // region adds each one by its position.
                entity = EntityType.loadEntityRecursive(
                    nbtTagCompound, this.worldGenLevel.getLevel(),
                    new EntitySpawnRequest(EntitySpawnReason.CHUNK_GENERATION, false), loaded -> {
                        placeEntity(entityData, loaded, true);
                        return loaded;
                    }
                );
            }
        } catch (Exception exception) {
            BTELog.error(LogCategory.CUSTOM_OBJECTS,
                "Could not create entity for Entity() {}, exception: {}",
                entityData.makeString(), exception.getMessage());
            return null;
        }
        if (entity == null) {
            BTELog.error(LogCategory.CUSTOM_OBJECTS,
                "Could not create entity for Entity() {}, MC returned null.", entityData.makeString());
            return null;
        }
        if (nbtTagCompound == null) {
            placeEntity(entityData, entity, false);
        }
        return entity;
    }

    // 1.12 centres the entity on its block (the integer corner pushes it into the walls around it) and keeps the
    // rotation an NBT file gives, so armour stands face the way their file says.
    private void placeEntity(IEntityFunction entityData, Entity entity, boolean fromNbt) {
        entity.snapTo(
            entityData.getX() + 0.5D,
            entityData.getY(),
            entityData.getZ() + 0.5D,
            fromNbt ? turnWithObject(entity, entityData.getRotation()) : this.worldGenLevel.getRandom().nextFloat() * 360.0F,
            fromNbt ? entity.getXRot() : 0.0F
        );
    }

    // Indexed by the counterclockwise quarter turns of the object (IEntityFunction.getRotation()).
    private static final Rotation[] OBJECT_TURN = {
        Rotation.NONE, Rotation.COUNTERCLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.CLOCKWISE_90
    };

    // An entity read from NBT turns with its object like the object's blocks (a hanging entity's side, any facing).
    // OTG 1.12 added a half turn on top; files written for 1.12 carry that half turn in the preset instead.
    private static float turnWithObject(Entity entity, int rotation) {
        return entity.rotate(OBJECT_TURN[Math.floorMod(rotation, 4)]);
    }

    private static void prepareNbt(CompoundTag nbt, EntityType<?> type, BlockPos blockPos, String entityLine) {
        // 1.12 files leave out the position, which the game reads before BTE moves the entity: an item frame or
        // painting whose block lies more than 16 blocks from Pos is dropped while loading.
        if (!nbt.contains("Pos")) {
            nbt.store("Pos", net.minecraft.world.phys.Vec3.CODEC, net.minecraft.world.phys.Vec3.atBottomCenterOf(blockPos));
        }
        if (!nbt.contains("block_pos")) {
            nbt.store("block_pos", BlockPos.CODEC, blockPos);
        }
        // 1.12 hung a frame without Facing on its south side; 26.4 would hang it from the block above.
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        if ((path.equals("item_frame") || path.equals("glow_item_frame")) && !nbt.contains("Facing")) {
            nbt.putByte("Facing", (byte) Direction.SOUTH.get3DDataValue());
        }
        preparePassengers(nbt, entityLine);
    }

    // One file is loaded for every copy, and a shared UUID makes the game keep only one of them. A passenger
    // id is resolved like the Entity() name; the game would drop an unknown one without a word.
    private static void preparePassengers(CompoundTag nbt, String entityLine) {
        nbt.remove("UUID");
        nbt.getList("Passengers").ifPresent(passengers -> {
            for (int i = passengers.size() - 1; i >= 0; i--) {
                Optional<CompoundTag> passenger = passengers.getCompound(i);
                if (passenger.isEmpty()) {
                    continue;
                }
                String id = passenger.get().getStringOr("id", "");
                Optional<EntityType<?>> passengerType = EntityTypeResolver.resolve(id);
                if (passengerType.isEmpty()) {
                    if (REPORTED_ENTITY_ERRORS.add("passenger " + id)) {
                        BTELog.error(LogCategory.CUSTOM_OBJECTS,
                            "Could not find passenger {} for Entity() {}, it is left out.", id, entityLine);
                    }
                    passengers.remove(i);
                    continue;
                }
                passenger.get().putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(passengerType.get()).toString());
                preparePassengers(passenger.get(), entityLine);
            }
        });
    }

    @Override
    public void placeDungeon(Random random, int x, int y, int z) {
        MONSTER_ROOM.place(
            worldGenLevel,
            chunkGenerator,
            worldGenLevel.getRandom(),
            new BlockPos(x, y, z)
        );
    }

    @Override
    public void placeFossil(Random random, int x, int y, int z) {
        var r = worldGenLevel.registryAccess().lookup(Registries.FEATURE);
        if (r.isPresent()) {
            var feature = r.get().getOptional(CaveFeatures.FOSSIL_COAL);
            feature.ifPresent(fossil -> fossil.place(
                worldGenLevel,
                chunkGenerator,
                worldGenLevel.getRandom(),
                new BlockPos(x, y, z)
            ));
        }
    }

    @Override
    public Object getChunkIdentity(ChunkCoordinate chunkCoordinate) {
        return worldGenLevel.getChunk(chunkCoordinate.getChunkX(), chunkCoordinate.getChunkZ());
    }

    @Override
    public boolean isInsideWorldBorder(ChunkCoordinate chunkCoordinate) {
        return worldGenLevel.getWorldBorder().isWithinBounds(chunkCoordinate.getChunkX(), chunkCoordinate.getChunkZ());
    }

    @Override
    public LocalMaterialData getMaterialWithoutLoading(int x, int y, int z) {
        if (isOutsideWorldHeight(y)) {
            return null;
        }
        ChunkPos pos = ChunkPos.minFromRegion(x, z);
        ChunkAccess chunk = null;

        if (this.decorationArea.isInAreaBeingDecorated(x, z)) {
            chunk = this.worldGenLevel.hasChunk(pos.x(), pos.z())
                ? this.worldGenLevel.getChunk(pos.x(), pos.z(), ChunkStatus.TERRAIN, false)
                : null;
        }

        if (chunk == null) {
            return getMaterialInUnloadedChunk(x, y, z);
        }
        return fromBlockState(worldGenLevel.getBlockState(new BlockPos(x, y, z)));
    }

    @Override
    public int getHighestBlockYAtWithoutLoading(
        int x,
        int z,
        boolean findSolid,
        boolean findLiquid,
        boolean ignoreLiquid,
        boolean ignoreSnow,
        boolean ignoreLeaves
    ) {

        ChunkPos pos = ChunkPos.minFromRegion(x, z);
        ChunkAccess chunk = null;


        if (this.decorationArea.isInAreaBeingDecorated(x, z)) {
            chunk = this.worldGenLevel.hasChunk(pos.x(), pos.z())
                ? this.worldGenLevel.getChunk(pos.x(), pos.z(), ChunkStatus.TERRAIN, false)
                : null;
        }
        if (chunk == null || !chunk.getPersistedStatus().isOrAfter(ChunkStatus.TERRAIN)) {
            return getHighestBlockYInUnloadedChunk(
                x,
                z,
                findSolid,
                findLiquid,
                ignoreLiquid,
                ignoreSnow
            );
        }

        // Bare terrain, like the estimate for chunks that are not loaded: a BO4 must not depend on decoration order.
        int levelHeight = worldGenLevel.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        return getHighestBlockYAt(
            worldGenLevel,
            x,
            levelHeight,
            z,
            findSolid,
            findLiquid,
            ignoreLiquid,
            ignoreSnow,
            ignoreLeaves
        );
    }

    @Override
    public boolean chunkHasDefaultStructure(Random worldRandom, ChunkCoordinate chunkCoordinate) {
        // TODO: Fix when shadow generation is implemented
        return false;
    }

    @Override
    public double getBiomeBlocksNoiseValue(int xInWorld, int zInWorld) {
        return getInternalGenerator().getBiomeBlocksNoiseValue(xInWorld, zInWorld);
    }
}
