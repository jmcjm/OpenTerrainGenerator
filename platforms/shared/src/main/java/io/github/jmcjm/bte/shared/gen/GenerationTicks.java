package io.github.jmcjm.bte.shared.gen;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.ticks.ProtoChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Schedules the ticks of a shape update, but lets a fluid flow only where it has somewhere to go. Any shape update wakes
 * the water around it, and woken water washes away the torches and plants an object holds under water. Other blocks
 * stay as they were written: OTG 1.12 placed blocks without physics, and objects count on that. A tick would drop sand and
 * gravel, fire observers (and the TNT behind them), let leaves decay and break plants that have no support.
 *
 * @param stillFluids packed positions of fluids that do not flow
 */
record GenerationTicks(LevelAccessor level, LongSet stillFluids) implements ScheduledTickAccess {
    private static final Direction[] FLOW = {
        Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    @Override
    public void scheduleTick(BlockPos pos, Block block, int delay) {
        if (mayTick(block)) {
            this.level.scheduleTick(pos, block, delay);
        }
    }

    @Override
    public void scheduleTick(BlockPos pos, Block block, int delay, TickPriority priority) {
        if (mayTick(block)) {
            this.level.scheduleTick(pos, block, delay, priority);
        }
    }

    /** Water turns into a bubble column and back with a block tick. */
    private static boolean mayTick(Block block) {
        return block instanceof LiquidBlock || block instanceof BubbleColumnBlock;
    }

    /**
     * Runs a vanilla feature under the same rule. Trees update the shapes of the blocks around them directly on the
     * level, so the ticks this adds to the chunks are taken out again.
     */
    static boolean withoutBlockTicks(List<ChunkAccess> chunks, BooleanSupplier feature) {
        List<List<SavedTick<Block>>> scheduled = new ArrayList<>();
        for (ChunkAccess chunk : chunks) {
            if (chunk.getBlockTicks() instanceof ProtoChunkTicks<Block> ticks) {
                // The list itself, not a copy.
                scheduled.add(ticks.pack(0));
            }
        }
        int[] before = scheduled.stream().mapToInt(List::size).toArray();
        boolean placed = feature.getAsBoolean();
        for (int i = 0; i < before.length; i++) {
            List<SavedTick<Block>> ticks = scheduled.get(i);
            ticks.subList(before[i], ticks.size()).removeIf(tick -> !mayTick(tick.type()));
        }
        return placed;
    }

    @Override
    public void scheduleTick(BlockPos pos, Fluid fluid, int delay) {
        if (hasRoom(pos, fluid)) {
            this.level.scheduleTick(pos, fluid, delay);
        }
    }

    @Override
    public void scheduleTick(BlockPos pos, Fluid fluid, int delay, TickPriority priority) {
        if (hasRoom(pos, fluid)) {
            this.level.scheduleTick(pos, fluid, delay, priority);
        }
    }

    /** True beside or above air, or another fluid to react with. */
    private boolean hasRoom(BlockPos pos, Fluid fluid) {
        if (this.stillFluids.contains(pos.asLong())) {
            return false;
        }
        for (Direction direction : FLOW) {
            BlockState neighbour = this.level.getBlockState(pos.relative(direction));
            FluidState neighbourFluid = neighbour.getFluidState();
            if (neighbour.isAir() || !neighbourFluid.isEmpty() && !neighbourFluid.is(fluid)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int delay, TickPriority priority) {
        return this.level.createTick(pos, type, delay, priority);
    }

    @Override
    public <T> ScheduledTick<T> createTick(BlockPos pos, T type, int delay) {
        return this.level.createTick(pos, type, delay);
    }

    @Override
    public LevelTickAccess<Block> getBlockTicks() {
        return this.level.getBlockTicks();
    }

    @Override
    public LevelTickAccess<Fluid> getFluidTicks() {
        return this.level.getFluidTicks();
    }
}
