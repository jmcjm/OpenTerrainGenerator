package com.pg85.otg.shared.gen;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeUpdateKeepsBlockTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // A level that holds the given blocks and air everywhere else.
    private static LevelAccessor level(Map<BlockPos, BlockState> blocks) {
        RandomSource random = RandomSource.create(1);
        return (LevelAccessor) Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(), new Class<?>[] {LevelAccessor.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getBlockState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState());
                case "getFluidState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState()).getFluidState();
                case "getRandom" -> random;
                case "isClientSide" -> false;
                default -> {
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) yield false;
                    if (type == int.class) yield 0;
                    yield null;
                }
            });
    }

    // The lower half is written before the upper one exists; vanilla's update would turn it into air.
    @Test
    void doublePlantHalvesSurviveTheShapeUpdateDuringPlacement() {
        BlockPos pos = new BlockPos(0, 64, 0);
        BlockState lower = Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
        LevelAccessor onGrass = level(Map.of(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState()));
        assertEquals(lower, SharedWorldGenRegion.updateShapeKeepingBlock(lower, onGrass, pos));
        assertEquals(upper, SharedWorldGenRegion.updateShapeKeepingBlock(upper, level(Map.of()), pos));
    }

    // Fence-to-fence and wall cases need block tags, which the test bootstrap does not bind.
    @Test
    void panesAndFencesStillConnect() {
        BlockPos pos = new BlockPos(0, 64, 0);
        BlockState pane = SharedWorldGenRegion.updateShapeKeepingBlock(Blocks.GLASS_PANE.defaultBlockState(),
            level(Map.of(pos.east(), Blocks.GLASS_PANE.defaultBlockState())), pos);
        assertTrue(pane.getValue(CrossCollisionBlock.EAST));
        BlockState fence = SharedWorldGenRegion.updateShapeKeepingBlock(Blocks.OAK_FENCE.defaultBlockState(),
            level(Map.of(pos.north(), Blocks.STONE.defaultBlockState())), pos);
        assertTrue(fence.getValue(CrossCollisionBlock.NORTH));

    }

    // A Minecraft update can give one of these classes a shape of its own.
    @Test
    void classesThatIgnoreTheirNeighboursInheritTheEmptyShapeUpdate() {
        for (Class<?> block : PlacedShapes.IGNORE_NEIGHBOURS) {
            for (Class<?> type = block; type != BlockBehaviour.class; type = type.getSuperclass()) {
                assertTrue(Arrays.stream(type.getDeclaredMethods()).noneMatch(method -> method.getName().equals("updateShape")),
                    type + " overrides updateShape");
            }
        }
    }
}
