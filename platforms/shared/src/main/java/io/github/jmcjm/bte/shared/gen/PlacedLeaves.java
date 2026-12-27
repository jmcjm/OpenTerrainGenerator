package io.github.jmcjm.bte.shared.gen;

import java.util.function.Predicate;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Gives the leaves BTE writes their real distance to the next log. Materials carry distance 1 for all of them, and the
 * first block update beside such a leaf makes the game compute the whole crown again: leaves too far from a log then
 * decay. Those become persistent, because in OTG 1.12 leaves only decayed after a player had cut wood or leaves.
 */
final class PlacedLeaves {
    private static final Direction[] NEIGHBOURS = Direction.values();

    private PlacedLeaves() {}

    static void settle(LevelAccessor level, LongOpenHashSet written, Predicate<BlockPos> neighboursInWriteZone) {
        LongOpenHashSet unreached = new LongOpenHashSet();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (LongIterator positions = written.iterator(); positions.hasNext(); ) {
            long packed = positions.nextLong();
            if (neighboursInWriteZone.test(pos.set(packed)) && level.getBlockState(pos).getBlock() instanceof LeavesBlock) {
                unreached.add(packed);
            }
        }
        if (unreached.isEmpty()) {
            return;
        }

        LongArrayFIFOQueue[] atDistance = new LongArrayFIFOQueue[LeavesBlock.DECAY_DISTANCE];
        for (int distance = 1; distance < atDistance.length; distance++) {
            atDistance[distance] = new LongArrayFIFOQueue();
        }
        for (LongIterator leaves = unreached.iterator(); leaves.hasNext(); ) {
            long packed = leaves.nextLong();
            int nearest = LeavesBlock.DECAY_DISTANCE;
            for (Direction side : NEIGHBOURS) {
                long beside = BlockPos.offset(packed, side);
                if (!unreached.contains(beside)) {
                    nearest = Math.min(nearest, 1 + LeavesBlock.getOptionalDistanceAt(level.getBlockState(pos.set(beside)))
                        .orElse(LeavesBlock.DECAY_DISTANCE));
                }
            }
            if (nearest < LeavesBlock.DECAY_DISTANCE) {
                atDistance[nearest].enqueue(packed);
            }
        }
        for (int distance = 1; distance < atDistance.length; distance++) {
            while (!atDistance[distance].isEmpty()) {
                long packed = atDistance[distance].dequeueLong();
                if (!unreached.remove(packed)) {
                    continue;
                }
                write(level, pos.set(packed), distance);
                if (distance + 1 < atDistance.length) {
                    for (Direction side : NEIGHBOURS) {
                        long beside = BlockPos.offset(packed, side);
                        if (unreached.contains(beside)) {
                            atDistance[distance + 1].enqueue(beside);
                        }
                    }
                }
            }
        }
        for (LongIterator leaves = unreached.iterator(); leaves.hasNext(); ) {
            write(level, pos.set(leaves.nextLong()), LeavesBlock.DECAY_DISTANCE);
        }
    }

    private static void write(LevelAccessor level, BlockPos pos, int distance) {
        BlockState state = level.getBlockState(pos);
        BlockState settled = state.setValue(LeavesBlock.DISTANCE, distance);
        if (distance == LeavesBlock.DECAY_DISTANCE) {
            settled = settled.setValue(LeavesBlock.PERSISTENT, true);
        }
        if (settled != state) {
            level.setBlock(pos, settled, 18);
        }
    }
}
