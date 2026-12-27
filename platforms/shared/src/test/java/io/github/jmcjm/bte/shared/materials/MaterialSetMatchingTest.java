package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaterialSetMatchingTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
        LOG_X = log(Direction.Axis.X);
        LOG_Y = log(Direction.Axis.Y);
        LOG_Z = log(Direction.Axis.Z);
    }

    private static LocalMaterialData m(BlockState state) {
        return SharedMaterialData.ofBlockState(state);
    }

    private static MaterialSet set(String list) throws Exception {
        MaterialSet set = new MaterialSet();
        for (String entry : StringHelper.readCommaSeperatedString(list)) {
            set.parseAndAdd(entry);
        }
        return set;
    }

    private static BlockState log(Direction.Axis axis) {
        return Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static BlockState sandstoneSlab(SlabType type) {
        return Blocks.SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState leaves(int distance) {
        return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, distance);
    }

    private static BlockState LOG_X;
    private static BlockState LOG_Y;
    private static BlockState LOG_Z;

    static Stream<Arguments> lists() {
        bootstrap();
        return Stream.of(
            Arguments.of("plain id", "minecraft:grass_block",
                List.of(Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState().setValue(SnowyBlock.SNOWY, true)),
                List.of(Blocks.DIRT.defaultBlockState())),
            Arguments.of("id with properties", "minecraft:oak_log[axis=x]", List.of(LOG_X), List.of(LOG_Y, LOG_Z)),
            Arguments.of("default value written out", "minecraft:oak_log[axis=y]", List.of(LOG_Y), List.of(LOG_X, LOG_Z)),
            Arguments.of("one property of several", "minecraft:oak_leaves[persistent=true]",
                List.of(leaves(3).setValue(LeavesBlock.PERSISTENT, true)), List.of(leaves(3))),
            Arguments.of("leaves with a distance", "minecraft:oak_leaves[distance=5]", List.of(leaves(5)), List.of(leaves(1))),
            Arguments.of("upper-case property", "minecraft:oak_log[AXIS=x]", List.of(LOG_X), List.of(LOG_Y, LOG_Z)),
            Arguments.of("1.12 name without data", "LOG", List.of(LOG_X, LOG_Y, LOG_Z), List.of(Blocks.SPRUCE_LOG.defaultBlockState())),
            Arguments.of("1.12 name with data", "LOG:4", List.of(LOG_X), List.of(LOG_Y, LOG_Z)),
            Arguments.of("numeric id", "17", List.of(LOG_X, LOG_Y, LOG_Z), List.of(Blocks.STONE.defaultBlockState())),
            Arguments.of("numeric id with data", "17:8", List.of(LOG_Z), List.of(LOG_X, LOG_Y)),
            Arguments.of("two states of one block", "minecraft:oak_log[axis=x],minecraft:oak_log[axis=z]", List.of(LOG_X, LOG_Z), List.of(LOG_Y)),
            Arguments.of("two 1.12 states of one block", "LOG:4,LOG:8", List.of(LOG_X, LOG_Z), List.of(LOG_Y)),
            Arguments.of("default and other 1.12 state", "LOG:0,LOG:4", List.of(LOG_Y, LOG_X), List.of(LOG_Z)),
            Arguments.of("double and single slab", "43:1,44:1",
                List.of(sandstoneSlab(SlabType.DOUBLE), sandstoneSlab(SlabType.BOTTOM)), List.of(sandstoneSlab(SlabType.TOP))),
            Arguments.of("plain name of a non-default state", "DOUBLE_STEP",
                List.of(Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE)), List.of()),
            Arguments.of("tag", "#minecraft:logs,minecraft:stone", List.of(Blocks.STONE.defaultBlockState()), List.of(Blocks.DIRT.defaultBlockState())),
            Arguments.of("unknown id", "minecraft:no_such_block,minecraft:stone", List.of(Blocks.STONE.defaultBlockState()), List.of(Blocks.DIRT.defaultBlockState())),
            Arguments.of("blank", "blank,minecraft:stone", List.of(Blocks.STONE.defaultBlockState()), List.of(Blocks.AIR.defaultBlockState()))
        );
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("lists")
    void listMatchesWhatItSaysAndIsWrittenBackAsWritten(String name, String list, List<BlockState> matching, List<BlockState> notMatching) throws Exception {
        MaterialSet set = set(list);
        for (int round = 0; round < 3; round++) {
            assertEquals(list, set.toString(), "write-back, round " + round);
            for (BlockState state : matching) {
                assertTrue(set.contains(m(state)), state + " in round " + round);
            }
            for (BlockState state : notMatching) {
                assertFalse(set.contains(m(state)), state + " in round " + round);
            }
            set = set(set.toString());
        }
    }

    @Test
    void rotatedListTurnsSideNamesAndSideValues() throws Exception {
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        MaterialSet fenceNorth = set("minecraft:oak_fence[north=true]").rotate();
        assertTrue(fenceNorth.contains(m(fence.setValue(CrossCollisionBlock.WEST, true))));
        assertFalse(fenceNorth.contains(m(fence)));
        assertFalse(fenceNorth.contains(m(fence.setValue(CrossCollisionBlock.NORTH, true))));

        BlockState stairs = Blocks.OAK_STAIRS.defaultBlockState();
        MaterialSet stairsNorth = set("minecraft:oak_stairs[facing=north]").rotate();
        assertTrue(stairsNorth.contains(m(stairs.setValue(StairBlock.FACING, Direction.WEST))));
        assertFalse(stairsNorth.contains(m(stairs.setValue(StairBlock.FACING, Direction.NORTH))));

        MaterialSet logX = set("LOG:4").rotate();
        assertTrue(logX.contains(m(LOG_Z)));
        assertFalse(logX.contains(m(LOG_X)));
    }
}
