package com.pg85.otg.shared.gen;

import java.util.function.Predicate;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Gives blocks OTG writes with flag 18 (no neighbour updates) the shape their neighbours call for.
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

    private final LevelAccessor level;
    private final Predicate<BlockPos> neighboursInWriteZone;
    private LongOpenHashSet pending;

    PlacedShapes(LevelAccessor level, Predicate<BlockPos> neighboursInWriteZone) {
        this.level = level;
        this.neighboursInWriteZone = neighboursInWriteZone;
    }

    void deferUntilFinish() {
        if (this.pending == null) {
            this.pending = new LongOpenHashSet();
        }
    }

    void placed(BlockPos pos, BlockState placedState) {
        if (this.pending != null) {
            this.pending.add(pos.asLong());
        } else {
            reshape(pos, placedState);
        }
    }

    /** Computes the deferred shapes and goes back to computing each shape as its block is written. */
    void finish() {
        LongOpenHashSet positions = this.pending;
        this.pending = null;
        if (positions == null || positions.isEmpty()) {
            return;
        }
        long[] sorted = positions.toLongArray();
        // Top down, so a block that hangs from the one above (vines) sees that block's final faces.
        LongArrays.quickSort(sorted, (a, b) -> Integer.compare(BlockPos.getY(b), BlockPos.getY(a)));
        for (long packed : sorted) {
            BlockPos pos = BlockPos.of(packed);
            // A write the region refused is queued too; reading it back outside the write zone would throw.
            if (this.neighboursInWriteZone.test(pos)) {
                reshape(pos, this.level.getBlockState(pos));
            }
        }
    }

    private void reshape(BlockPos pos, BlockState placedState) {
        if (!this.neighboursInWriteZone.test(pos)) {
            return;
        }
        BlockState updatedState = SharedWorldGenRegion.updateShapeKeepingBlock(placedState, this.level, pos);
        if (updatedState == placedState) {
            return;
        }
        this.level.setBlock(pos, updatedState, 18);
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
                BlockState updatedNeighbor = SharedWorldGenRegion.updateShapeKeepingBlock(neighborState, this.level, neighborPos);
                if (updatedNeighbor != neighborState && budget-- > 0) {
                    this.level.setBlock(neighborPos, updatedNeighbor, 18);
                    changed.enqueue(neighborPos.asLong());
                }
            }
        }
    }
}
