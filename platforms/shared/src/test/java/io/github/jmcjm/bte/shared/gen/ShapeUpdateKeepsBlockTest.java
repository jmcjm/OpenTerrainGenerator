package io.github.jmcjm.bte.shared.gen;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluid;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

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
        return level(blocks, new HashSet<>());
    }

    private static LevelAccessor level(Map<BlockPos, BlockState> blocks, Set<BlockPos> fluidTicks) {
        RandomSource random = RandomSource.create(1);
        return (LevelAccessor) Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(), new Class<?>[] {LevelAccessor.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getBlockState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState());
                case "getFluidState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState()).getFluidState();
                case "setBlock" -> {
                    blocks.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]);
                    yield true;
                }
                case "scheduleTick" -> {
                    if (args[1] instanceof Fluid) {
                        fluidTicks.add(((BlockPos) args[0]).immutable());
                    }
                    yield null;
                }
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
        assertEquals(lower, SharedWorldGenRegion.updateShapeKeepingBlock(lower, onGrass, onGrass, pos));
        LevelAccessor empty = level(Map.of());
        assertEquals(upper, SharedWorldGenRegion.updateShapeKeepingBlock(upper, empty, empty, pos));
    }

    // Fence-to-fence and wall cases need block tags, which the test bootstrap does not bind.
    @Test
    void panesAndFencesStillConnect() {
        BlockPos pos = new BlockPos(0, 64, 0);
        LevelAccessor besidePane = level(Map.of(pos.east(), Blocks.GLASS_PANE.defaultBlockState()));
        BlockState pane = SharedWorldGenRegion.updateShapeKeepingBlock(Blocks.GLASS_PANE.defaultBlockState(), besidePane, besidePane, pos);
        assertTrue(pane.getValue(CrossCollisionBlock.EAST));
        LevelAccessor besideStone = level(Map.of(pos.north(), Blocks.STONE.defaultBlockState()));
        BlockState fence = SharedWorldGenRegion.updateShapeKeepingBlock(Blocks.OAK_FENCE.defaultBlockState(), besideStone, besideStone, pos);
        assertTrue(fence.getValue(CrossCollisionBlock.NORTH));

    }

    // Two panes in the middle of a pool, and what stands beside the water next to them.
    @ParameterizedTest
    @CsvSource({
            "water,          water, false",
            "redstone_torch, water, false",
            "air,            water, true",
            "lava,           water, true",
            "water,          stone, false",
            "air,            stone, true",
    })
    void reshapedBlocksWakeOnlyWaterThatCanFlow(String besideTheWater, String placed, boolean flows) {
        BlockPos pane = new BlockPos(8, 64, 8);
        BlockPos water = pane.west();
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(4, 62, 4, 12, 66, 12)) {
            blocks.put(pos.immutable(), Blocks.WATER.defaultBlockState());
        }
        blocks.put(water.west(), block(besideTheWater));
        blocks.put(pane, Blocks.GLASS_PANE.defaultBlockState());
        blocks.put(pane.east(), Blocks.GLASS_PANE.defaultBlockState());
        Set<BlockPos> ticks = new HashSet<>();
        PlacedShapes shapes = new PlacedShapes(level(blocks, ticks), pos -> true, pos -> true, section -> true);
        shapes.deferUntilFinish();
        // Water that an object writes itself, or water that was there and only touches a block with a new shape.
        shapes.placed(block(placed).is(Blocks.WATER) ? water : pane.below(3), block(placed));
        shapes.placed(pane, blocks.get(pane));

        shapes.finish();

        assertTrue(blocks.get(pane).getValue(CrossCollisionBlock.EAST), "the panes connect");
        assertEquals(flows ? Set.of(water) : Set.of(), ticks);
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name)).defaultBlockState();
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
