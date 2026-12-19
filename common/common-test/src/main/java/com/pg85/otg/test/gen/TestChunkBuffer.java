package com.pg85.otg.test.gen;

import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.materials.LocalMaterials;

import java.util.HashMap;
import java.util.Map;

public class TestChunkBuffer extends ChunkBuffer {

    private final ChunkCoordinate chunkCoordinate;
    private final int minY;
    private final int maxY;
    private final Map<Long, LocalMaterialData> blocks;

    public TestChunkBuffer(int chunkX, int chunkZ, int minY, int maxY) {
        this.chunkCoordinate = ChunkCoordinate.fromChunkCoords(chunkX, chunkZ);
        this.minY = minY;
        this.maxY = maxY;
        this.blocks = new HashMap<>();
    }

    @Override
    public ChunkCoordinate getChunkCoordinate() {
        return chunkCoordinate;
    }

    @Override
    public void setBlock(int blockX, int blockY, int blockZ, LocalMaterialData material) {
        if (blockY < minY || blockY > maxY) {
            return;
        }

        int localX = blockX & 0xF;
        int localZ = blockZ & 0xF;

        long key = packCoordinates(localX, localZ, blockY);
        if (material == null || material.isEmptyOrAir()) {
            blocks.remove(key);
        } else {
            blocks.put(key, material);
        }

        if (material != null && !material.isEmptyOrAir()) {
            setHighestBlockForColumn(localX, localZ, blockY);
        }
    }

    @Override
    public LocalMaterialData getBlock(int blockX, int blockY, int blockZ) {
        if (blockY < minY || blockY > maxY) {
            return LocalMaterials.AIR;
        }

        int localX = blockX & 0xF;
        int localZ = blockZ & 0xF;

        long key = packCoordinates(localX, localZ, blockY);
        LocalMaterialData material = blocks.get(key);
        return material != null ? material : LocalMaterials.AIR;
    }

    /** Highest Y with a solid block in the column, or minY - 1 if there is none. */
    public int getHighestBlockY(int localX, int localZ) {
        int highest = minY - 1;
        for (Map.Entry<Long, LocalMaterialData> entry : blocks.entrySet()) {
            long key = entry.getKey();
            int[] coords = unpackCoordinates(key);
            if (coords[0] == localX && coords[1] == localZ) {
                LocalMaterialData material = entry.getValue();
                if (material != null && material.isSolid() && coords[2] > highest) {
                    highest = coords[2];
                }
            }
        }
        return highest;
    }

    public String getBlockNameAt(int localX, int y, int localZ) {
        long key = packCoordinates(localX, localZ, y);
        LocalMaterialData material = blocks.get(key);
        if (material != null) {
            return material.getRegistryName();
        }
        return LocalMaterials.AIR_NAME;
    }

    public int getBlockCount() {
        return blocks.size();
    }

    private static long packCoordinates(int localX, int localZ, int y) {
        // Offset so negative Y packs as an unsigned field.
        long shiftedY = y + 2048;
        return ((shiftedY & 0xFFFFL) << 8) | ((localZ & 0xFL) << 4) | (localX & 0xFL);
    }

    private static int[] unpackCoordinates(long key) {
        int localX = (int) (key & 0xF);
        int localZ = (int) ((key >> 4) & 0xF);
        int shiftedY = (int) ((key >> 8) & 0xFFFF);
        int y = shiftedY - 2048;
        return new int[]{localX, localZ, y};
    }
}
