package io.github.jmcjm.bte.shared.gen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The faces Minecraft 1.12 drew for a vine: the sides it was stored with, whether or not a block holds them, and a top
 * only below a solid face. Converted presets write {@code up=true} for every vine, because 1.12 did not store the top.
 * Vanilla's shape update cannot decide this: it finds no valid face on a vine without support and gives up on it whole,
 * and it needs the blocks beside the vine, which a later chunk may still have to write.
 */
final class VineFaces {
    private VineFaces() {
    }

    /** Takes the top from a vine that has a side and nothing above to hold on to. */
    static BlockState withoutLooseTop(BlockState vine, BlockGetter level, BlockPos pos) {
        return vine.getValue(VineBlock.UP) && hasSide(vine) && !isBelowSolidFace(level, pos)
            ? vine.setValue(VineBlock.UP, false)
            : vine;
    }

    /** The faces once the block above is final. 1.12 drew a vine without any face like one on the south side. */
    static BlockState finished(BlockState vine, BlockGetter level, BlockPos pos) {
        if (hasSide(vine)) {
            return withoutLooseTop(vine, level, pos);
        }
        return Blocks.VINE.defaultBlockState()
            .setValue(isBelowSolidFace(level, pos) ? VineBlock.UP : VineBlock.SOUTH, true);
    }

    private static boolean hasSide(BlockState vine) {
        return vine.getValue(VineBlock.NORTH) || vine.getValue(VineBlock.EAST)
            || vine.getValue(VineBlock.SOUTH) || vine.getValue(VineBlock.WEST);
    }

    private static boolean isBelowSolidFace(BlockGetter level, BlockPos pos) {
        return VineBlock.isAcceptableNeighbour(level, pos.above(), Direction.UP);
    }
}
