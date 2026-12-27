package io.github.jmcjm.bte.shared.gen;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import java.lang.reflect.Method;
import java.util.Collection;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Blocks of an object come out the same whatever order they are written in: a vine's top and hanging
 * faces depend on the block above it, which an object may write before or after the vine, as in OTG 1.12,
 * where a vine's top was drawn from the block above.
 */
class PlacementOrderTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bindTag(Blocks.POINTED_DRIPSTONE, BlockTags.SPELEOTHEMS);
    }

    // The test bootstrap binds no block tags; dripstone finds its column through this one.
    private static void bindTag(Block block, TagKey<Block> tag) {
        try {
            Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
            bind.setAccessible(true);
            bind.invoke(block.builtInRegistryHolder(), List.of(tag));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // A level holding the given blocks and air everywhere else; setBlock writes into the map.
    private static LevelAccessor level(Map<BlockPos, BlockState> blocks) {
        RandomSource random = RandomSource.create(1);
        return (LevelAccessor) Proxy.newProxyInstance(LevelAccessor.class.getClassLoader(), new Class<?>[] {LevelAccessor.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getBlockState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState());
                case "getFluidState" -> blocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState()).getFluidState();
                case "setBlock" -> {
                    blocks.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]);
                    yield true;
                }
                case "getRandom" -> random;
                case "isClientSide" -> false;
                default -> inert(method.getReturnType());
            });
    }

    // Scheduled ticks and the like: an interface whose methods do nothing.
    private static Object inert(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (!type.isInterface()) return null;
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> inert(method.getReturnType()));
    }

    private static final BlockPos P = new BlockPos(0, 64, 0);

    private static BlockState dripstone(String thickness) {
        BlockState s = Blocks.POINTED_DRIPSTONE.defaultBlockState();
        for (Property<?> p : s.getProperties()) {
            if (p.getName().equals("vertical_direction")) s = set(s, p, "down");
            if (p.getName().equals("thickness")) s = set(s, p, thickness);
        }
        return s;
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> p, String value) {
        return state.setValue(p, p.getValue(value).orElseThrow());
    }

    private static BlockState vine(Direction... faces) {
        BlockState s = Blocks.VINE.defaultBlockState();
        for (Direction d : faces) s = s.setValue(VineBlock.PROPERTY_BY_DIRECTION.get(d), true);
        return s;
    }

    // name, blocks as an object writes them, blocks as they must come out (null: as written)
    static Stream<Arguments> cases() {
        bootstrap();
        BlockState STONE = Blocks.STONE.defaultBlockState();
        return Stream.of(
            Arguments.of("vine on a wall under a block", blocks(P, vine(Direction.UP, Direction.NORTH), P.north(), STONE, P.above(), STONE), null),
            Arguments.of("vine hanging from the vine above", blocks(
                P.above(), vine(Direction.NORTH), P.above().north(), STONE,
                P, vine(Direction.NORTH, Direction.EAST), P.east(), STONE), null),
            Arguments.of("vine held only by its top", blocks(P, vine(Direction.UP), P.above(), STONE), null),
            Arguments.of("vine with nothing above loses its top", blocks(P, vine(Direction.UP, Direction.NORTH), P.north(), STONE),
                blocks(P, vine(Direction.NORTH), P.north(), STONE)),
            Arguments.of("vine with only its top and nothing above hangs on the south side, as 1.12 drew it", blocks(P, vine(Direction.UP)),
                blocks(P, vine(Direction.SOUTH))),
            Arguments.of("stalactite", blocks(P.above(), STONE, P, dripstone("frustum"), P.below(), dripstone("tip")), null),
            Arguments.of("stalactite written as tips", blocks(P.above(2), STONE, P.above(), dripstone("tip"), P, dripstone("tip"), P.below(), dripstone("tip")),
                blocks(P.above(), dripstone("base"), P, dripstone("frustum"), P.below(), dripstone("tip")))
        );
    }

    private static Map<BlockPos, BlockState> blocks(Object... posAndState) {
        Map<BlockPos, BlockState> m = new LinkedHashMap<>();
        for (int i = 0; i < posAndState.length; i += 2) m.put((BlockPos) posAndState[i], (BlockState) posAndState[i + 1]);
        return m;
    }

    private static void permutations(List<BlockPos> rest, List<BlockPos> prefix, List<List<BlockPos>> out) {
        if (rest.isEmpty()) {
            out.add(new ArrayList<>(prefix));
            return;
        }
        for (BlockPos p : rest) {
            List<BlockPos> r = new ArrayList<>(rest);
            r.remove(p);
            prefix.add(p);
            permutations(r, prefix, out);
            prefix.remove(prefix.size() - 1);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void everyWriteOrderGivesTheSameBlocks(String name, Map<BlockPos, BlockState> written, Map<BlockPos, BlockState> expected) {
        Map<BlockPos, BlockState> want = expected == null ? written : expected;
        List<List<BlockPos>> orders = new ArrayList<>();
        permutations(new ArrayList<>(written.keySet()), new ArrayList<>(), orders);
        for (List<BlockPos> order : orders) {
            Map<BlockPos, BlockState> world = new HashMap<>();
            LevelAccessor level = level(world);
            PlacedShapes shapes = new PlacedShapes(level, pos -> true, pos -> true, section -> true);
            shapes.deferUntilFinish();
            for (BlockPos pos : order) {
                level.setBlock(pos, written.get(pos), 18);
                shapes.placed(pos, written.get(pos));
            }
            shapes.finish();
            for (Map.Entry<BlockPos, BlockState> e : want.entrySet()) {
                assertEquals(e.getValue(), world.get(e.getKey()), "at " + e.getKey().toShortString() + ", written in the order " + order.stream().map(BlockPos::toShortString).toList());
            }
        }
    }
}
