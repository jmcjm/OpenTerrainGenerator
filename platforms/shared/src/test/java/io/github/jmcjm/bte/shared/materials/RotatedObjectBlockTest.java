package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3BlockFunction;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A rotated BO3 turns every block the way it turns the coordinates: one step takes a block north of the
 * centre to the west of it, so a block that faced north faces west.
 */
class RotatedObjectBlockTest {

    private static SharedMaterialReader READER;

    // Where a block one step north of the centre lands after 0..3 rotations: north, west, south, east.
    private static final int[][] POSITION = { {0, -1}, {-1, 0}, {0, 1}, {1, 0} };

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        READER = new SharedMaterialReader();
        BTEMaterialReader.set(READER);
        SharedMaterials.init();
    }

    // kind, block as written (facing north), then the block after 1, 2 and 3 rotations
    private static final String[][] TABLE = {
        {"stairs", "minecraft:oak_stairs[facing=north,shape=outer_left]", "minecraft:oak_stairs[facing=west,shape=outer_left]", "minecraft:oak_stairs[facing=south,shape=outer_left]", "minecraft:oak_stairs[facing=east,shape=outer_left]"},
        {"door", "minecraft:oak_door[facing=north,hinge=left]", "minecraft:oak_door[facing=west,hinge=left]", "minecraft:oak_door[facing=south,hinge=left]", "minecraft:oak_door[facing=east,hinge=left]"},
        {"fence", "minecraft:oak_fence[north=true]", "minecraft:oak_fence[west=true]", "minecraft:oak_fence[south=true]", "minecraft:oak_fence[east=true]"},
        {"wall", "minecraft:cobblestone_wall[north=low]", "minecraft:cobblestone_wall[west=low]", "minecraft:cobblestone_wall[south=low]", "minecraft:cobblestone_wall[east=low]"},
        {"glass pane", "minecraft:glass_pane[north=true]", "minecraft:glass_pane[west=true]", "minecraft:glass_pane[south=true]", "minecraft:glass_pane[east=true]"},
        {"vine", "minecraft:vine[north=true]", "minecraft:vine[west=true]", "minecraft:vine[south=true]", "minecraft:vine[east=true]"},
        {"vine under a block", "minecraft:vine[north=true,up=true]", "minecraft:vine[up=true,west=true]", "minecraft:vine[south=true,up=true]", "minecraft:vine[east=true,up=true]"},
        {"log", "minecraft:oak_log[axis=z]", "minecraft:oak_log[axis=x]", "minecraft:oak_log[axis=z]", "minecraft:oak_log[axis=x]"},
        {"rail", "minecraft:rail[shape=ascending_north]", "minecraft:rail[shape=ascending_west]", "minecraft:rail[shape=ascending_south]", "minecraft:rail[shape=ascending_east]"},
        {"curved rail", "minecraft:rail[shape=north_east]", "minecraft:rail[shape=north_west]", "minecraft:rail[shape=south_west]", "minecraft:rail[shape=south_east]"},
        {"wall torch", "minecraft:wall_torch[facing=north]", "minecraft:wall_torch[facing=west]", "minecraft:wall_torch[facing=south]", "minecraft:wall_torch[facing=east]"},
        {"sign", "minecraft:oak_sign[rotation=8]", "minecraft:oak_sign[rotation=4]", "minecraft:oak_sign[rotation=0]", "minecraft:oak_sign[rotation=12]"},
        {"banner", "minecraft:white_banner[rotation=9]", "minecraft:white_banner[rotation=5]", "minecraft:white_banner[rotation=1]", "minecraft:white_banner[rotation=13]"},
        {"bed", "minecraft:red_bed[facing=north,part=head]", "minecraft:red_bed[facing=west,part=head]", "minecraft:red_bed[facing=south,part=head]", "minecraft:red_bed[facing=east,part=head]"},
        {"chest", "minecraft:chest[facing=north,type=left]", "minecraft:chest[facing=west,type=left]", "minecraft:chest[facing=south,type=left]", "minecraft:chest[facing=east,type=left]"},
        {"button", "minecraft:stone_button[face=wall,facing=north]", "minecraft:stone_button[face=wall,facing=west]", "minecraft:stone_button[face=wall,facing=south]", "minecraft:stone_button[face=wall,facing=east]"},
        {"mushroom block", "minecraft:brown_mushroom_block[north=false]", "minecraft:brown_mushroom_block[west=false]", "minecraft:brown_mushroom_block[south=false]", "minecraft:brown_mushroom_block[east=false]"},
        {"multi-face block", "minecraft:glow_lichen[north=true]", "minecraft:glow_lichen[west=true]", "minecraft:glow_lichen[south=true]", "minecraft:glow_lichen[east=true]"},
        {"redstone wire", "minecraft:redstone_wire[north=side]", "minecraft:redstone_wire[west=side]", "minecraft:redstone_wire[south=side]", "minecraft:redstone_wire[east=side]"},
    };

    private static BlockState state(LocalMaterialData material) {
        return ((SharedMaterialData) material).getState();
    }

    static Stream<Arguments> cases() {
        return Stream.of(TABLE).flatMap(row -> IntStream.rangeClosed(1, 3)
            .mapToObj(rotation -> Arguments.of(row[0], rotation, row[1], row[rotation + 1])));
    }

    @ParameterizedTest(name = "{0}, rotation {1}")
    @MethodSource("cases")
    void blockTurnsWithItsCoordinates(String kind, int rotation, String written, String expected) throws Exception {
        BO3BlockFunction block = new BO3BlockFunction();
        block.x = POSITION[0][0];
        block.z = POSITION[0][1];
        block.material = READER.readMaterial(written);

        for (int i = 0; i < rotation; i++) {
            block = block.rotate();
        }

        assertEquals(POSITION[rotation][0], block.x, "x");
        assertEquals(POSITION[rotation][1], block.z, "z");
        // equals() compares only the block, not its state.
        assertEquals(state(READER.readMaterial(expected)), state(block.material));
    }
}
