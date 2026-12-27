package io.github.jmcjm.bte.shared.distanthorizons;

import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * What a biome places on top of its ground, on a tile that repeats. Coarser levels of detail merge
 * columns as Distant Horizons merges those of real chunks: air never wins, so forests keep their tops.
 */
final class Canopy {
    /** Width of the tile in blocks, a multiple of the chunk size. */
    static final int SIZE = 128;
    /** The coarsest merged columns are one chunk wide. Merging further would turn a lone tree into a forest. */
    private static final int COARSEST = 4;
    static final Canopy NONE = new Canopy(new Stack[SIZE * SIZE], 0);

    /**
     * The blocks above the ground of one column, or around the water surface for icebergs.
     *
     * @param bottom height of the first block; 0 is the block directly on the ground or on the water
     * @param blocks from the bottom up, null for air
     */
    record Stack(int bottom, @Nullable BlockState[] blocks) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Stack stack && this.bottom == stack.bottom && Arrays.equals(this.blocks, stack.blocks);
        }

        @Override
        public int hashCode() {
            return 31 * this.bottom + Arrays.hashCode(this.blocks);
        }

        @Nullable BlockState at(int height) {
            int index = height - this.bottom;
            return index >= 0 && index < this.blocks.length ? this.blocks[index] : null;
        }

        int top() {
            return this.bottom + this.blocks.length;
        }
    }

    private final @Nullable Stack[][] levels;

    /**
     * @param columns the stack of every column, indexed by {@code x * SIZE + z}, null where nothing stands
     * @param finest  the finest level of detail to keep; single blocks take most of the memory
     */
    Canopy(@Nullable Stack[] columns, int finest) {
        this.levels = new Stack[COARSEST + 1][];
        this.levels[0] = columns;
        // A forest repeats few different columns; sharing them keeps a sample small.
        Map<Stack, Stack> shared = new HashMap<>();
        if (finest == 0) {
            share(columns, shared);
        }
        for (int level = 1; level <= COARSEST; level++) {
            int width = SIZE >> level;
            Stack[] finer = this.levels[level - 1];
            Stack[] merged = new Stack[width * width];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    int first = 2 * x * 2 * width + 2 * z;
                    merged[x * width + z] = merge(finer[first], finer[first + 1], finer[first + 2 * width], finer[first + 2 * width + 1]);
                }
            }
            if (level >= finest) {
                share(merged, shared);
            }
            this.levels[level] = merged;
        }
        Arrays.fill(this.levels, 0, finest, null);
    }

    private static void share(@Nullable Stack[] stacks, Map<Stack, Stack> shared) {
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i] != null) {
                Stack existing = shared.putIfAbsent(stacks[i], stacks[i]);
                stacks[i] = existing != null ? existing : stacks[i];
            }
        }
    }

    private static @Nullable Stack merge(@Nullable Stack... columns) {
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        for (Stack column : columns) {
            if (column != null) {
                bottom = Math.min(bottom, column.bottom());
                top = Math.max(top, column.top());
            }
        }
        if (bottom >= top) {
            return null;
        }
        BlockState[] blocks = new BlockState[top - bottom];
        for (int height = bottom; height < top; height++) {
            BlockState best = null;
            int bestCount = 0;
            for (Stack candidateColumn : columns) {
                BlockState candidate = candidateColumn == null ? null : candidateColumn.at(height);
                if (candidate == null || candidate == best) {
                    continue;
                }
                int count = 0;
                for (Stack column : columns) {
                    if (column != null && column.at(height) == candidate) {
                        count++;
                    }
                }
                if (count > bestCount) {
                    best = candidate;
                    bestCount = count;
                }
            }
            blocks[height - bottom] = best;
        }
        return new Stack(bottom, blocks);
    }

    /** @param detail level of detail, not finer than what this sample keeps: the column is {@code 1 << detail} blocks wide */
    @Nullable Stack at(int blockX, int blockZ, int detail) {
        int level = Math.min(detail, COARSEST);
        int width = SIZE >> level;
        // Each repetition is shifted by whole chunks, or single trees would stand in a grid. Coarser columns than a
        // tile get a chunk of their own this way.
        long hash = (Math.floorDiv(blockX, SIZE) * 0x9E3779B97F4A7C15L ^ Math.floorDiv(blockZ, SIZE)) * 0xC2B2AE3D27D4EB4FL;
        int x = blockX + ((int) (hash >>> 40) << COARSEST) & SIZE - 1;
        int z = blockZ + ((int) (hash >>> 52) << COARSEST) & SIZE - 1;
        return this.levels[level][(x >> level) * width + (z >> level)];
    }
}
