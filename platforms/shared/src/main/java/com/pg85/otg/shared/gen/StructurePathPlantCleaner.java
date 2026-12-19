package com.pg85.otg.shared.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;

/**
 * Removes plants left standing on paths that structures lay over decorated ground.
 * <p>
 * OTG places its biome resources before vanilla places structures in the same chunk. A village street
 * then turns the grass under an already placed plant into {@code dirt_path} and leaves the plant on top,
 * which vanilla never produces: its vegetation is placed after the village. After the structures of a
 * chunk are placed, this pass looks at the horizontal footprint of every structure piece inside the chunk
 * and removes a plant standing on {@code dirt_path} if the plant cannot survive there. Plants a structure
 * placed itself stand on blocks that support them (crops on farmland, flowers on grass) and are kept.
 */
final class StructurePathPlantCleaner {
    // Paths lie on the surface; terrain-matching pieces (streets) follow the terrain instead of their
    // bounding box height, so the scan goes down from the surface instead of using the box's y range.
    private static final int SCAN_DEPTH = 8;

    private StructurePathPlantCleaner() {
    }

    /** Returns the number of plants removed in the chunk. */
    static int clearChunk(WorldGenLevel level, ChunkPos chunkPos, StructureManager structureManager) {
        List<StructureStart> starts = structureManager.startsForStructure(chunkPos.x(), chunkPos.z(), s -> true);
        if (starts.isEmpty()) {
            return 0;
        }
        int chunkMinX = chunkPos.getMinBlockX();
        int chunkMinZ = chunkPos.getMinBlockZ();
        boolean[] scanned = new boolean[256];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int removed = 0;
        for (StructureStart start : starts) {
            for (StructurePiece piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                int minX = Math.max(box.minX(), chunkMinX);
                int maxX = Math.min(box.maxX(), chunkMinX + 15);
                int minZ = Math.max(box.minZ(), chunkMinZ);
                int maxZ = Math.min(box.maxZ(), chunkMinZ + 15);
                for (int x = minX; x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int column = ((z - chunkMinZ) << 4) | (x - chunkMinX);
                        if (scanned[column]) {
                            continue;
                        }
                        scanned[column] = true;
                        removed += clearColumn(level, pos, x, z);
                    }
                }
            }
        }
        return removed;
    }

    private static int clearColumn(WorldGenLevel level, BlockPos.MutableBlockPos pos, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int bottom = Math.max(level.getMinY(), top - SCAN_DEPTH);
        int removed = 0;
        for (int y = top - 1; y >= bottom; y--) {
            pos.set(x, y, z);
            if (level.getBlockState(pos).is(Blocks.DIRT_PATH)) {
                removed += removeStrandedPlant(level, pos.above());
            }
        }
        return removed;
    }

    private static int removeStrandedPlant(WorldGenLevel level, BlockPos plantPos) {
        BlockState plant = level.getBlockState(plantPos);
        if (!(plant.getBlock() instanceof VegetationBlock) || plant.canSurvive(level, plantPos)) {
            return 0;
        }
        if (plant.getBlock() instanceof DoublePlantBlock && plant.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
            BlockPos upperPos = plantPos.above();
            BlockState upper = level.getBlockState(upperPos);
            if (upper.is(plant.getBlock()) && upper.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) {
                level.setBlock(upperPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(plantPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return 1;
    }
}
