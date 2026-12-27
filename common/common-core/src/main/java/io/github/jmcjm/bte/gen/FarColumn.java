package io.github.jmcjm.bte.gen;

import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

import java.util.Arrays;

/**
 * One block column of terrain without a chunk, for distant terrain. It is a {@link ChunkBuffer} so that the surface
 * generators of real chunks can run on it; they only ever touch the column they are called for.
 * Reused from column to column and not thread-safe.
 */
public final class FarColumn extends ChunkBuffer {
    private final int minY;
    private final LocalMaterialData[] blocks;
    private final long[] solid;
    private ChunkCoordinate chunk = ChunkCoordinate.fromChunkCoords(0, 0);
    private int highest;

    // Working memory of BTEChunkGenerator.buildFarColumn; only the entry of the current column is used.
    final int[] waterLevel = new int[16 * 16];
    final double[] surfaceNoise = new double[16 * 16];

    public FarColumn(BTEWorldInfo worldInfo) {
        this.minY = worldInfo.minY();
        this.blocks = new LocalMaterialData[worldInfo.getHeight()];
        this.solid = new long[solidWords(worldInfo)];
    }

    /** Length of the solid mask of one column: one bit per block, counted from the bottom of the world. */
    public static int solidWords(BTEWorldInfo worldInfo) {
        return (worldInfo.getHeight() + 63) >> 6;
    }

    /** Index above the highest solid block of a mask, 0 for a column without any. */
    public static int solidTop(long[] masks, int offset, int words) {
        for (int word = words - 1; word >= 0; word--) {
            long bits = masks[offset + word];
            if (bits != 0L) {
                return (word << 6) + 64 - Long.numberOfLeadingZeros(bits);
            }
        }
        return 0;
    }

    public void setSolid(long[] masks, int offset) {
        System.arraycopy(masks, offset, this.solid, 0, this.solid.length);
    }

    /** Makes the blocks with an index from {@code from} up to {@code to}, exclusive, solid. */
    public void addSolid(int from, int to) {
        for (int index = Math.max(from, 0); index < Math.min(to, this.blocks.length); index++) {
            this.solid[index >> 6] |= 1L << index;
        }
    }

    public void clearSolid() {
        Arrays.fill(this.solid, 0L);
    }

    boolean isSolid(int index) {
        return (this.solid[index >> 6] & 1L << index) != 0L;
    }

    void begin(int blockX, int blockZ) {
        this.chunk = ChunkCoordinate.fromBlockCoords(blockX, blockZ);
        // ChunkBuffer never reports a height below 0 and the surface generators start there.
        this.highest = 0;
    }

    public int height() {
        return this.blocks.length;
    }

    /** The block at an index counted from the bottom of the world; never null. */
    public LocalMaterialData blockAt(int index) {
        return this.blocks[index];
    }

    void setBlockAt(int index, LocalMaterialData material) {
        this.blocks[index] = material;
    }

    @Override
    public ChunkCoordinate getChunkCoordinate() {
        return this.chunk;
    }

    @Override
    public void setBlock(int blockX, int blockY, int blockZ, LocalMaterialData material) {
        int index = blockY - this.minY;
        if (material != null && index >= 0 && index < this.blocks.length) {
            this.blocks[index] = material;
        }
    }

    @Override
    public LocalMaterialData getBlock(int blockX, int blockY, int blockZ) {
        int index = blockY - this.minY;
        return index >= 0 && index < this.blocks.length ? this.blocks[index] : LocalMaterials.AIR;
    }

    @Override
    public int getHighestBlockForColumn(int blockX, int blockZ) {
        return this.highest;
    }

    @Override
    public void setHighestBlockForColumn(int blockX, int blockZ, int height) {
        this.highest = Math.max(this.highest, height);
    }
}
