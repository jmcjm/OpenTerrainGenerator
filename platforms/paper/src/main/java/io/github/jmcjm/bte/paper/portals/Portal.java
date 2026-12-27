package io.github.jmcjm.bte.paper.portals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A BTE portal made of vanilla portal blocks.
 *
 * @param corner    the portal block with the lowest coordinates
 * @param dimension what the color of the portal block says in the mod: the dimension the portal belongs to. It leads
 *                  there, or to the overworld when it stands in that dimension. Null when that is not known.
 * @param frame     the blocks the frame was made of
 */
record Portal(ResourceKey<Level> level, BlockPos corner, Direction.Axis axis, int width, int height,
              @Nullable ResourceKey<Level> dimension, Set<Block> frame) {

    /** The largest width and height the settings of a preset allow. */
    private static final int MAX_SIZE = 64;

    Portal leadingTo(@Nullable ResourceKey<Level> dimension) {
        return new Portal(this.level, this.corner, this.axis, this.width, this.height, dimension, this.frame);
    }

    private static Direction right(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
    }

    private BlockPos at(int right, int up) {
        return this.corner.relative(right(this.axis), right).above(up);
    }

    BlockPos oppositeCorner() {
        return at(this.width - 1, this.height - 1);
    }

    List<BlockPos> fillPositions() {
        List<BlockPos> positions = new ArrayList<>(this.width * this.height);
        for (int up = 0; up < this.height; up++) {
            for (int right = 0; right < this.width; right++) {
                positions.add(at(right, up));
            }
        }
        return positions;
    }

    /** The frame without its corners, which a portal does not need. */
    List<BlockPos> framePositions() {
        List<BlockPos> positions = new ArrayList<>(2 * (this.width + this.height));
        for (int right = 0; right < this.width; right++) {
            positions.add(at(right, -1));
            positions.add(at(right, this.height));
        }
        for (int up = 0; up < this.height; up++) {
            positions.add(at(-1, up));
            positions.add(at(this.width, up));
        }
        return positions;
    }

    boolean contains(BlockPos pos) {
        int right = this.axis == Direction.Axis.X ? pos.getX() - this.corner.getX() : pos.getZ() - this.corner.getZ();
        int off = this.axis == Direction.Axis.X ? pos.getZ() - this.corner.getZ() : pos.getX() - this.corner.getX();
        int up = pos.getY() - this.corner.getY();
        return off == 0 && right >= 0 && right < this.width && up >= 0 && up < this.height;
    }

    static boolean isFill(BlockState state, Direction.Axis axis) {
        return state.is(Blocks.NETHER_PORTAL) && state.getValue(NetherPortalBlock.AXIS) == axis;
    }

    /** Whether every portal block and every block of the frame is still there. Loads the chunks it stands in. */
    boolean isIntact(ServerLevel level) {
        for (BlockPos pos : fillPositions()) {
            if (!isFill(level.getBlockState(pos), this.axis)) return false;
        }
        for (BlockPos pos : framePositions()) {
            if (!this.frame.contains(level.getBlockState(pos).getBlock())) return false;
        }
        return true;
    }

    /** The full rectangle of portal blocks around {@code pos} with whatever surrounds it as the frame, or null. */
    static @Nullable Portal scan(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.NETHER_PORTAL)) return null;

        Direction.Axis axis = state.getValue(NetherPortalBlock.AXIS);
        Direction right = right(axis);
        BlockPos corner = pos.relative(Direction.DOWN, run(level, pos, Direction.DOWN, axis));
        corner = corner.relative(right.getOpposite(), run(level, corner, right.getOpposite(), axis));
        int width = run(level, corner, right, axis) + 1;
        int height = run(level, corner, Direction.UP, axis) + 1;
        if (width > MAX_SIZE || height > MAX_SIZE) return null;

        Set<Block> frame = new HashSet<>();
        Portal portal = new Portal(level.dimension(), corner, axis, width, height, null, frame);
        for (BlockPos framePos : portal.framePositions()) {
            BlockState frameState = level.getBlockState(framePos);
            if (frameState.isAir() || frameState.is(Blocks.NETHER_PORTAL)) return null;
            frame.add(frameState.getBlock());
        }
        return portal.isIntact(level) ? portal : null;
    }

    private static int run(ServerLevel level, BlockPos start, Direction direction, Direction.Axis axis) {
        int length = 0;
        while (length <= MAX_SIZE && isFill(level.getBlockState(start.relative(direction, length + 1)), axis)) {
            length++;
        }
        return length;
    }

    @Override
    public String toString() {
        return this.level.identifier() + " " + this.corner.getX() + " " + this.corner.getY() + " " + this.corner.getZ()
                + " (" + this.width + "x" + this.height + ", " + (this.dimension == null ? "unknown" : this.dimension.identifier()) + ")";
    }
}
