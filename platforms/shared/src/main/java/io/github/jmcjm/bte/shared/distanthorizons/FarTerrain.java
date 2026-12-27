package io.github.jmcjm.bte.shared.distanthorizons;

import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.gen.FarColumn;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.gen.surface.FrozenSurfaceHelper;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Random;
import java.util.function.BooleanSupplier;

/**
 * Terrain of a BTE dimension at a coarse level of detail, without chunks. Shape, water and ground come from the same
 * noise and the same surface generators as real chunks, trees and objects from {@link CanopySampler}. Caves, carvers and
 * structures are left out. Knows nothing about Distant Horizons. Thread-safe, and reads nothing from the level's chunks.
 */
final class FarTerrain {
    /** Receives the columns of an area. */
    interface Output {
        /**
         * @param x      column in the area, counted in columns, as is {@code z}
         * @param blocks the column from the bottom of the world up, never null; only valid during the call
         */
        void column(int x, int z, Holder<Biome> biome, BlockState[] blocks);
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final SharedBTEChunkGenerator generator;
    private final ServerLevel level;
    private final CanopySampler canopies;

    /** @param closed true once nobody needs the terrain any more */
    FarTerrain(SharedBTEChunkGenerator generator, ServerLevel level, BooleanSupplier closed) {
        this.generator = generator;
        this.level = level;
        this.canopies = new CanopySampler(generator, level, closed);
    }

