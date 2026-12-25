package com.pg85.otg.shared.materials;

import com.pg85.otg.exceptions.AmbiguousMaterialException;
import com.pg85.otg.util.minecraft.PlantType;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

    // OTG 1.12 exported a block in its default state without data, so bare stairs face north and only data 0 faces east.
    @Test
    void bareStairsFaceNorth() throws Exception {
        for (String stairs : new String[] {"BRICK_STAIRS", "WOOD_STAIRS", "SMOOTH_STAIRS", "COBBLESTONE_STAIRS", "53"}) {
            assertSame(Direction.NORTH, stairsFacing(stairs), stairs);
            assertSame(Direction.EAST, stairsFacing(stairs + ":0"), stairs + ":0");
            assertSame(Direction.NORTH, stairsFacing(stairs + ":3"), stairs + ":3");
        }
    }

    private static Direction stairsFacing(String material) throws Exception {
        return ((SharedMaterialData) new SharedMaterialReader().readMaterial(material)).getState().getValue(StairBlock.FACING);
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
