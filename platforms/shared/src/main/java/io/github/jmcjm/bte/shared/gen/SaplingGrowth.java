package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.settings.biome.BiomeResourceSettings;
import io.github.jmcjm.bte.customobject.resource.SaplingResource;
import io.github.jmcjm.bte.interfaces.ISaplingSpawner;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.minecraft.SaplingType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Random;

/** The {@code Sapling()} resource: what grows from the saplings and mushrooms of a biome. */
public final class SaplingGrowth {
    private static final int TRIES = 10;
    // Tell the clients, but no neighbours: the tree or the sapling follows at once.
    private static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private SaplingGrowth() {}

    /**
     * Grows the sapling, bamboo shoot or mushroom at {@code pos} as the biome's {@code Sapling()} says.
     *
     * @return whether something has grown, or null when the biome says nothing about it and vanilla decides
     */
    public static @Nullable Boolean grow(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator)) {
            return null;
        }
        BiomeResourceSettings biome = generator.getInternalGenerator().getCachedBiomeProvider()
                .getBiomeConfig(pos.getX(), pos.getZ()).getResourceSettings();
        Block block = state.getBlock();
        LocalMaterialData material = SharedMaterialData.ofBlockState(block.defaultBlockState());

        ISaplingSpawner grower = null;
        BlockPos corner = findFour(level, pos, block);
        boolean wide = corner != null;
        if (wide) {
            grower = biome.getCustomBigSaplingGrowers().get(material);
            if (grower == null) {
                SaplingType type = wideType(block);
                if (type != null) {
                    grower = biome.getSaplingGrower(type);
                    if (grower == null) {
                        return null; // Vanilla's wide tree, not four times the narrow one
                    }
                }
            }
        }
        if (grower == null) {
            wide = false;
            corner = pos;
            grower = biome.getCustomSaplingGrowers().get(material);
            SaplingType type = grower == null ? narrowType(block, state) : null;
            if (type != null) {
                grower = biome.getSaplingGrower(type);
            }
        }
        return grower == null ? null : grow(level, generator, (SaplingResource) grower, corner, wide);
    }

    private static boolean grow(ServerLevel level, SharedBTEChunkGenerator generator, SaplingResource grower, BlockPos corner, boolean wide) {
        List<BlockPos> saplings = wide
                ? List.of(corner, corner.east(), corner.south(), corner.east().south()) : List.of(corner);
        List<BlockState> before = saplings.stream().map(level::getBlockState).toList();
        for (BlockPos sapling : saplings) {
            level.setBlock(sapling, level.getFluidState(sapling).createLegacyBlock(), SET_FLAGS);
        }

        String presetFolder = generator.getPreset().getFolderName();
        SharedWorldGenRegion region = generator.createWorldGenRegion(presetFolder, level, level.getChunkAt(corner));
        Random random = new Random();
        for (int i = 0; i < TRIES; i++) {
            if (grower.growSapling(region, random, wide, corner.getX(), corner.getY(), corner.getZ(), presetFolder,
                    BTE.getEngine().getBTERootFolder(), BTE.getEngine().getCustomObjectManager(),
                    BTE.getEngine().getDimensionPresetLoader().getMaterialReader(),
                    BTE.getEngine().getCustomObjectResourcesManager(), BTE.getEngine().getModLoadedChecker())) {
                return true;
            }
        }
        for (int i = 0; i < saplings.size(); i++) {
            level.setBlock(saplings.get(i), before.get(i), SET_FLAGS);
        }
        return false;
    }

    /** The corner with the lowest x and z of a square of four saplings around {@code pos}, or null. */
    private static @Nullable BlockPos findFour(ServerLevel level, BlockPos pos, Block block) {
        for (int dx = 0; dx >= -1; dx--) {
            for (int dz = 0; dz >= -1; dz--) {
                BlockPos corner = pos.offset(dx, 0, dz);
                if (level.getBlockState(corner).is(block) && level.getBlockState(corner.east()).is(block)
                        && level.getBlockState(corner.south()).is(block) && level.getBlockState(corner.east().south()).is(block)) {
                    return corner;
                }
            }
        }
        return null;
    }

    private static @Nullable SaplingType wideType(Block block) {
        if (block == Blocks.DARK_OAK_SAPLING) return SaplingType.DarkOak;
        if (block == Blocks.SPRUCE_SAPLING) return SaplingType.HugeRedwood;
        if (block == Blocks.JUNGLE_SAPLING) return SaplingType.BigJungle;
        if (block == Blocks.PALE_OAK_SAPLING) return SaplingType.All;
        return null;
    }

    private static @Nullable SaplingType narrowType(Block block, BlockState state) {
        if (block == Blocks.OAK_SAPLING) return SaplingType.Oak;
        if (block == Blocks.SPRUCE_SAPLING) return SaplingType.Redwood;
        if (block == Blocks.BIRCH_SAPLING) return SaplingType.Birch;
        if (block == Blocks.JUNGLE_SAPLING) return SaplingType.SmallJungle;
        if (block == Blocks.ACACIA_SAPLING) return SaplingType.Acacia;
        if (block == Blocks.BAMBOO_SAPLING) return SaplingType.Bamboo;
        if (block == Blocks.RED_MUSHROOM) return SaplingType.RedMushroom;
        if (block == Blocks.BROWN_MUSHROOM) return SaplingType.BrownMushroom;
        if (block == Blocks.DARK_OAK_SAPLING || block == Blocks.PALE_OAK_SAPLING) return null; // Need a square of four
        // Saplings newer than the list of types
        return state.is(BlockTags.SAPLINGS) ? SaplingType.All : null;
    }
}