    /**
     * @param detail each column stands for {@code 1 << detail} blocks in X and Z
     * @param width  columns of the area in X and Z
     */
    void generate(int startX, int startZ, int detail, int width, Output output) {
        BTEChunkGenerator internal = this.generator.getInternalGenerator();
        FarColumn column = new FarColumn(this.generator.getBteWorldInfo());
        int words = FarColumn.solidWords(this.generator.getBteWorldInfo());
        int minY = this.generator.getMinY();

        // One more row and column than asked for: a coarse column also looks at the ground of its neighbours.
        int corners = width + 1;
        long[] solid = new long[corners * corners * words];
        int[] tops = new int[corners * corners];
        for (int x = 0; x < corners; x++) {
            for (int z = 0; z < corners; z++) {
                int corner = x * corners + z;
                if (detail == 0 && (x == width || z == width)) {
                    continue;
                }
                internal.getSolidBlocks(solid, corner * words, startX + (x << detail), startZ + (z << detail), detail < 2);
                tops[corner] = FarColumn.solidTop(solid, corner * words, words);
            }
        }

        Random random = new Random();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                int blockX = startX + (x << detail);
                int blockZ = startZ + (z << detail);
                IBiome biome = internal.getCachedBiomeProvider().getBiome(blockX, blockZ);
                int corner = x * corners + z;
                column.setSolid(solid, corner * words);
                if (detail > 0) {
                    int top = highestGround(tops, corner, corners, detail);
                    if (minY + top > biome.getBiomeSettings().getSurfaceSettings().getWaterLevelMax()) {
                        column.addSolid(tops[corner], top);
                    }
                }
                random.setSeed(blockX * 341873128712L + blockZ * 132897987541L);
                internal.buildFarColumn(column, biome, blockX, blockZ, random);
                BlockState[] blocks = toBlockStates(column);
                addCanopy(blocks, tops[corner], biome, blockX, blockZ, detail);
                freeze(blocks, biome, blockX, blockZ);
                // Chunks store biomes per 4x4 blocks, and those are what Distant Horizons colours real terrain by.
                IBiome stored = internal.getCachedBiomeProvider().getNoiseBiome(blockX >> 2, blockZ >> 2);
                output.column(x, z, ((SharedBiome) stored).getBiomeHolder(), blocks);
            }
        }
    }

    /**
     * Distant Horizons merges the columns of real chunks so that the highest ground wins. The highest ground of a
     * coarse column is estimated from its own height and those of its three neighbours, so that a slope does not jump when
     * its real chunks arrive.
     */
    private static int highestGround(int[] tops, int corner, int corners, int detail) {
        int here = tops[corner];
        int nextZ = tops[corner + 1];
        int nextX = tops[corner + corners];
        int opposite = tops[corner + corners + 1];
        double last = 1.0 - 1.0 / (1 << detail);
        double endZ = here + (nextZ - here) * last;
        double endX = here + (nextX - here) * last;
        double endOfNextX = nextX + (opposite - nextX) * last;
        double end = endZ + (endOfNextX - endZ) * last;
        return (int) Math.round(Math.max(Math.max(here, endZ), Math.max(endX, end)));
    }

    /** @param ownGround height of the ground before it was raised to that of the neighbours; trees are rooted there */
    private void addCanopy(BlockState[] blocks, int ownGround, IBiome biome, int blockX, int blockZ, int detail) {
        int top = topOf(blocks);
        int ground = groundBelow(blocks, top, biome, this.generator.getMinY());
        int waterDepth = top - ground;
        if (ground == 0 || top == blocks.length) {
            return;
        }
        Canopy.Stack stack = this.canopies.get(biome, this.generator.getMinY() + ground - 1, waterDepth, detail).at(blockX, blockZ, detail);
        if (stack == null) {
            return;
        }
        int root = waterDepth > CanopySampler.SHALLOW_WATER_DEPTH ? top : Math.min(ground, ownGround);
        for (int i = 0; i < stack.blocks().length; i++) {
            int index = root + stack.bottom() + i;
            if (stack.blocks()[i] != null && index >= ground && index < blocks.length) {
                blocks[index] = stack.blocks()[i];
            }
        }
    }

    /** Ice and snow on the highest block, by vanilla's rule or BTE's, whichever decorates the biome. */
    private void freeze(BlockState[] blocks, IBiome biome, int blockX, int blockZ) {
        int top = topOf(blocks) - 1;
        if (top < 0 || top + 1 >= blocks.length) {
            return;
        }
        int topY = this.generator.getMinY() + top;
        BlockState state = blocks[top];
        Holder<Biome> holder = ((SharedBiome) biome).getBiomeHolder();
        if (this.generator.isFrozenByVanilla(this.level.registryAccess(), holder)) {
            int seaLevel = this.generator.getSeaLevel();
            if (state.is(Blocks.WATER)) {
                if (!holder.value().warmEnoughToRain(new BlockPos(blockX, topY, blockZ), seaLevel)) {
                    blocks[top] = Blocks.ICE.defaultBlockState();
                }
            } else if (SharedMaterialData.ofBlockState(state).canSnowFallOn()
                    && holder.value().getPrecipitationAt(new BlockPos(blockX, topY + 1, blockZ), seaLevel) == Biome.Precipitation.SNOW) {
                addSnow(blocks, top, Blocks.SNOW.defaultBlockState());
            }
            return;
        }
        boolean betterSnowFall = this.generator.getPreset().getConfig().getTerrainSettings().isBetterSnowFall();
        float temperature = FrozenSurfaceHelper.getTemperature(biome, betterSnowFall, blockX, topY + 1, blockZ);
        if (temperature < Constants.SNOW_AND_ICE_TEMP) {
            LocalMaterialData material = SharedMaterialData.ofBlockState(state);
            SurfaceSettings surface = biome.getBiomeSettings().getSurfaceSettings();
            if (material.isMaterial(LocalMaterials.WATER)) {
                blocks[top] = ((SharedMaterialData) surface.getIceBlockReplaced(topY)).getState();
            } else if (material.isMaterial(LocalMaterials.LAVA)) {
                blocks[top] = ((SharedMaterialData) surface.getCooledLavaBlockReplaced(topY)).getState();
            } else if (betterSnowFall || material.canSnowFallOn()) {
                int minY = this.generator.getMinY();
                FrozenSurfaceHelper.startSnowFall(new SnowColumn(blocks, minY), topY + 1, minY, betterSnowFall, temperature);
            }
        }
    }

    /** Blocks of this terrain as the snow of real chunks sees them. */
    private record SnowColumn(BlockState[] blocks, int minY) implements FrozenSurfaceHelper.SnowColumn {
        @Override
        public LocalMaterialData getMaterial(int y) {
            return SharedMaterialData.ofBlockState(this.blocks[y - this.minY]);
        }

        @Override
        public void setMaterial(int y, LocalMaterialData material) {
            BlockState state = ((SharedMaterialData) material).getState();
            if (state.is(Blocks.SNOW)) {
                addSnow(this.blocks, y - this.minY - 1, state);
            } else {
                this.blocks[y - this.minY] = state;
            }
        }
    }

    private static void addSnow(BlockState[] blocks, int top, BlockState snow) {
        blocks[top + 1] = snow;
        if (blocks[top].hasProperty(BlockStateProperties.SNOWY)) {
            blocks[top] = blocks[top].setValue(BlockStateProperties.SNOWY, true);
        }
    }

    /** Index above the highest block that is not air. */
    static int topOf(BlockState[] blocks) {
        int top = blocks.length;
        while (top > 0 && blocks[top - 1].isAir()) {
            top--;
        }
        return top;
    }

    /** Index above the ground under the water that ends at {@code top}. The water of a biome can be any block, ice for example. */
    static int groundBelow(BlockState[] blocks, int top, IBiome biome, int minY) {
        SurfaceSettings surface = biome.getBiomeSettings().getSurfaceSettings();
        int ground = top;
        while (ground > 0 && (blocks[ground - 1].liquid()
                || minY + ground - 1 < surface.getWaterLevelMax()
                && blocks[ground - 1] == ((SharedMaterialData) surface.getWaterBlockReplaced(minY + ground - 1)).getState())) {
            ground--;
        }
        return ground;
    }

    static BlockState[] toBlockStates(FarColumn column) {
        BlockState[] blocks = new BlockState[column.height()];
        for (int index = 0; index < blocks.length; index++) {
            BlockState state = ((SharedMaterialData) column.blockAt(index)).getState();
            blocks[index] = state != null ? state : AIR;
        }
        return blocks;
    }

    /** Leaves, wood, rock, cobwebs, snow and the like, but no grass, flowers or vines. */
    static boolean isVisibleFromAfar(BlockState state) {
        return state.isSolid() || state.getBlock() instanceof LeavesBlock || state.is(Blocks.COBWEB) || state.is(Blocks.SNOW);
    }

    /** Leaves differ in their distance to the trunk, which nobody sees; one state keeps the stored data small. */
    static BlockState simplify(BlockState state) {
        return state.getBlock() instanceof LeavesBlock ? state.getBlock().defaultBlockState() : state;
    }
}
