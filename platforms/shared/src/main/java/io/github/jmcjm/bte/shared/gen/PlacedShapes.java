package io.github.jmcjm.bte.shared.gen;

import java.util.Set;
import java.util.function.LongPredicate;
import java.util.function.Predicate;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Gives blocks BTE writes with flag 18 (no neighbour updates) the shape their neighbours call for.
 *
 * <p>While deferred, the shapes are computed in {@link #finish()}, once every block is written: a vine's top
 * and hanging faces or a dripstone's thickness depend on the blocks above and below it, which an object may
 * write before or after it. OTG 1.12 drew those from the finished neighbours, so the result must not depend
 * on the write order.
 */
final class PlacedShapes {
    private static final Direction[] NEIGHBOURS = Direction.values();
    // Shapes settle within a few steps; the cap only stops blocks whose shapes keep flipping each other.
    private static final int MAX_PROPAGATED_UPDATES = 4096;

    /**
     * Classes that inherit {@code BlockBehaviour.updateShape}, which returns the state unchanged. They are most of what
     * BTE writes: stone, dirt, clay, ores, logs. Only the exact class counts, a subclass can react to its neighbours.
     */
    static final Set<Class<? extends Block>> IGNORE_NEIGHBOURS =
        Set.of(Block.class, DropExperienceBlock.class, RedStoneOreBlock.class, RotatedPillarBlock.class);

    private final LevelAccessor level;
    private final GenerationTicks ticks;
    private final Predicate<BlockPos> inWriteZone;
    private final Predicate<BlockPos> neighboursInWriteZone;
    private final LongPredicate sectionMayConnect;
    private LongOpenHashSet pending;
    private final LongOpenHashSet opened = new LongOpenHashSet();
    private final LongOpenHashSet leaves = new LongOpenHashSet();
    private final LongOpenHashSet stillFluids = new LongOpenHashSet();

    /** @param sectionMayConnect whether the section at this packed position can hold a block that {@link #connectsToNeighbours} */
    PlacedShapes(LevelAccessor level, Predicate<BlockPos> inWriteZone, Predicate<BlockPos> neighboursInWriteZone,
                 LongPredicate sectionMayConnect) {
        this.level = level;
        this.ticks = new GenerationTicks(level, this.stillFluids);
        this.inWriteZone = inWriteZone;
        this.neighboursInWriteZone = neighboursInWriteZone;
        this.sectionMayConnect = sectionMayConnect;
    }

    void deferUntilFinish() {
        if (this.pending == null) {
            this.pending = new LongOpenHashSet();
        }
    }

    void placed(BlockPos pos, BlockState placedState) {
        if (this.pending != null) {
            this.pending.add(pos.asLong());
            if (placedState.getBlock() instanceof LeavesBlock) {
                this.leaves.add(pos.asLong());
            }
        } else {
            reshape(pos, placedState);
        }
    }

    /**
     * A block became air. A fluid beside or above it may stand there since an earlier chunk, when it had no room to
     * flow, and air has no shape update that would wake it.
     */
    void opened(BlockPos pos) {
        if (this.pending != null) {
            this.opened.add(pos.asLong());
        } else {
            wakeFluidsAround(pos);
        }
    }

    /** A fluid at this position does not flow, whatever is placed around it. */
    void keepFluidStill(BlockPos pos) {
        this.stillFluids.add(pos.asLong());
    }

    /**
     * Drops the chunk's marks for post-processing where an object has replaced the block they were made for. The game
     * would update the new block on the live level when the chunk starts to tick, which makes sand fall.
     */
    void dropReplacedMarks(ChunkAccess chunk) {
        if (this.pending == null || this.pending.isEmpty()) {
            return;
        }
        ShortList[] marks = chunk.getPostProcessing();
        for (int section = 0; section < marks.length; section++) {
            if (marks[section] == null) {
                continue;
            }
            int sectionY = chunk.getSectionYFromSectionIndex(section);
            marks[section].removeIf((short packed) -> {
                BlockPos pos = ProtoChunk.unpackOffsetCoordinates(packed, sectionY, chunk.getPos());
                return this.pending.contains(pos.asLong())
                    && (this.stillFluids.contains(pos.asLong()) || chunk.getFluidState(pos).isEmpty());
            });
        }
    }

    /** Computes the deferred shapes and goes back to computing each shape as its block is written. */
    void finish() {
        LongOpenHashSet positions = this.pending;
        this.pending = null;
        if (positions == null || positions.isEmpty()) {
            return;
        }
        PlacedLeaves.settle(this.level, this.leaves, this.neighboursInWriteZone);
        this.leaves.clear();
        long[] sorted = positions.toLongArray();
        // Top down, so a block that hangs from the one above sees that block's final shape.
        LongArrays.quickSort(sorted, (a, b) -> Integer.compare(BlockPos.getY(b), BlockPos.getY(a)));
        for (long packed : sorted) {
            BlockPos pos = BlockPos.of(packed);
            // A write the region refused is queued too; reading it back outside the write zone would throw.
            if (!this.inWriteZone.test(pos)) {
                continue;
            }
            BlockState state = this.level.getBlockState(pos);
            if (state.is(Blocks.VINE)) {
                replace(pos, state, VineFaces.finished(state, this.level, pos));
                continue;
            }
            // Leaves have their distance already; only the water in them can still need a tick.
            boolean settledLeaves = state.getBlock() instanceof LeavesBlock && state.getFluidState().isEmpty();
            if (settledLeaves || IGNORE_NEIGHBOURS.contains(state.getBlock().getClass())) {
                continue;
            }
            reshape(pos, state);
            if (connectsToNeighbours(state) && isAtChunkBorder(pos)) {
                // The block beside it can come with any later chunk, out of reach of this one. The game shapes marked blocks
                // once all chunks around are finished.
                this.level.getChunk(pos).markPosForPostProcessing(pos);
            }
            // An earlier chunk can have hung a vine from the block that stood here.
            BlockPos below = pos.below();
            BlockState stateBelow = this.level.getBlockState(below);
            if (stateBelow.is(Blocks.VINE)) {
                replace(below, stateBelow, VineFaces.withoutLooseTop(stateBelow, this.level, below));
            }
        }
        Long2BooleanOpenHashMap connectingSections = new Long2BooleanOpenHashMap();
        for (long packed : sorted) {
            if (connectingSections.computeIfAbsent(SectionPos.blockToSection(packed), this::mayConnectInOrBeside)) {
                connectEarlierBlocksAround(packed, positions);
            }
        }
        for (long packed : this.opened) {
            wakeFluidsAround(BlockPos.of(packed));
        }
        this.opened.clear();
    }

    // Hardly any section holds a block that connects, and looking around every written block costs time.
    private boolean mayConnectInOrBeside(long section) {
        if (this.sectionMayConnect.test(section)) {
            return true;
        }
        for (Direction direction : NEIGHBOURS) {
            if (direction != Direction.UP && this.sectionMayConnect.test(SectionPos.offset(section, direction))) {
                return true;
            }
        }
        return false;
    }

    /** What an earlier chunk wrote beside or below this position was shaped without the block that stands here now. */
    private void connectEarlierBlocksAround(long packed, LongOpenHashSet written) {
        for (Direction direction : NEIGHBOURS) {
            long beside = BlockPos.offset(packed, direction);
            if (direction == Direction.UP || written.contains(beside)) {
                continue;
            }
            // Only this block and those below it (a wall is tall under a wall): a full reshape would wake the water around.
            for (BlockPos pos = BlockPos.of(beside); this.neighboursInWriteZone.test(pos); pos = pos.below()) {
                BlockState state = this.level.getBlockState(pos);
                if (!connectsToNeighbours(state)) {
                    break;
                }
                BlockState shaped = SharedWorldGenRegion.updateShapeKeepingBlock(state, this.level, this.ticks, pos);
                if (shaped == state) {
                    break;
                }
                this.level.setBlock(pos, shaped, 18);
            }
        }
    }

    /**
     * Fences, panes, bars, walls, gates and stairs. A shape update only turns their sides and never removes them, but it
     * lets the water in them flow, so waterlogged ones do not count.
     */
    static boolean connectsToNeighbours(BlockState state) {
        Block block = state.getBlock();
        return (block instanceof CrossCollisionBlock || block instanceof WallBlock
            || block instanceof StairBlock || block instanceof FenceGateBlock) && state.getFluidState().isEmpty();
    }

    private static boolean isAtChunkBorder(BlockPos pos) {
        int x = SectionPos.sectionRelative(pos.getX());
        int z = SectionPos.sectionRelative(pos.getZ());
        return x == 0 || x == 15 || z == 0 || z == 15;
    }

    private void replace(BlockPos pos, BlockState state, BlockState shaped) {
        if (shaped == state) {
            return;
        }
        this.level.setBlock(pos, shaped, 18);
        // A changed block can change its neighbours, and theirs in turn (a dripstone column), until nothing changes.
        LongArrayFIFOQueue changed = new LongArrayFIFOQueue();
        changed.enqueue(pos.asLong());
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();
        int budget = MAX_PROPAGATED_UPDATES;
        while (!changed.isEmpty()) {
            long from = changed.dequeueLong();
            for (Direction dir : NEIGHBOURS) {
                neighborPos.set(from).move(dir);
                if (!this.neighboursInWriteZone.test(neighborPos)) {
                    continue;
                }
                BlockState neighborState = this.level.getBlockState(neighborPos);
                BlockState updatedNeighbor = SharedWorldGenRegion.updateShapeKeepingBlock(neighborState, this.level, this.ticks, neighborPos);
                if (updatedNeighbor != neighborState && budget-- > 0) {
                    this.level.setBlock(neighborPos, updatedNeighbor, 18);
                    changed.enqueue(neighborPos.asLong());
                }
            }
        }
    }

    private void wakeFluidsAround(BlockPos pos) {
        // A later block of the same object can have filled it again.
        if (!this.level.getBlockState(pos).isAir()) {
            return;
        }
        for (Direction direction : NEIGHBOURS) {
            BlockPos beside = pos.relative(direction);
            if (direction == Direction.DOWN || this.stillFluids.contains(beside.asLong()) || !this.neighboursInWriteZone.test(beside)) {
                continue;
            }
            Fluid fluid = this.level.getBlockState(beside).getFluidState().getType();
            if (fluid != Fluids.EMPTY) {
                this.level.scheduleTick(beside, fluid, fluid.getTickDelay(this.level));
            }
        }
    }

    private void reshape(BlockPos pos, BlockState placedState) {
        if (!this.neighboursInWriteZone.test(pos)) {
            return;
        }
        replace(pos, placedState, SharedWorldGenRegion.updateShapeKeepingBlock(placedState, this.level, this.ticks, pos));
    }
}
