package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.bo4.BO4Loader;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4RandomBlockFunction;
import io.github.jmcjm.bte.customobject.bofunctions.LegacyBlockEntities;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.exceptions.AmbiguousMaterialException;
import io.github.jmcjm.bte.exceptions.UnknownMaterialException;
import io.github.jmcjm.bte.util.minecraft.PlantType;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SharedMaterialReaderTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Block read(String material) throws Exception {
        return ((SharedMaterialData) new SharedMaterialReader().readMaterial(material)).getState().getBlock();
    }

    // minecraft:grass was short grass in 1.13-1.20.2 and no longer exists; the 1.12 name GRASS is the grass block.
    // The namespaced id is refused rather than guessed. The bare legacy name GRASS and GRASS:0 stay the grass block.
    @Test
    void preRenameShortGrassIdIsRefusedAndLegacyGrassIsTheGrassBlock() throws Exception {
        assertThrows(AmbiguousMaterialException.class, () -> read("minecraft:grass"));
        assertThrows(AmbiguousMaterialException.class, () -> read("Minecraft:Grass"));
        assertThrows(AmbiguousMaterialException.class, () -> read("minecraft:grass[snowy=false]"));
        assertSame(Blocks.SHORT_GRASS, read("LONG_GRASS:1"));
        assertSame(Blocks.GRASS_BLOCK, read("GRASS"));
        assertSame(Blocks.GRASS_BLOCK, read("GRASS:0"));
        assertSame(Blocks.GRASS_BLOCK, read("minecraft:grass:0"));
        assertSame(Blocks.GRASS_BLOCK, read("minecraft:grass_block"));
        // Block 31 without data is its default state, the 1.12 dead shrub; data 1 is grass, 2 fern.
        assertSame(Blocks.DEAD_BUSH, read("LONG_GRASS"));
        assertSame(Blocks.DEAD_BUSH, read("LONG_GRASS:0"));
        assertSame(Blocks.FERN, read("LONG_GRASS:2"));
        // Numeric block 31 is the same tallgrass, not the modern double plant tall_grass.
        assertSame(Blocks.DEAD_BUSH, read("31"));
        assertSame(Blocks.SHORT_GRASS, read("31:1"));
        assertSame(Blocks.FERN, read("31:2"));
        // Block 38 is 1.12's red_flower, not the double plant rose_bush; 37 the dandelion.
        assertSame(Blocks.POPPY, read("38"));
        assertSame(Blocks.AZURE_BLUET, read("38:3"));
        assertSame(Blocks.OXEYE_DAISY, read("38:8"));
        assertSame(Blocks.DANDELION, read("37"));
        // A 1.12 double plant upper half (data 8-11) is an upper half; its species comes from the lower half.
        assertSame(DoubleBlockHalf.UPPER, ((SharedMaterialData) new SharedMaterialReader().readMaterial("175:8")).getState().getValue(DoublePlantBlock.HALF));
    }

    // State OTG 1.12 placed for the text (data and defaults read out of Minecraft 1.12.2), as today's block state.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // upper case, numbers and data are 1.12; lower case without data is today's block
        "PUMPKIN                  | carved_pumpkin[facing=north]",
        "pumpkin                  | pumpkin",
        "minecraft:pumpkin        | pumpkin",
        "STONE_SLAB               | smooth_stone_slab",
        "minecraft:stone_slab     | stone_slab",
        "minecraft:stone_slab:3   | cobblestone_slab",
        "minecraft:bone_block     | bone_block[axis=y]",
        "minecraft:snow           | snow[layers=1]",
        "minecraft:snow:0         | snow_block",
        "oak_log:4                | oak_log[axis=x]",
        // names that were skipped
        "HUGE_MUSHROOM_1          | brown_mushroom_block",
        "HUGE_MUSHROOM_2:10       | mushroom_stem[up=false,down=false]",
        "STONE_SLAB2:8            | red_sandstone_slab[type=top]",
        "DOUBLE_STONE_SLAB2       | red_sandstone_slab[type=double]",
        "CAKE_BLOCK               | cake",
        "TRAP_DOOR                | oak_trapdoor",
        "FENCE_GATE               | oak_fence_gate[facing=north]",
        "STAINED_GLASS            | white_stained_glass",
        "SAPLING                  | oak_sapling",
        "CONCRETE                 | white_concrete",
        "PORTAL                   | nether_portal[axis=x]",
        "LOG2:5                   | dark_oak_log[axis=x]",
        "minecraft:planks         | oak_planks",
        // default states that are not data 0
        "86                       | carved_pumpkin[facing=north]",
        "91                       | jack_o_lantern[facing=north]",
        "99                       | brown_mushroom_block",
        "100                      | red_mushroom_block",
        "BONE_BLOCK               | bone_block[axis=x]",
        "LEVER                    | lever[face=wall,facing=north]",
        // stairs: a name is the default state its export left out, a number is data 0
        "BRICK_STAIRS             | brick_stairs[facing=north]",
        "WOOD_STAIRS:0            | oak_stairs[facing=east]",
        "WOOD_STAIRS:15           | oak_stairs[facing=north,half=top]",
        "53                       | oak_stairs[facing=east]",
        "53:3                     | oak_stairs[facing=north]",
        "DISPENSER                | dispenser[facing=north]",
        "23                       | dispenser[facing=down]",
        // data
        "BONE_BLOCK:0             | bone_block[axis=y]",
        "BONE_BLOCK:4             | bone_block[axis=x]",
        "216:8                    | bone_block[axis=z]",
        "86.0                     | carved_pumpkin[facing=south]",
        "35.14                    | red_wool",
        "124                      | redstone_lamp[lit=true]",
        "WATER                    | water[level=0]",
        "9:3                      | water[level=3]",
        "STATIONARY_LAVA:2        | lava[level=2]",
        "96:9                     | oak_trapdoor[facing=south,half=top]",
        "69:13                    | lever[face=floor,facing=north,powered=true]",
        "SNOW:3                   | snow[layers=4]",
        "44:31                    | quartz_slab[type=top]",
        "LEAVES:5                 | spruce_leaves[distance=1,persistent=true]",
        "145:3                    | anvil[facing=east]",
        // content that lived in the block entity
        "26:11                    | red_bed[facing=east,part=head]",
        "176                      | black_banner[rotation=0]",
        "176:12                   | black_banner[rotation=12]",
        "WALL_BANNER:4            | black_wall_banner[facing=west]",
        "144:1                    | skeleton_skull[rotation=0]",
        "SKULL:3                  | skeleton_wall_skull[facing=south]",
        "FLOWER_POT               | flower_pot",
    })
    void oldNamesGiveTheStateOfOtg112(String material, String expected) throws Exception {
        assertSame(state("minecraft:" + expected), state(material));
    }

    // 1.12 refused these too.
    @ParameterizedTest
    @ValueSource(strings = {"59:9", "WATER:16", "LOG_2:2"})
    void dataThatOtg112RefusedIsRefused(String material) {
        assertThrows(UnknownMaterialException.class, () -> state(material));
    }

    private static BlockState state(String material) throws Exception {
        return ((SharedMaterialData) new SharedMaterialReader().readMaterial(material)).getState();
    }

    // The NBT file of an old object names the kind or colour; wall or floor and direction come from the text.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "SKULL:3            | SkullType | 1 | 0  | wither_skeleton_wall_skull[facing=south]",
        "144:1              | SkullType | 4 | 12 | creeper_head[rotation=12]",
        "176:12             | Base      | 1 | 0  | red_banner[rotation=12]",
        "177:4              | Base      | 15 | 0 | white_wall_banner[facing=west]",
        "26:11              | color     | 11 | 0 | blue_bed[facing=east,part=head]",
        // a name of today has its colour, and converted files count Base the other way round
        "minecraft:black_wall_banner[facing=south] | Base | 15 | 0 | black_wall_banner[facing=south]",
        "minecraft:red_bed[facing=east] | color | 11 | 0 | red_bed[facing=east]",
        "minecraft:player_wall_head[facing=south] | SkullType | 3 | 8 | player_wall_head[facing=south]",
    })
    void nbtFileGivesTheContent(String material, String tag, int value, int rot, String expected) throws Exception {
        NamedBinaryTag nbt = new NamedBinaryTag(NamedBinaryTag.Type.TAG_Compound, "", new NamedBinaryTag[] {
            tag.equals("SkullType") ? new NamedBinaryTag(NamedBinaryTag.Type.TAG_Byte, tag, (byte) value) : new NamedBinaryTag(NamedBinaryTag.Type.TAG_Int, tag, value),
            new NamedBinaryTag(NamedBinaryTag.Type.TAG_Byte, "Rot", (byte) rot),
            new NamedBinaryTag(NamedBinaryTag.Type.TAG_End, null, null)
        });
        SharedMaterialReader reader = new SharedMaterialReader();
        assertSame(state("minecraft:" + expected),
            ((SharedMaterialData) LegacyBlockEntities.withContent(material, reader.readMaterial(material), nbt, reader)).getState());
    }

    @Test
    void randomBlockOfABo4TakesTheContentToo(@TempDir Path dir) throws Exception {
        try (DataOutputStream nbt = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(dir.resolve("banner.nbt"))))) {
            nbt.writeByte(10); // compound
            nbt.writeUTF("");
            nbt.writeByte(8); // string
            nbt.writeUTF("id");
            nbt.writeUTF("minecraft:banner");
            nbt.writeByte(3); // int
            nbt.writeUTF("Base");
            nbt.writeInt(1);
            nbt.writeByte(0);
        }
        Path file = dir.resolve("Obj.bo4");
        Files.writeString(file, "RandomBlock(0,0,0,WALL_BANNER:3,banner.nbt,50,minecraft:black_banner,banner.nbt,50)\n");
        CustomObjectResourcesManager functions = new CustomObjectResourcesManager();
        new BO4Loader(functions);
        SharedMaterialReader reader = new SharedMaterialReader();
        BO4 object = new BO4("Obj", file.toFile(), null);
        assertTrue(object.onEnable("Test", dir, null, reader, functions, null));

        BO4RandomBlockFunction block = (BO4RandomBlockFunction) object.getConfig().getBlockFunctions("Test", dir, null, reader, functions, null)[0];

        assertSame(state("minecraft:red_wall_banner[facing=south]"), ((SharedMaterialData) block.blocks[0]).getState());
        assertSame(state("minecraft:black_banner"), ((SharedMaterialData) block.blocks[1]).getState());
    }

    // Biome Bundle writes 1.12's bare LONG_GRASS as Grass(minecraft:tall_grass,...).
    @Test
    void doublePlantGivenAsBlockIdIsPlacedWithBothHalves() throws Exception {
        PlantType plant = PlantType.getPlant("minecraft:tall_grass", new SharedMaterialReader());
        BlockState bottom = ((SharedMaterialData) plant.getBottomMaterial()).getState();
        assertSame(Blocks.TALL_GRASS, bottom.getBlock());
        assertSame(DoubleBlockHalf.LOWER, bottom.getValue(DoublePlantBlock.HALF));
        assertNotNull(plant.getTopMaterial());
        BlockState top = ((SharedMaterialData) plant.getTopMaterial()).getState();
        assertSame(Blocks.TALL_GRASS, top.getBlock());
        assertSame(DoubleBlockHalf.UPPER, top.getValue(DoublePlantBlock.HALF));
    }
}
