package com.pg85.otg.shared.gen;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.ticks.LevelTickAccess;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

/**
 * Schedules the ticks of a shape update, but lets a fluid flow only where it has somewhere to go. Any shape update wakes
 * the water around it, and woken water washes away the torches and plants an object holds under water. Sand and gravel
 * stay where they were written: OTG 1.12 placed blocks without physics, and objects use them as plugs and trap floors.
 *
 * @param stillFluids packed positions of fluids that do not flow
 */
record GenerationTicks(LevelAccessor level, LongSet stillFluids) implements ScheduledTickAccess {
    private static final Direction[] FLOW = {
        Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    @Override
    public void scheduleTick(BlockPos pos, Block block, int delay) {
        if (!falls(block)) {
            this.level.scheduleTick(pos, block, delay);
        }
    }

    @Override
    public void scheduleTick(BlockPos pos, Block block, int delay, TickPriority priority) {
        if (!falls(block)) {
            this.level.scheduleTick(pos, block, delay, priority);
        }
    }

    private static boolean falls(Block block) {
        return block instanceof FallingBlock || block instanceof BrushableBlock;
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
