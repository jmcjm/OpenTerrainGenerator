package com.pg85.otg.shared.materials;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class SharedMaterialReaderTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Block read(String material) throws Exception {
        return ((SharedMaterialData) new SharedMaterialReader().readMaterial(material)).getState().getBlock();
    }

    // Presets written for 1.13-1.20.2 (Biome Bundle 1.20.1) name short grass minecraft:grass, the id
    // Mojang renamed to minecraft:short_grass in 1.20.3. Reading it as the grass block made
    // Grass(minecraft:grass,...) place full grass_block cubes all over flat biomes.
    // The bare legacy name GRASS and GRASS:0 are the 1.12 grass block and must stay one.
    @Test
    void preRenameShortGrassIdIsShortGrassAndLegacyGrassIsTheGrassBlock() throws Exception {
        assertSame(Blocks.SHORT_GRASS, read("minecraft:grass"));
        assertSame(Blocks.SHORT_GRASS, read("LONG_GRASS:1"));
        assertSame(Blocks.GRASS_BLOCK, read("GRASS"));
        assertSame(Blocks.GRASS_BLOCK, read("GRASS:0"));
        assertSame(Blocks.GRASS_BLOCK, read("minecraft:grass:0"));
        assertSame(Blocks.GRASS_BLOCK, read("minecraft:grass_block"));
    }
}
