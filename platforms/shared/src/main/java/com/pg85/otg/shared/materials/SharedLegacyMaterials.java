package com.pg85.otg.shared.materials;

import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.util.minecraft.BlockNames;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

// Converts any (1.12.2 or lower) legacy block names/ids + data to the new (1.16) format.
// TODO: Can probably use some Forge method to convert data to the new format, don't do it all manually?
// ^ At least this way we have full control and can accommodate for any legacy OTG names/data/aliases etc.
// Block.getStateById() says //Forge: Do not use, use GameRegistry. GameRegistry doesn't appear to provide what we need though(?)
class SharedLegacyMaterials
{
	// TODO: Don't need any names here that match 1.16's
	static BlockState fromLegacyBlockName(String oldBlockName)
	{
        return switch (oldBlockName) {
			/*
			case "minecraft:silver_shulker_box":
				return Blocks.DYED_SHULKER_BOX.lightGray().defaultBlockState();
			case "minecraft:silver_glazed_terracotta":
				return Blocks.GLAZED_TERRACOTTA.lightGray().defaultBlockState();
			*/
            case "stationary_water", "flowing_water" -> Blocks.WATER.defaultBlockState();
            case "stationary_lava", "flowing_lava" -> Blocks.LAVA.defaultBlockState();
            case "stained_clay" -> Blocks.DYED_TERRACOTTA.white().defaultBlockState();
            case "hard_clay" -> Blocks.TERRACOTTA.defaultBlockState();
            case "step" -> Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
            case "sugar_cane_block" -> Blocks.SUGAR_CANE.defaultBlockState();
            case "melon_block" -> Blocks.MELON.defaultBlockState();
            case "water_lily" -> Blocks.LILY_PAD.defaultBlockState();
            case "soil" -> Blocks.FARMLAND.defaultBlockState();
            case "grass" -> Blocks.GRASS_BLOCK.defaultBlockState();
            // Block 31 without data is its default state, type DEAD_BUSH (the 1.12 dead shrub), as in vanilla's 1.13 flattening
            case "long_grass" -> Blocks.DEAD_BUSH.defaultBlockState();
            case "mycel" -> Blocks.MYCELIUM.defaultBlockState();
            case "snow_layer" -> Blocks.SNOW.defaultBlockState();
            case "leaves" -> Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
            case "leaves_2" -> Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
            case "red_rose", "red_flower" -> Blocks.POPPY.defaultBlockState();
            case "grass_path" -> Blocks.DIRT_PATH.defaultBlockState();
            case "daylight_detector_inverted" -> Blocks.DAYLIGHT_DETECTOR.defaultBlockState().setValue(DaylightDetectorBlock.INVERTED, true);
            case "double_plant" -> Blocks.SUNFLOWER.defaultBlockState();
            case "wood_stairs", "oak_stairs" ->
                    Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "birch_wood_stairs", "birch_stairs" ->
                    Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "spruce_wood_stairs", "spruce_stairs" ->
                    Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "jungle_wood_stairs", "jungle_stairs" ->
                    Blocks.JUNGLE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "cobblestone_stairs", "stone_stairs" ->
                    Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "nether_brick_stairs" ->
                    Blocks.NETHER_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "sandstone_stairs" ->
                    Blocks.SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "quartz_stairs" ->
                    Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "acacia_stairs" ->
                    Blocks.ACACIA_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "dark_oak_stairs" ->
                    Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "red_sandstone_stairs" ->
                    Blocks.RED_SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "purpur_stairs" ->
                    Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "brick_stairs" -> Blocks.BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "stone_brick_stairs", "smooth_stairs" ->
                    Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            case "quartz_ore" -> Blocks.NETHER_QUARTZ_ORE.defaultBlockState();
            case "yellow_flower" -> Blocks.DANDELION.defaultBlockState();
            case "web" -> Blocks.COBWEB.defaultBlockState();
            case "wall_banner" -> Blocks.WALL_BANNER.white().defaultBlockState();
            case "redstone_lamp_on" -> Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
            case "redstone_lamp_off" -> Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false);
            case "wool" -> Blocks.WOOL.white().defaultBlockState();
            case "wooden_button", "wood_button" -> Blocks.OAK_BUTTON.defaultBlockState();
            case "waterlily" -> Blocks.LILY_PAD.defaultBlockState();
            case "log" -> Blocks.OAK_LOG.defaultBlockState();
            // OTG 1.12's WOOD (Bukkit's name for id 5) is planks, as WOOD:0 is.
            case "wood" -> Blocks.OAK_PLANKS.defaultBlockState();
            case "log_2" -> Blocks.ACACIA_LOG.defaultBlockState();
            case "magma" -> Blocks.MAGMA_BLOCK.defaultBlockState();
            case "tallgrass" -> Blocks.DEAD_BUSH.defaultBlockState();
            case "cobble_wall" -> Blocks.COBBLESTONE_WALL.defaultBlockState();
            case "iron_fence" -> Blocks.IRON_BARS.defaultBlockState();
            case "workbench" -> Blocks.CRAFTING_TABLE.defaultBlockState();
            case "enchantment_table" -> Blocks.ENCHANTING_TABLE.defaultBlockState();
            case "mob_spawner" -> Blocks.SPAWNER.defaultBlockState();
            case "double_step" ->
                    Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
            case "smooth_brick" -> Blocks.STONE_BRICKS.defaultBlockState();
            case "rails" -> Blocks.RAIL.defaultBlockState();
            case "fence" -> Blocks.OAK_FENCE.defaultBlockState();
            case "nether_fence" -> Blocks.NETHER_BRICK_FENCE.defaultBlockState();
            case "wood_step" -> Blocks.OAK_SLAB.defaultBlockState();
            case "thin_glass" -> Blocks.GLASS_PANE.defaultBlockState();
            case "stained_glass_pane" -> Blocks.STAINED_GLASS_PANE.white().defaultBlockState();
            case "stone_plate" -> Blocks.STONE_PRESSURE_PLATE.defaultBlockState();
            case "wood_plate" -> Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
            case "wood_double_step" -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
            case "brick" -> Blocks.BRICKS.defaultBlockState();
            case "iron_door_block" -> Blocks.IRON_DOOR.defaultBlockState();
            case "carpet" -> Blocks.CARPET.white().defaultBlockState();
            case "carrot" -> Blocks.CARROTS.defaultBlockState();
            case "skull" -> Blocks.SKELETON_SKULL.defaultBlockState();
            case "nether_wart" -> Blocks.NETHER_WART.defaultBlockState();
            case "nether_wart_block" -> Blocks.NETHER_WART_BLOCK.defaultBlockState();
            case "nether_brick" -> Blocks.NETHER_BRICKS.defaultBlockState();
            case "red_nether_brick" -> Blocks.RED_NETHER_BRICKS.defaultBlockState();
            case "end_bricks", "ender_bricks" -> Blocks.END_STONE_BRICKS.defaultBlockState();
            case "end_stone", "ender_stone" -> Blocks.END_STONE.defaultBlockState();
            case "mcpitman" -> Blocks.CREEPER_HEAD.defaultBlockState();
            case "pg85" -> Blocks.SHROOMLIGHT.defaultBlockState();
            case "supercoder" -> Blocks.CAKE.defaultBlockState();
            case "authvin" -> Blocks.WET_SPONGE.defaultBlockState();
            case "josh" -> Blocks.BARREL.defaultBlockState();
            case "wahrheit" -> Blocks.LECTERN.defaultBlockState();
            case "lordsmellypants" -> Blocks.FLOWER_POT.defaultBlockState();
            case "frank" -> Blocks.JUKEBOX.defaultBlockState();
            default -> null;
        };
	}

	// BlockNames gives modern names, which the data tables below read as 1.12 names of other blocks.
	static String legacyBlockName(int blockId)
	{
		return switch (blockId) {
			case 31 -> "tallgrass";
			case 38 -> "red_flower";
			case 43 -> "double_stone_slab";
			case 125 -> "double_wooden_slab";
			case 181 -> "double_stone_slab2";
			default -> BlockNames.blockNameFromLegacyBlockId(blockId);
		};
	}

	static BlockState fromLegacyBlockNameOrIdWithData(String blockName, int data)
	{
		if(blockName == null || blockName.trim().isEmpty())
		{
			return null;
		}

		try
		{
			int blockId = Integer.parseInt(blockName);
			blockName = legacyBlockName(blockId);
			if(blockName == null)
			{
				return null;
			}
		} catch(NumberFormatException ignored) { /* Not a numeric ID, trying as name */ }

		try
		{
			switch(blockName)
			{
				// Support "GRASS:0" here, or it will be misinterpreted as the new grass (plant)
				case "grass":
					return Blocks.GRASS_BLOCK.defaultBlockState();

				// Legacy blocks with block data that are now their own block
				case "banner":
				case "white_banner":
                    return switch (data) {
                        default -> Blocks.BANNER.black().defaultBlockState();
                        case 1 -> Blocks.BANNER.red().defaultBlockState();
                        case 2 -> Blocks.BANNER.green().defaultBlockState();
                        case 3 -> Blocks.BANNER.brown().defaultBlockState();
                        case 4 -> Blocks.BANNER.blue().defaultBlockState();
                        case 5 -> Blocks.BANNER.purple().defaultBlockState();
                        case 6 -> Blocks.BANNER.cyan().defaultBlockState();
                        case 7 -> Blocks.BANNER.lightGray().defaultBlockState();
                        case 8 -> Blocks.BANNER.gray().defaultBlockState();
                        case 9 -> Blocks.BANNER.pink().defaultBlockState();
                        case 10 -> Blocks.BANNER.lime().defaultBlockState();
                        case 11 -> Blocks.BANNER.yellow().defaultBlockState();
                        case 12 -> Blocks.BANNER.lightBlue().defaultBlockState();
                        case 13 -> Blocks.BANNER.magenta().defaultBlockState();
                        case 14 -> Blocks.BANNER.orange().defaultBlockState();
                        case 15 -> Blocks.BANNER.white().defaultBlockState();
                    };
				case "bed":
				case "white_bed":
                    return switch (data) {
                        default -> Blocks.BED.white().defaultBlockState();
                        case 1 -> Blocks.BED.orange().defaultBlockState();
                        case 2 -> Blocks.BED.magenta().defaultBlockState();
                        case 3 -> Blocks.BED.lightBlue().defaultBlockState();
                        case 4 -> Blocks.BED.yellow().defaultBlockState();
                        case 5 -> Blocks.BED.lime().defaultBlockState();
                        case 6 -> Blocks.BED.pink().defaultBlockState();
                        case 7 -> Blocks.BED.gray().defaultBlockState();
                        case 8 -> Blocks.BED.lightGray().defaultBlockState();
                        case 9 -> Blocks.BED.cyan().defaultBlockState();
                        case 10 -> Blocks.BED.purple().defaultBlockState();
                        case 11 -> Blocks.BED.blue().defaultBlockState();
                        case 12 -> Blocks.BED.brown().defaultBlockState();
                        case 13 -> Blocks.BED.green().defaultBlockState();
                        case 14 -> Blocks.BED.red().defaultBlockState();
                        case 15 -> Blocks.BED.black().defaultBlockState();
                    };
				case "carpet":
				case "white_carpet":
                    return switch (data) {
                        default -> Blocks.CARPET.white().defaultBlockState();
                        case 1 -> Blocks.CARPET.orange().defaultBlockState();
                        case 2 -> Blocks.CARPET.magenta().defaultBlockState();
                        case 3 -> Blocks.CARPET.lightBlue().defaultBlockState();
                        case 4 -> Blocks.CARPET.yellow().defaultBlockState();
                        case 5 -> Blocks.CARPET.lime().defaultBlockState();
                        case 6 -> Blocks.CARPET.pink().defaultBlockState();
                        case 7 -> Blocks.CARPET.gray().defaultBlockState();
                        case 8 -> Blocks.CARPET.lightGray().defaultBlockState();
                        case 9 -> Blocks.CARPET.cyan().defaultBlockState();
                        case 10 -> Blocks.CARPET.purple().defaultBlockState();
                        case 11 -> Blocks.CARPET.blue().defaultBlockState();
                        case 12 -> Blocks.CARPET.brown().defaultBlockState();
                        case 13 -> Blocks.CARPET.green().defaultBlockState();
                        case 14 -> Blocks.CARPET.red().defaultBlockState();
                        case 15 -> Blocks.CARPET.black().defaultBlockState();
                    };
				case "cobblestone_wall":
				case "cobble_wall":
                    if (data == 1) {
                        return Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState();
                    } else {
                        return Blocks.COBBLESTONE_WALL.defaultBlockState();
                    }
				case "concrete":
				case "white_concrete":
                    return switch (data) {
                        default -> Blocks.CONCRETE.white().defaultBlockState();
                        case 1 -> Blocks.CONCRETE.orange().defaultBlockState();
                        case 2 -> Blocks.CONCRETE.magenta().defaultBlockState();
                        case 3 -> Blocks.CONCRETE.lightBlue().defaultBlockState();
                        case 4 -> Blocks.CONCRETE.yellow().defaultBlockState();
                        case 5 -> Blocks.CONCRETE.lime().defaultBlockState();
                        case 6 -> Blocks.CONCRETE.pink().defaultBlockState();
                        case 7 -> Blocks.CONCRETE.gray().defaultBlockState();
                        case 8 -> Blocks.CONCRETE.lightGray().defaultBlockState();
                        case 9 -> Blocks.CONCRETE.cyan().defaultBlockState();
                        case 10 -> Blocks.CONCRETE.purple().defaultBlockState();
                        case 11 -> Blocks.CONCRETE.blue().defaultBlockState();
                        case 12 -> Blocks.CONCRETE.brown().defaultBlockState();
                        case 13 -> Blocks.CONCRETE.green().defaultBlockState();
                        case 14 -> Blocks.CONCRETE.red().defaultBlockState();
                        case 15 -> Blocks.CONCRETE.black().defaultBlockState();
                    };
				case "concrete_powder":
				case "white_concrete_powder":
                    return switch (data) {
                        default -> Blocks.CONCRETE_POWDER.white().defaultBlockState();
                        case 1 -> Blocks.CONCRETE_POWDER.orange().defaultBlockState();
                        case 2 -> Blocks.CONCRETE_POWDER.magenta().defaultBlockState();
                        case 3 -> Blocks.CONCRETE_POWDER.lightBlue().defaultBlockState();
                        case 4 -> Blocks.CONCRETE_POWDER.yellow().defaultBlockState();
                        case 5 -> Blocks.CONCRETE_POWDER.lime().defaultBlockState();
                        case 6 -> Blocks.CONCRETE_POWDER.pink().defaultBlockState();
                        case 7 -> Blocks.CONCRETE_POWDER.gray().defaultBlockState();
                        case 8 -> Blocks.CONCRETE_POWDER.lightGray().defaultBlockState();
                        case 9 -> Blocks.CONCRETE_POWDER.cyan().defaultBlockState();
                        case 10 -> Blocks.CONCRETE_POWDER.purple().defaultBlockState();
                        case 11 -> Blocks.CONCRETE_POWDER.blue().defaultBlockState();
                        case 12 -> Blocks.CONCRETE_POWDER.brown().defaultBlockState();
                        case 13 -> Blocks.CONCRETE_POWDER.green().defaultBlockState();
                        case 14 -> Blocks.CONCRETE_POWDER.red().defaultBlockState();
                        case 15 -> Blocks.CONCRETE_POWDER.black().defaultBlockState();
                    };
				case "dirt":
                    return switch (data) {
                        default -> Blocks.DIRT.defaultBlockState();
                        case 1 -> Blocks.COARSE_DIRT.defaultBlockState();
                        case 2 -> Blocks.PODZOL.defaultBlockState();
                    };
				case "double_plant":
				case "sunflower":
				case "rose_bush":
				case "tall_grass":
                    // 1.12 stores no species in an upper half; SharedWorldGenRegion takes it from the lower one.
                    if (data >= 8) {
                        return Blocks.SUNFLOWER.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
                    }
                    return switch (data) {
                        default -> Blocks.SUNFLOWER.defaultBlockState();
                        case 1 -> Blocks.LILAC.defaultBlockState();
                        case 2 -> Blocks.TALL_GRASS.defaultBlockState();
                        case 3 -> Blocks.LARGE_FERN.defaultBlockState();
                        case 4 -> Blocks.ROSE_BUSH.defaultBlockState();
                        case 5 -> Blocks.PEONY.defaultBlockState();
                    };
				case "double_stone_slab":
				case "double_step":
				case "smooth_stone":
                    return switch (data) {
                        default -> Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 1, 9 -> data == 9 ? Blocks.SMOOTH_SANDSTONE.defaultBlockState()
                            : Blocks.SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 2, 10 -> Blocks.PETRIFIED_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 8 -> Blocks.SMOOTH_STONE.defaultBlockState();
                        case 15 -> Blocks.SMOOTH_QUARTZ.defaultBlockState();
                        case 11 -> Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 12 -> Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 13 -> Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 14 -> Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 3 -> Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 4 -> Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 5 -> Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 6 ->
                                Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 7 -> Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                    };
				case "double_wooden_slab":
				case "wood_double_step":
                    return switch (data) {
                        default -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 1 -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 2 -> Blocks.BIRCH_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 3 -> Blocks.JUNGLE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 4 -> Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                        case 5 -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
                    };
				case "leaves":
				case "oak_leaves":
                    return switch (data) {
                        default -> Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 1, 5, 9, 13 -> Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 2, 6, 10, 14 -> Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 3, 7, 11, 15 -> Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    };
				case "leaves2":
				case "leaves_2":
				case "acacia_leaves":
                    return switch (data) {
                        default -> Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 1, 5, 9, 13 ->
                                Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    };
				case "monster_egg":
				case "monster_eggs":
				case "infested_stone":
                    return switch (data) {
                        default -> Blocks.INFESTED_STONE.defaultBlockState();
                        case 1 -> Blocks.INFESTED_COBBLESTONE.defaultBlockState();
                        case 2 -> Blocks.INFESTED_STONE_BRICKS.defaultBlockState();
                        case 3 -> Blocks.INFESTED_MOSSY_STONE_BRICKS.defaultBlockState();
                        case 4 -> Blocks.INFESTED_CRACKED_STONE_BRICKS.defaultBlockState();
                        case 5 -> Blocks.INFESTED_CHISELED_STONE_BRICKS.defaultBlockState();
                    };
				case "planks":
				case "wood":
				case "oak_planks":
                    return switch (data) {
                        default -> Blocks.OAK_PLANKS.defaultBlockState();
                        case 1 -> Blocks.SPRUCE_PLANKS.defaultBlockState();
                        case 2 -> Blocks.BIRCH_PLANKS.defaultBlockState();
                        case 3 -> Blocks.JUNGLE_PLANKS.defaultBlockState();
                        case 4 -> Blocks.ACACIA_PLANKS.defaultBlockState();
                        case 5 -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    };
				case "prismarine":
                    return switch (data) {
                        default -> Blocks.PRISMARINE.defaultBlockState();
                        case 1 -> Blocks.PRISMARINE_BRICKS.defaultBlockState();
                        case 2 -> Blocks.DARK_PRISMARINE.defaultBlockState();
                    };
				case "purpur_slab":
					return Blocks.PURPUR_SLAB.defaultBlockState()
						.setValue(SlabBlock.TYPE, data == 0 ? SlabType.BOTTOM : data == 8 ? SlabType.TOP : SlabType.BOTTOM);
				case "purpur_double_slab":
					return Blocks.PURPUR_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
				case "red_flower":
				case "red_rose":
                    return switch (data) {
                        default -> Blocks.POPPY.defaultBlockState();
                        case 1 -> Blocks.BLUE_ORCHID.defaultBlockState();
                        case 2 -> Blocks.ALLIUM.defaultBlockState();
                        case 3 -> Blocks.AZURE_BLUET.defaultBlockState();
                        case 4 -> Blocks.RED_TULIP.defaultBlockState();
                        case 5 -> Blocks.ORANGE_TULIP.defaultBlockState();
                        case 6 -> Blocks.WHITE_TULIP.defaultBlockState();
                        case 7 -> Blocks.PINK_TULIP.defaultBlockState();
                        case 8 -> Blocks.OXEYE_DAISY.defaultBlockState();
                    };
				case "red_sandstone":
                    return switch (data) {
                        default -> Blocks.RED_SANDSTONE.defaultBlockState();
                        case 1 -> Blocks.CHISELED_RED_SANDSTONE.defaultBlockState();
                        case 2 -> Blocks.CUT_RED_SANDSTONE.defaultBlockState();
                    };
				case "red_sandstone_slab":
				case "stone_slab2":
                    if (data == 8) {
                        return Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                    } else {
                        return Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                    }
				case "double_red_sandstone_slab":
				case "double_stone_slab2":
					return data == 8 ? Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState()
						: Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
				case "sand":
                    if (data == 1) {
                        return Blocks.RED_SAND.defaultBlockState();
                    } else {
                        return Blocks.SAND.defaultBlockState();
                    }
				case "sandstone":
                    return switch (data) {
                        default -> Blocks.SANDSTONE.defaultBlockState();
                        case 1 -> Blocks.CHISELED_SANDSTONE.defaultBlockState();
                        case 2 -> Blocks.CUT_SANDSTONE.defaultBlockState();
                    };
				case "sapling":
				case "oak_sapling":
                    // Bit 8 is the growth stage.
                    return switch (data & 7) {
                        default -> Blocks.OAK_SAPLING.defaultBlockState();
                        case 1 -> Blocks.SPRUCE_SAPLING.defaultBlockState();
                        case 2 -> Blocks.BIRCH_SAPLING.defaultBlockState();
                        case 3 -> Blocks.JUNGLE_SAPLING.defaultBlockState();
                        case 4 -> Blocks.ACACIA_SAPLING.defaultBlockState();
                        case 5 -> Blocks.DARK_OAK_SAPLING.defaultBlockState();
                    };
				case "skull":
				case "skeleton_skull":
					return Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, data);
				case "sponge":
                    if (data == 1) {
                        return Blocks.WET_SPONGE.defaultBlockState();
                    }
                    return Blocks.SPONGE.defaultBlockState();
				case "stained_glass":
				case "white_stained_glass":
                    return switch (data) {
                        default -> Blocks.STAINED_GLASS.white().defaultBlockState();
                        case 1 -> Blocks.STAINED_GLASS.orange().defaultBlockState();
                        case 2 -> Blocks.STAINED_GLASS.magenta().defaultBlockState();
                        case 3 -> Blocks.STAINED_GLASS.lightBlue().defaultBlockState();
                        case 4 -> Blocks.STAINED_GLASS.yellow().defaultBlockState();
                        case 5 -> Blocks.STAINED_GLASS.lime().defaultBlockState();
                        case 6 -> Blocks.STAINED_GLASS.pink().defaultBlockState();
                        case 7 -> Blocks.STAINED_GLASS.gray().defaultBlockState();
                        case 8 -> Blocks.STAINED_GLASS.lightGray().defaultBlockState();
                        case 9 -> Blocks.STAINED_GLASS.cyan().defaultBlockState();
                        case 10 -> Blocks.STAINED_GLASS.purple().defaultBlockState();
                        case 11 -> Blocks.STAINED_GLASS.blue().defaultBlockState();
                        case 12 -> Blocks.STAINED_GLASS.brown().defaultBlockState();
                        case 13 -> Blocks.STAINED_GLASS.green().defaultBlockState();
                        case 14 -> Blocks.STAINED_GLASS.red().defaultBlockState();
                        case 15 -> Blocks.STAINED_GLASS.black().defaultBlockState();
                    };
				case "stained_glass_pane":
				case "white_stained_glass_pane":
                    return switch (data) {
                        default -> Blocks.STAINED_GLASS_PANE.white().defaultBlockState();
                        case 1 -> Blocks.STAINED_GLASS_PANE.orange().defaultBlockState();
                        case 2 -> Blocks.STAINED_GLASS_PANE.magenta().defaultBlockState();
                        case 3 -> Blocks.STAINED_GLASS_PANE.lightBlue().defaultBlockState();
                        case 4 -> Blocks.STAINED_GLASS_PANE.yellow().defaultBlockState();
                        case 5 -> Blocks.STAINED_GLASS_PANE.lime().defaultBlockState();
                        case 6 -> Blocks.STAINED_GLASS_PANE.pink().defaultBlockState();
                        case 7 -> Blocks.STAINED_GLASS_PANE.gray().defaultBlockState();
                        case 8 -> Blocks.STAINED_GLASS_PANE.lightGray().defaultBlockState();
                        case 9 -> Blocks.STAINED_GLASS_PANE.cyan().defaultBlockState();
                        case 10 -> Blocks.STAINED_GLASS_PANE.purple().defaultBlockState();
                        case 11 -> Blocks.STAINED_GLASS_PANE.blue().defaultBlockState();
                        case 12 -> Blocks.STAINED_GLASS_PANE.brown().defaultBlockState();
                        case 13 -> Blocks.STAINED_GLASS_PANE.green().defaultBlockState();
                        case 14 -> Blocks.STAINED_GLASS_PANE.red().defaultBlockState();
                        case 15 -> Blocks.STAINED_GLASS_PANE.black().defaultBlockState();
                    };
				case "stained_hardened_clay":
				case "stained_clay":
				case "white_terracotta":
                    return switch (data) {
                        default -> Blocks.DYED_TERRACOTTA.white().defaultBlockState();
                        case 1 -> Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
                        case 2 -> Blocks.DYED_TERRACOTTA.magenta().defaultBlockState();
                        case 3 -> Blocks.DYED_TERRACOTTA.lightBlue().defaultBlockState();
                        case 4 -> Blocks.DYED_TERRACOTTA.yellow().defaultBlockState();
                        case 5 -> Blocks.DYED_TERRACOTTA.lime().defaultBlockState();
                        case 6 -> Blocks.DYED_TERRACOTTA.pink().defaultBlockState();
                        case 7 -> Blocks.DYED_TERRACOTTA.gray().defaultBlockState();
                        case 8 -> Blocks.DYED_TERRACOTTA.lightGray().defaultBlockState();
                        case 9 -> Blocks.DYED_TERRACOTTA.cyan().defaultBlockState();
                        case 10 -> Blocks.DYED_TERRACOTTA.purple().defaultBlockState();
                        case 11 -> Blocks.DYED_TERRACOTTA.blue().defaultBlockState();
                        case 12 -> Blocks.DYED_TERRACOTTA.brown().defaultBlockState();
                        case 13 -> Blocks.DYED_TERRACOTTA.green().defaultBlockState();
                        case 14 -> Blocks.DYED_TERRACOTTA.red().defaultBlockState();
                        case 15 -> Blocks.DYED_TERRACOTTA.black().defaultBlockState();
                    };
				case "stone":
                    return switch (data) {
                        default -> Blocks.STONE.defaultBlockState();
                        case 1 -> Blocks.GRANITE.defaultBlockState();
                        case 2 -> Blocks.POLISHED_GRANITE.defaultBlockState();
                        case 3 -> Blocks.DIORITE.defaultBlockState();
                        case 4 -> Blocks.POLISHED_DIORITE.defaultBlockState();
                        case 5 -> Blocks.ANDESITE.defaultBlockState();
                        case 6 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
                    };
				case "stone_slab":
				case "step":
                    return switch (data) {
                        default ->
                                Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 1 -> Blocks.SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 2 -> Blocks.PETRIFIED_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 3 -> Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 4 -> Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 5 -> Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 6 ->
                                Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 7 -> Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 8 -> Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 9 -> Blocks.SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 10 -> Blocks.PETRIFIED_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 11 -> Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 12 -> Blocks.BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 13 -> Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 14 -> Blocks.NETHER_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 15 -> Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                    };
				case "stonebrick":
				case "stone_bricks":
				case "smooth_brick":
                    return switch (data) {
                        default -> Blocks.STONE_BRICKS.defaultBlockState();
                        case 1 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                        case 2 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                        case 3 -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                    };
				case "tallgrass":
				case "long_grass":
                    return switch (data) {
                        case 1 -> Blocks.SHORT_GRASS.defaultBlockState();
                        case 2 -> Blocks.FERN.defaultBlockState();
                        default -> Blocks.DEAD_BUSH.defaultBlockState();
                    };
				case "wooden_slab":
				case "wood_step":
				case "oak_slab":
                    return switch (data) {
                        default -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 1 -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 2 -> Blocks.BIRCH_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 3 -> Blocks.JUNGLE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 4 -> Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 5 -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                        case 8 -> Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 9 -> Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 10 -> Blocks.BIRCH_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 11 -> Blocks.JUNGLE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 12 -> Blocks.ACACIA_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                        case 13 -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                    };
				case "wool":
				case "white_wool":
                    return switch (data) {
                        default -> Blocks.WOOL.white().defaultBlockState();
                        case 1 -> Blocks.WOOL.orange().defaultBlockState();
                        case 2 -> Blocks.WOOL.magenta().defaultBlockState();
                        case 3 -> Blocks.WOOL.lightBlue().defaultBlockState();
                        case 4 -> Blocks.WOOL.yellow().defaultBlockState();
                        case 5 -> Blocks.WOOL.lime().defaultBlockState();
                        case 6 -> Blocks.WOOL.pink().defaultBlockState();
                        case 7 -> Blocks.WOOL.gray().defaultBlockState();
                        case 8 -> Blocks.WOOL.lightGray().defaultBlockState();
                        case 9 -> Blocks.WOOL.cyan().defaultBlockState();
                        case 10 -> Blocks.WOOL.purple().defaultBlockState();
                        case 11 -> Blocks.WOOL.blue().defaultBlockState();
                        case 12 -> Blocks.WOOL.brown().defaultBlockState();
                        case 13 -> Blocks.WOOL.green().defaultBlockState();
                        case 14 -> Blocks.WOOL.red().defaultBlockState();
                        case 15 -> Blocks.WOOL.black().defaultBlockState();
                    };

				// Blocks with data
				case "fire":
					return Blocks.FIRE.defaultBlockState().setValue(FireBlock.AGE, data);
				case "cake":
				case "cake_block":
					return Blocks.CAKE.defaultBlockState().setValue(CakeBlock.BITES, data);
				case "stone_pressure_plate":
				case "stone_plate":
					return Blocks.STONE_PRESSURE_PLATE.defaultBlockState().setValue(PressurePlateBlock.POWERED, getBit(data, 0) == 1);
				case "wooden_pressure_plate":
				case "wood_plate":
				case "oak_pressure_plate":
					return Blocks.OAK_PRESSURE_PLATE.defaultBlockState().setValue(PressurePlateBlock.POWERED, getBit(data, 0) == 1);
				case "light_weighted_pressure_plate":
				case "gold_plate":
					return Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(WeightedPressurePlateBlock.POWER, data);
				case "heavy_weighted_pressure_plate":
				case "iron_plate":
					return Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState().setValue(WeightedPressurePlateBlock.POWER, data);
				case "snow_layer":
					return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, data);
				case "cactus":
					return Blocks.CACTUS.defaultBlockState().setValue(CactusBlock.AGE, data);
				case "reeds":
					return Blocks.SUGAR_CANE.defaultBlockState().setValue(SugarCaneBlock.AGE, data);
				case "jukebox":
					return Blocks.JUKEBOX.defaultBlockState().setValue(JukeboxBlock.HAS_RECORD, data == 1);
				case "wheat":
				case "crops":
					return Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, data);
				case "carrot":
				case "carrots":
					return Blocks.CARROTS.defaultBlockState().setValue(CarrotBlock.AGE, data);
				case "potato":
				case "potatoes":
					return Blocks.POTATOES.defaultBlockState().setValue(PotatoBlock.AGE, data);
				case "beetroot":
				case "beetroots":
					return Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, data);
				case "farmland":
				case "soil":
					return Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, data);
				case "anvil":
					return getAnvilWithData(0, data);
				case "log":
				case "oak_log":
					return getLogWithData(data);
				case "log_2":
				case "acacia_log":
					return getLog2WithData(data);
				case "quartz_block":
					return getQuartzBlockWithData(data);
				case "torch":
					return getTorchWithData(0, data);
				case "redstone_torch_off":
					return getTorchWithData(1, data);
				// 1.12's redstone_torch is the lit one.
				case "redstone_torch":
				case "redstone_torch_on":
					return getTorchWithData(2, data);
				case "rails":
					return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, getRailShape(data));
				case "powered_rail":
				case "golden_rail":
					return getRailsWithData(0, data);
				case "detector_rail":
					return getRailsWithData(1, data);
				case "activator_rail":
					return getRailsWithData(2, data);
				case "hay_block":
					return Blocks.HAY_BLOCK.defaultBlockState().setValue(HayBlock.AXIS, getPillarAxisXYZ(data));
				case "bone_block":
					return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, getAxisXYZ(data));
				case "wood_stairs":
				case "oak_stairs":
					return getStairsWithData(0, data);
				case "birch_wood_stairs":
				case "birch_stairs":
					return getStairsWithData(1, data);
				case "spruce_wood_stairs":
				case "spruce_stairs":
					return getStairsWithData(2, data);
				case "jungle_wood_stairs":
				case "jungle_stairs":
					return getStairsWithData(3, data);
				case "cobblestone_stairs":
				case "stone_stairs":
					return getStairsWithData(4, data);
				case "brick_stairs":
					return getStairsWithData(5, data);
				case "nether_brick_stairs":
					return getStairsWithData(7, data);
				case "sandstone_stairs":
					return getStairsWithData(8, data);
				case "quartz_stairs":
					return getStairsWithData(9, data);
				case "acacia_stairs":
					return getStairsWithData(10, data);
				case "dark_oak_stairs":
					return getStairsWithData(11, data);
				case "red_sandstone_stairs":
					return getStairsWithData(12, data);
				case "purpur_stairs":
					return getStairsWithData(13, data);
				case "stone_brick_stairs":
				case "smooth_stairs":
					return getStairsWithData(14, data);
				case "lever":
					return getLeverOrButtonWithData(0, data);
				case "stone_button":
					return getLeverOrButtonWithData(1, data);
				case "wood_button":
				case "wooden_button":
				case "oak_button":
					return getLeverOrButtonWithData(2, data);
				case "wooden_door":
				case "oak_door":
					return getDoorWithData(0, data);
				case "iron_door_block":
				case "iron_door":
					return getDoorWithData(1, data);
				case "spruce_door":
					return getDoorWithData(2, data);
				case "birch_door":
					return getDoorWithData(3, data);
				case "jungle_door":
					return getDoorWithData(4, data);
				case "acacia_door":
					return getDoorWithData(5, data);
				case "dark_oak_door":
					return getDoorWithData(6, data);
				case "oak_sign":
				case "sign_post":
				case "sign":
					return getSignPostWithData(data);
				case "standing_banner":
					return Blocks.BANNER.red().defaultBlockState().setValue(BannerBlock.ROTATION, data);
				case "wall_banner":
					return Blocks.WALL_BANNER.white().defaultBlockState().setValue(WallBannerBlock.FACING, getFacingNorthSouthWestEast(data));
				case "end_rod":
					return Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, getFacingDownUpNorthSouthWestEast(data));
				case "daylight_detector":
					return Blocks.DAYLIGHT_DETECTOR.defaultBlockState().setValue(DaylightDetectorBlock.POWER, data);
				case "command":
				case "command_block":
					return getCommandBlockWithData(0);
				case "command_repeating":
				case "repeating_command_block":
					return getCommandBlockWithData(1);
				case "command_chain":
				case "chain_command_block":
					return getCommandBlockWithData(2);
				case "white_shulker_box":
					return getShulkerBoxWithData(0, data);
				case "orange_shulker_box":
					return getShulkerBoxWithData(1, data);
				case "magenta_shulker_box":
					return getShulkerBoxWithData(2, data);
				case "light_blue_shulker_box":
					return getShulkerBoxWithData(3, data);
				case "yellow_shulker_box":
					return getShulkerBoxWithData(4, data);
				case "lime_shulker_box":
					return getShulkerBoxWithData(5, data);
				case "pink_shulker_box":
					return getShulkerBoxWithData(6, data);
				case "gray_shulker_box":
					return getShulkerBoxWithData(7, data);
				case "light_gray_shulker_box":
				case "silver_shulker_box":
					return getShulkerBoxWithData(8, data);
				case "cyan_shulker_box":
					return getShulkerBoxWithData(9, data);
				case "purple_shulker_box":
					return getShulkerBoxWithData(10, data);
				case "blue_shulker_box":
					return getShulkerBoxWithData(11, data);
				case "brown_shulker_box":
					return getShulkerBoxWithData(12, data);
				case "green_shulker_box":
					return getShulkerBoxWithData(13, data);
				case "red_shulker_box":
					return getShulkerBoxWithData(14, data);
				case "black_shulker_box":
					return getShulkerBoxWithData(15, data);
				case "shulker_box":
					return  getShulkerBoxWithData(16, data);
				case "ladder":
					return getLadderChestOrFurnaceWithData(0, data);
				case "chest":
					return getLadderChestOrFurnaceWithData(1, data);
				case "ender_chest":
					return getLadderChestOrFurnaceWithData(2, data);
				case "trapped_chest":
					return getLadderChestOrFurnaceWithData(3, data);
				case "furnace":
					return getLadderChestOrFurnaceWithData(4, data);
				case "burning_furnace":
					return getLadderChestOrFurnaceWithData(5, data);
				case "wall_sign":
				case "oak_wall_sign":
					return getWallSignWithData(data);
				case "observer":
					return getObserverWithData(data);
				case "dispenser":
					return getDispenserHopperDropperWithData(0, data);
				case "dropper":
					return getDispenserHopperDropperWithData(1, data);
				case "hopper":
					return getDispenserHopperDropperWithData(2, data);
				case "pumpkin_stem":
					return Blocks.PUMPKIN_STEM.defaultBlockState().setValue(StemBlock.AGE, data);
				case "melon_stem":
					return Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, data);
				case "carved_pumpkin":
				case "pumpkin":
					return getJackOLanternOrPumpkinWithData(0, data);
				case "jack_o_lantern":
				case "lit_pumpkin":
					return getJackOLanternOrPumpkinWithData(1, data);
				case "diode_block_off":
				case "repeater":
				case "unpowered_repeater":
					return getRepeaterWithData(0, data);
				case "diode_block_on":
				case "powered_repeater":
					return getRepeaterWithData(1, data);
				case "redstone":
				case "redstone_wire":
					return Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, data);
				case "redstone_comparator_off":
				case "comparator":
					return getComparatorWithData(0, data);
				case "redstone_comparator_on":
					return getComparatorWithData(1, data);
				case "bed_block":
					return getBedBlockWithData(data);
				case "trap_door":
				case "trapdoor":
				case "oak_trapdoor":
					return getTrapDoorBlockWithData(0, data);
				case "iron_trapdoor":
					return getTrapDoorBlockWithData(1, data);
				case "piston_base":
				case "piston":
					return getPistonWithData(0, data);
				case "piston_sticky_base":
				case "sticky_piston":
					return getPistonWithData(1, data);
				case "piston_extension":
				case "piston_head":
					return getPistonHeadWithData(data);
				case "huge_mushroom_1":
				case "brown_mushroom_block":
					return getHugeMushroomWithData(0, data);
				case "huge_mushroom_2":
				case "red_mushroom_block":
					return getHugeMushroomWithData(1, data);
				case "vine":
					return getVineWithData(data);
				case "fence_gate":
				case "oak_fence_gate":
					return getFenceGateWithData(0, data);
				case "spruce_fence_gate":
					return getFenceGateWithData(1, data);
				case "birch_fence_gate":
					return getFenceGateWithData(2, data);
				case "jungle_fence_gate":
					return getFenceGateWithData(3, data);
				case "dark_oak_fence_gate":
					return getFenceGateWithData(4, data);
				case "acacia_fence_gate":
					return getFenceGateWithData(5, data);
				case "cocoa":
					return getCocoaWithData(data);
				// What about trip-wire (the wire itself)?
				case "tripwire_hook":
					return getTripWireHookWithData(data);
				case "tripwire":
					return getTripWireWithData(data);
				case "purpur_pillar":
					return Blocks.PURPUR_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, getPillarAxisXYZ(data));
				case "nether_wart":
					return Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, data);
				case "brewing_stand":
					return Blocks.BREWING_STAND.defaultBlockState()
						.setValue(BrewingStandBlock.HAS_BOTTLE[0], getBit(data, 0) == 1)
						.setValue(BrewingStandBlock.HAS_BOTTLE[1], getBit(data, 1) == 1)
						.setValue(BrewingStandBlock.HAS_BOTTLE[2], getBit(data, 2) == 1)
					;
				case "cauldron":
                case "water_cauldron":
					return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, data);
                case "powder_snow_cauldron":
                    return Blocks.POWDER_SNOW_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, data);
				case "portal":
					return Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, getAxisXZ(data));
				case "end_portal_frame":
				case "ender_portal_frame":
					return getEndPortalFrameWithData(data);
				case "structure_block":
					return getStructureBlockWithData(data);
				case "black_glazed_terracotta":
					return getGlazedTerracottaWithData(0, data);
				case "blue_glazed_terracotta":
					return getGlazedTerracottaWithData(1, data);
				case "brown_glazed_terracotta":
					return getGlazedTerracottaWithData(2, data);
				case "cyan_glazed_terracotta":
					return getGlazedTerracottaWithData(3, data);
				case "gray_glazed_terracotta":
					return getGlazedTerracottaWithData(4, data);
				case "green_glazed_terracotta":
					return getGlazedTerracottaWithData(5, data);
				case "light_blue_glazed_terracotta":
					return getGlazedTerracottaWithData(6, data);
				case "lime_glazed_terracotta":
					return getGlazedTerracottaWithData(7, data);
				case "magenta_glazed_terracotta":
					return getGlazedTerracottaWithData(8, data);
				case "orange_glazed_terracotta":
					return getGlazedTerracottaWithData(9, data);
				case "pink_glazed_terracotta":
					return getGlazedTerracottaWithData(10, data);
				case "purple_glazed_terracotta":
					return getGlazedTerracottaWithData(11, data);
				case "red_glazed_terracotta":
					return getGlazedTerracottaWithData(12, data);
				case "silver_glazed_terracotta":
					return getGlazedTerracottaWithData(13, data);
				case "white_glazed_terracotta":
					return getGlazedTerracottaWithData(14, data);
				case "yellow_glazed_terracotta":
					return getGlazedTerracottaWithData(15, data);
				case "snow":
                    if (data == 0) {
                        return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1);
                    }
                    return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, data);
                default:
					return null;
			}
		} catch(IllegalArgumentException ex) {
			OTGLog.error(LogCategory.CONFIGS,
				"Could not parse block with data, illegal data: {}:{}. Exception: {}", blockName, data, ex.getMessage());
		}
		return null;
	}

	//

	private static BlockState getAnvilWithData(int material, int data)
	{
		Direction orientation = getBit(data, 0) == 0 ? Direction.NORTH : Direction.WEST;
		switch(material)
		{
			case 0:
				// Damage is data >> 2: 0 regular, 1 slightly damaged, 2 very damaged.
				switch (data >> 2)
				{
					case 1: return Blocks.CHIPPED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, orientation);
					case 2: return Blocks.DAMAGED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, orientation);
					default: return Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, orientation);
				}
			case 1:
				return Blocks.CHIPPED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, orientation);
			case 2:
				return Blocks.DAMAGED_ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, orientation);
			default:
				return null;
		}
	}

	private static BlockState getLogWithData(int data)
	{
		int material = getBits(data, 0, 2);
		int orientation = getBits(data, 2, 2);
		Direction.Axis axisDirection = orientation == 0 ? Direction.Axis.Y : orientation == 1 ? Direction.Axis.X : orientation == 2 ? Direction.Axis.Z : Direction.Axis.Y;
		boolean bark = orientation == 3;
        return switch (material) {
            case 0 -> {
                if (bark) yield Blocks.OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            case 1 -> {
                if (bark) yield Blocks.SPRUCE_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            case 2 -> {
                if (bark) yield Blocks.BIRCH_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.BIRCH_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            case 3 -> {
                if (bark) yield Blocks.JUNGLE_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.JUNGLE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            default -> Blocks.OAK_LOG.defaultBlockState();
        };
	}

	private static BlockState getLog2WithData(int data)
	{
		int material = getBits(data, 0, 2);
		int orientation = getBits(data, 2, 2);
		Direction.Axis axisDirection = orientation == 0 ? Direction.Axis.Y : orientation == 1 ? Direction.Axis.X : orientation == 2 ? Direction.Axis.Z : Direction.Axis.Y;
		boolean bark = orientation == 3;
        return switch (material) {
            case 0 -> {
                if (bark) yield Blocks.ACACIA_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.ACACIA_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            case 1 -> {
                if (bark)
                    yield Blocks.DARK_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
                yield Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axisDirection);
            }
            default -> Blocks.ACACIA_LOG.defaultBlockState();
        };
	}

	private static BlockState getQuartzBlockWithData(int data)
	{
        return switch (data) {
            default -> Blocks.QUARTZ_BLOCK.defaultBlockState();
            case 1 -> Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
            case 2 -> Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            case 3 -> Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            case 4 -> Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        };
	}

	private static BlockState getTorchWithData(int material, int data)
	{
        return switch (material) {
            case 0 -> switch (data) {
                default -> Blocks.TORCH.defaultBlockState();
                case 1 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST);
                case 2 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST);
                case 3 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH);
                case 4 -> Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH);
            };
            case 1 -> switch (data) {
                default -> Blocks.REDSTONE_TORCH.defaultBlockState();
                case 1 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, false)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST);
                case 2 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, false)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.WEST);
                case 3 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, false)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.SOUTH);
                case 4 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, false)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.NORTH);
            };
            case 2 -> switch (data) {
                default -> Blocks.REDSTONE_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, true);
                case 1 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, true)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST);
                case 2 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, true)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.WEST);
                case 3 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, true)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.SOUTH);
                case 4 -> Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.LIT, true)
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.NORTH);
            };
            default -> null;
        };
	}

	private static BlockState getRailsWithData(int material, int data)
	{
		int shape = getBits(data, 0, 3);
		int active = getBit(data, 3);
        return switch (material) {
            case 0 -> Blocks.POWERED_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, getRailShape(shape))
                            .setValue(PoweredRailBlock.POWERED, active == 1);
            case 1 -> Blocks.DETECTOR_RAIL.defaultBlockState().setValue(DetectorRailBlock.SHAPE, getRailShape(shape))
                            .setValue(DetectorRailBlock.POWERED, active == 1);
            case 2 -> Blocks.ACTIVATOR_RAIL.defaultBlockState().setValue(PoweredRailBlock.SHAPE, getRailShape(shape))
                            .setValue(PoweredRailBlock.POWERED, active == 1);
            default -> null;
        };
	}

	private static BlockState getStairsWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		int half = getBit(data, 2);
		BlockState output;
        output = switch (material) {
            default -> Blocks.OAK_STAIRS.defaultBlockState();
            case 1 -> Blocks.BIRCH_STAIRS.defaultBlockState();
            case 2 -> Blocks.SPRUCE_STAIRS.defaultBlockState();
            case 3 -> Blocks.JUNGLE_STAIRS.defaultBlockState();
            case 4 -> Blocks.COBBLESTONE_STAIRS.defaultBlockState();
            case 5 -> Blocks.BRICK_STAIRS.defaultBlockState();
            case 6 -> Blocks.STONE_STAIRS.defaultBlockState();
            case 7 -> Blocks.NETHER_BRICK_STAIRS.defaultBlockState();
            case 8 -> Blocks.SANDSTONE_STAIRS.defaultBlockState();
            case 9 -> Blocks.QUARTZ_STAIRS.defaultBlockState();
            case 10 -> Blocks.ACACIA_STAIRS.defaultBlockState();
            case 11 -> Blocks.DARK_OAK_STAIRS.defaultBlockState();
            case 12 -> Blocks.RED_SANDSTONE_STAIRS.defaultBlockState();
            case 13 -> Blocks.PURPUR_STAIRS.defaultBlockState();
            case 14 -> Blocks.STONE_BRICK_STAIRS.defaultBlockState();
        };
		return output
			.setValue(StairBlock.FACING, getFacingEastWestSouthNorth(facing))
			.setValue(StairBlock.HALF, half == 0 ? Half.BOTTOM : Half.TOP);
	}

	private static BlockState getLeverOrButtonWithData(int material, int data)
	{
		int facing = getBits(data, 0, 3);
		int powered = getBit(data, 3);
		AttachFace face =
                facing == 0 || facing == 7 ? AttachFace.CEILING
                : facing == 1 || facing == 2 || facing == 3 || facing == 4 ? AttachFace.WALL
                        : AttachFace.FLOOR;

        return switch (material) {
            case 0 -> Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, face)
                    .setValue(LeverBlock.FACING, getFacingLever(facing)).setValue(LeverBlock.POWERED, powered == 1);
            case 1 -> Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, face)
                    .setValue(ButtonBlock.FACING, getFacingButton(facing)).setValue(ButtonBlock.POWERED, powered == 1);
            case 2 -> Blocks.OAK_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, face)
                    .setValue(ButtonBlock.FACING, getFacingButton(facing)).setValue(ButtonBlock.POWERED, powered == 1);
            default -> null;
        };
	}

	private static BlockState getDoorWithData(int material, int data)
	{
		// 0x8 Half
		// Top half of door:
		// 0x1 Hinge side
		// 0x2 powered
		// Bottom half of door:
		// 0x1 0x2 facing
		// 0x4 closed/open
		int half = getBit(data, 3);
		int hinge = getBit(data, 0);
		int powered = getBit(data, 1);
		int facing = getBits(data, 0, 2);
		int open = getBit(data, 2);
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.OAK_DOOR.defaultBlockState();
				break;
			case 1:
				blockState = Blocks.IRON_DOOR.defaultBlockState();
				break;
			case 2:
				blockState = Blocks.SPRUCE_DOOR.defaultBlockState();
				break;
			case 3:
				blockState = Blocks.BIRCH_DOOR.defaultBlockState();
				break;
			case 4:
				blockState = Blocks.JUNGLE_DOOR.defaultBlockState();
				break;
			case 5:
				blockState = Blocks.ACACIA_DOOR.defaultBlockState();
				break;
			case 6:
				blockState = Blocks.DARK_OAK_DOOR.defaultBlockState();
				break;
			default:
				return null;
		}
		return half == 0 ?
			blockState
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.FACING, getFacingEastSouthWestNorth(facing))
			.setValue(DoorBlock.OPEN, open == 1)
			: blockState
			.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
			.setValue(DoorBlock.HINGE, hinge == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT)
			.setValue(DoorBlock.POWERED, powered == 1)
		;
	}

	private static BlockState getSignPostWithData(int data)
	{
		int rotation = getBits(data, 0, 4);
		return Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation);
	}

	private static BlockState getWallSignWithData(int data)
	{
		int facing = getBits(data, 0, 3);
		return Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, getFacingNorthSouthWestEast(facing));
	}

	private static BlockState getCommandBlockWithData(int material)
	{
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.COMMAND_BLOCK.defaultBlockState();
				break;
			case 1:
				blockState = Blocks.REPEATING_COMMAND_BLOCK.defaultBlockState();
				break;
			case 2:
				blockState = Blocks.CHAIN_COMMAND_BLOCK.defaultBlockState();
				break;
			default:
				return null;
		}
		return blockState;
	}

	private static BlockState getShulkerBoxWithData(int material, int data)
	{
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.DYED_SHULKER_BOX.white().defaultBlockState();
				break;
			case 1:
				blockState = Blocks.DYED_SHULKER_BOX.orange().defaultBlockState();
				break;
			case 2:
				blockState = Blocks.DYED_SHULKER_BOX.magenta().defaultBlockState();
				break;
			case 3:
				blockState = Blocks.DYED_SHULKER_BOX.lightBlue().defaultBlockState();
				break;
			case 4:
				blockState = Blocks.DYED_SHULKER_BOX.yellow().defaultBlockState();
				break;
			case 5:
				blockState = Blocks.DYED_SHULKER_BOX.lime().defaultBlockState();
				break;
			case 6:
				blockState = Blocks.DYED_SHULKER_BOX.pink().defaultBlockState();
				break;
			case 7:
				blockState = Blocks.DYED_SHULKER_BOX.gray().defaultBlockState();
				break;
			case 8:
				blockState = Blocks.DYED_SHULKER_BOX.lightGray().defaultBlockState();
				break;
			case 9:
				blockState = Blocks.DYED_SHULKER_BOX.cyan().defaultBlockState();
				break;
			case 10:
				blockState = Blocks.DYED_SHULKER_BOX.purple().defaultBlockState();
				break;
			case 11:
				blockState = Blocks.DYED_SHULKER_BOX.blue().defaultBlockState();
				break;
			case 12:
				blockState = Blocks.DYED_SHULKER_BOX.brown().defaultBlockState();
				break;
			case 13:
				blockState = Blocks.DYED_SHULKER_BOX.green().defaultBlockState();
				break;
			case 14:
				blockState = Blocks.DYED_SHULKER_BOX.red().defaultBlockState();
				break;
			case 15:
				blockState = Blocks.DYED_SHULKER_BOX.black().defaultBlockState();
				break;
			case 16:
				blockState = Blocks.SHULKER_BOX.defaultBlockState();
				break;
			default:
				return null;
		}
		return blockState.setValue(ShulkerBoxBlock.FACING, getFacingDownEastNorthSouthUpWest(data));
	}

	private static BlockState getLadderChestOrFurnaceWithData(int material, int data)
	{
		int facing = getBits(data, 0, 3);
        return switch (material) {
            case 0 -> Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, getFacingNorthSouthWestEast(facing));
            case 1 -> Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, getFacingNorthSouthWestEast(facing));
            case 2 -> Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING, getFacingNorthSouthWestEast(facing));
            case 3 -> Blocks.TRAPPED_CHEST.defaultBlockState().setValue(TrappedChestBlock.FACING, getFacingNorthSouthWestEast(facing));
            case 4 -> Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, getFacingNorthSouthWestEast(facing))
                    .setValue(FurnaceBlock.LIT, false);
            case 5 -> Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, getFacingNorthSouthWestEast(facing))
                    .setValue(FurnaceBlock.LIT, true);
            default -> null;
        };
	}

	private static BlockState getDispenserHopperDropperWithData(int material, int data)
	{
		int facing = getBits(data, 0, 3);
		int active = getBit(data, 3);
        return switch (material) {
            case 0 -> Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, getFacingDownUpNorthSouthWestEast(facing))
                    .setValue(DispenserBlock.TRIGGERED, active == 1);
            case 1 -> Blocks.DROPPER.defaultBlockState().setValue(DropperBlock.FACING, getFacingDownUpNorthSouthWestEast(facing))
                    .setValue(DropperBlock.TRIGGERED, active == 1);
            case 2 -> Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, getFacingDownUpNorthSouthWestEast(facing))
                    .setValue(HopperBlock.ENABLED, active == 1);
            default -> null;
        };
	}

	private static BlockState getJackOLanternOrPumpkinWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
        return switch (material) {
            case 0 -> Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, getFacingSouthWestNorthEast(facing));
            case 1 -> Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, getFacingSouthWestNorthEast(facing));
            default -> null;
        };
	}

	private static BlockState getObserverWithData(int data)
	{
		int facing = getBits(data, 0, 3);
		int powered = getBit(data, 3);
		return Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, getFacingDownUpNorthSouthWestEast(facing)).setValue(ObserverBlock.POWERED, powered == 1);
	}

	private static BlockState getRepeaterWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		int delay = getBits(data, 2, 2) + 1;
		BlockState blockState = switch (material) {
            default -> Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.POWERED, false);
            case 1 -> Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.POWERED, true);
        };
		return blockState
			.setValue(RepeaterBlock.DELAY, delay)
			.setValue(RepeaterBlock.FACING, getFacingSouthWestNorthEast(facing))
		;
	}

	private static BlockState getComparatorWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		int mode = getBit(data, 2);
		int powered = material == 1 ? 1 : getBit(data, 3);
		return Blocks.COMPARATOR.defaultBlockState()
			.setValue(ComparatorBlock.FACING, getFacingSouthWestNorthEast(facing))
			.setValue(ComparatorBlock.MODE, mode == 0 ?	ComparatorMode.COMPARE : ComparatorMode.SUBTRACT)
			.setValue(ComparatorBlock.POWERED, powered == 1)
		;
	}

	private static BlockState getBedBlockWithData(int data)
	{
		int facing = getBits(data, 0, 2);
		int occupied = getBit(data, 2);
		int part = getBit(data, 3);
		return Blocks.BED.red().defaultBlockState()
			.setValue(BedBlock.FACING, getFacingSouthWestNorthEast(facing))
			.setValue(BedBlock.OCCUPIED, occupied == 1)
			.setValue(BedBlock.PART, part == 0 ? BedPart.FOOT : BedPart.HEAD)
		;
	}

	private static BlockState getTrapDoorBlockWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		int open = getBit(data, 2);
		int half = getBit(data, 3);
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.OAK_TRAPDOOR.defaultBlockState();
				break;
			case 1:
				blockState = Blocks.IRON_TRAPDOOR.defaultBlockState();
				break;
			default:
				return null;
		}
		return blockState
			.setValue(TrapDoorBlock.FACING, getFacingSouthNorthEastWest(facing))
			.setValue(TrapDoorBlock.HALF, half == 0 ? Half.BOTTOM : Half.TOP)
			.setValue(TrapDoorBlock.OPEN, open == 1)
		;
	}

	private static BlockState getPistonWithData(int material, int data)
	{
		int facing = getBits(data, 0, 3);
		int extended = getBit(data, 3);
        return switch (material) {
            case 0 -> Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.EXTENDED, extended == 1)
                    .setValue(PistonBaseBlock.FACING, getFacingDownUpNorthSouthWestEast(facing));
            case 1 -> Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.EXTENDED, extended == 1)
                    .setValue(PistonBaseBlock.FACING, getFacingDownUpNorthSouthWestEast(facing));
            default -> null;
        };
	}

	private static BlockState getPistonHeadWithData(int data)
	{
		int facing = getBits(data, 0, 3);
		int type = getBit(data, 3);
		return Blocks.PISTON_HEAD.defaultBlockState()
			.setValue(PistonHeadBlock.FACING, getFacingDownUpNorthSouthWestEast(facing))
			.setValue(PistonHeadBlock.TYPE, type == 0 ? PistonType.DEFAULT : PistonType.STICKY)
		;
	}

	private static BlockState getHugeMushroomWithData(int material, int data)
	{
		boolean down = data == 14 || data == 15;
		boolean up = data == 1 || data == 2 || data == 3 || data == 4 || data == 5 || data == 6 || data == 7 || data == 8 || data == 9 || data == 14 || data == 15;
		boolean north = data == 1 || data == 2 || data == 3 || data == 10 || data == 14 || data == 15;
		boolean east = data == 3 || data == 6 || data == 9 || data == 10 || data == 14 || data == 15;
		boolean south = data == 7 || data == 8 || data == 9 || data == 10 || data == 14 || data == 15;
		boolean west = data == 1 || data == 4 || data == 7 || data == 10 || data == 14 || data == 15;
		BlockState blockState;
		if(data == 10 || data == 15)
		{
			blockState = Blocks.MUSHROOM_STEM.defaultBlockState();
		} else {
			switch(material)
			{
				case 0:
					blockState = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
					break;
				case 1:
					blockState = Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
					break;
				default:
					return null;
			}
		}
		return blockState
			.setValue(HugeMushroomBlock.DOWN, down)
			.setValue(HugeMushroomBlock.UP, up)
			.setValue(HugeMushroomBlock.NORTH, north)
			.setValue(HugeMushroomBlock.EAST, east)
			.setValue(HugeMushroomBlock.SOUTH, south)
			.setValue(HugeMushroomBlock.WEST, west)
		;
	}

	private static BlockState getVineWithData(int data)
	{
		int south = getBit(data, 0);
		int west = getBit(data, 1);
		int north = getBit(data, 2);
		int east = getBit(data, 3);
		int up = data == 0 ? 1 : 0; // Up was not stored in data for 1.12.2 (only rotation), fix via otg update.
		return Blocks.VINE.defaultBlockState()
			.setValue(VineBlock.EAST, east == 1)
			.setValue(VineBlock.NORTH, north == 1)
			.setValue(VineBlock.SOUTH, south == 1)
			.setValue(VineBlock.WEST, west == 1)
			.setValue(VineBlock.UP, up == 1)
		;
	}

	private static BlockState getFenceGateWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		int open = getBit(data, 2);
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.OAK_FENCE_GATE.defaultBlockState();
				break;
			case 1:
				blockState = Blocks.SPRUCE_FENCE_GATE.defaultBlockState();
				break;
			case 2:
				blockState = Blocks.BIRCH_FENCE_GATE.defaultBlockState();
				break;
			case 3:
				blockState = Blocks.JUNGLE_FENCE_GATE.defaultBlockState();
				break;
			case 4:
				blockState = Blocks.DARK_OAK_FENCE_GATE.defaultBlockState();
				break;
			case 5:
				blockState = Blocks.ACACIA_FENCE_GATE.defaultBlockState();
				break;
			default:
				return null;
		}
		return blockState
			.setValue(FenceGateBlock.FACING, getFacingSouthWestNorthEast(facing))
			.setValue(FenceGateBlock.OPEN, open == 1)
		;
	}

	private static BlockState getCocoaWithData(int data)
	{
		int facing = getBits(data, 0, 2);
		int age = getBits(data, 2, 2);
		return Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, getFacingSouthWestNorthEast(facing)).setValue(CocoaBlock.AGE, age);
	}

	private static BlockState getTripWireHookWithData(int data)
	{
		int facing = getBits(data, 0, 2);
		int attached = getBit(data, 2);
		int powered = getBit(data, 3);
		return Blocks.TRIPWIRE_HOOK.defaultBlockState()
			.setValue(TripWireHookBlock.ATTACHED, attached == 1)
			.setValue(TripWireHookBlock.FACING, getFacingSouthWestNorthEast(facing))
			.setValue(TripWireHookBlock.POWERED, powered == 1)
		;
	}

	private static BlockState getEndPortalFrameWithData(int data)
	{
		int facing = getBits(data, 0, 2);
		int eye = getBit(data, 2);
		return Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(EndPortalFrameBlock.HAS_EYE, eye == 1).setValue(EndPortalFrameBlock.FACING, getFacingSouthWestNorthEast(facing));
	}

	private static BlockState getStructureBlockWithData(int data)
	{
		StructureMode structureBlockMode = data == 0 ? StructureMode.DATA : data == 1 ? StructureMode.SAVE : data == 2 ? StructureMode.LOAD : data == 3 ? StructureMode.LOAD : StructureMode.DATA;
		return Blocks.STRUCTURE_BLOCK.defaultBlockState().setValue(StructureBlock.MODE, structureBlockMode);
	}

	private static BlockState getGlazedTerracottaWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
		BlockState blockState;
		switch(material)
		{
			case 0:
				blockState = Blocks.GLAZED_TERRACOTTA.black().defaultBlockState();
				break;
			case 1:
				blockState = Blocks.GLAZED_TERRACOTTA.blue().defaultBlockState();
				break;
			case 2:
				blockState = Blocks.GLAZED_TERRACOTTA.brown().defaultBlockState();
				break;
			case 3:
				blockState = Blocks.GLAZED_TERRACOTTA.cyan().defaultBlockState();
				break;
			case 4:
				blockState = Blocks.GLAZED_TERRACOTTA.gray().defaultBlockState();
				break;
			case 5:
				blockState = Blocks.GLAZED_TERRACOTTA.green().defaultBlockState();
				break;
			case 6:
				blockState = Blocks.GLAZED_TERRACOTTA.lightBlue().defaultBlockState();
				break;
			case 7:
				blockState = Blocks.GLAZED_TERRACOTTA.lime().defaultBlockState();
				break;
			case 8:
				blockState = Blocks.GLAZED_TERRACOTTA.magenta().defaultBlockState();
				break;
			case 9:
				blockState = Blocks.GLAZED_TERRACOTTA.orange().defaultBlockState();
				break;
			case 10:
				blockState = Blocks.GLAZED_TERRACOTTA.pink().defaultBlockState();
				break;
			case 11:
				blockState = Blocks.GLAZED_TERRACOTTA.purple().defaultBlockState();
				break;
			case 12:
				blockState = Blocks.GLAZED_TERRACOTTA.red().defaultBlockState();
				break;
			case 13:
				blockState = Blocks.GLAZED_TERRACOTTA.lightGray().defaultBlockState();
				break;
			case 14:
				blockState = Blocks.GLAZED_TERRACOTTA.white().defaultBlockState();
				break;
			case 15:
				blockState = Blocks.GLAZED_TERRACOTTA.yellow().defaultBlockState();
				break;
			default:
				return Blocks.GLAZED_TERRACOTTA.black().defaultBlockState();
		}
		return blockState.setValue(GlazedTerracottaBlock.FACING, getFacingSouthWestNorthEast(facing));
	}

	private static BlockState getTripWireWithData(int data)
	{
		int active = getBit(data, 0);
		int attached = getBit(data, 2);
		int disarmed = getBit(data, 3);
		return Blocks.TRIPWIRE.defaultBlockState()
			.setValue(TripWireBlock.POWERED, active == 1)
			.setValue(TripWireBlock.ATTACHED, attached == 1)
			.setValue(TripWireBlock.DISARMED, disarmed == 1)
		;
	}

	//

	private static Direction.Axis getAxisXYZ(int data)
	{
        return switch (data) {
            case 0 -> Direction.Axis.X;
            case 2 -> Direction.Axis.Z;
            default -> Direction.Axis.Y;
        };
	}

	private static Direction.Axis getAxisXZ(int data)
	{
        return data == 2 ?  Direction.Axis.Z : Direction.Axis.X;
	}

	private static Direction getFacingSouthWestNorthEast(int data)
	{
        return switch (data) {
            case 1 -> Direction.WEST;
            case 2 -> Direction.NORTH;
            case 3 -> Direction.EAST;
            default -> Direction.SOUTH;
        };
	}

	private static Direction getFacingNorthSouthWestEast(int data)
	{
        return switch (data) {
            case 3 -> Direction.SOUTH;
            case 4 -> Direction.WEST;
            case 5 -> Direction.EAST;
            default -> Direction.NORTH;
        };
	}

	private static Direction getFacingDownUpNorthSouthWestEast(int data)
	{
        return switch (data) {
            case 1 -> Direction.UP;
            case 2 -> Direction.NORTH;
            case 3 -> Direction.SOUTH;
            case 4 -> Direction.WEST;
            case 5 -> Direction.EAST;
            default -> Direction.DOWN;
        };
	}

	private static Direction getFacingSouthNorthEastWest(int data)
	{
        return switch (data) {
            case 1 -> Direction.NORTH;
            case 2 -> Direction.EAST;
            case 3 -> Direction.WEST;
            default -> Direction.SOUTH;
        };
	}

	private static Direction getFacingEastSouthWestNorth(int data)
	{
        return switch (data) {
            case 1 -> Direction.SOUTH;
            case 2 -> Direction.WEST;
            case 3 -> Direction.NORTH;
            default -> Direction.EAST;
        };
	}

	private static Direction getFacingEastWestSouthNorth(int data)
	{
        return switch (data) {
            case 1 -> Direction.WEST;
            case 2 -> Direction.SOUTH;
            case 3 -> Direction.NORTH;
            default -> Direction.EAST;
        };
	}

	private static Direction getFacingDownEastNorthSouthUpWest(int data)
	{
        return switch (data) {
            case 0 -> Direction.DOWN;
            case 1 -> Direction.EAST;
            case 2 -> Direction.NORTH;
            case 3 -> Direction.SOUTH;
            case 5 -> Direction.WEST;
            default -> Direction.UP;
        };
	}

	private static Direction.Axis getPillarAxisXYZ(int data)
	{
        return switch (data) {
            case 4 -> Direction.Axis.X;
            case 8 -> Direction.Axis.Z;
            default -> Direction.Axis.Y;
        };
	}

	private static Direction getFacingLever(int data)
	{
        return switch (data) {
            case 2 -> Direction.WEST;
            case 3, 5, 7 -> Direction.SOUTH;
            case 4 -> Direction.NORTH;
            default -> Direction.EAST;
        };
	}

	private static Direction getFacingButton(int data)
	{
        return switch (data) {
            case 2 -> Direction.WEST;
            case 3 -> Direction.SOUTH;
            case 4 -> Direction.NORTH;
            default -> Direction.EAST;
        };
	}

	private static RailShape getRailShape(int shape)
	{
        return switch (shape) {
            case 1 -> RailShape.EAST_WEST;
            case 2 -> RailShape.ASCENDING_EAST;
            case 3 -> RailShape.ASCENDING_WEST;
            case 4 -> RailShape.ASCENDING_NORTH;
            case 5 -> RailShape.ASCENDING_SOUTH;
            case 6 -> RailShape.SOUTH_EAST;
            case 7 -> RailShape.SOUTH_WEST;
            case 8 -> RailShape.NORTH_WEST;
            case 9 -> RailShape.NORTH_EAST;
            default -> RailShape.NORTH_SOUTH;
        };
	}

	private static int getBits(int source, int index, int length)
	{
		int bits = 0;
		for(int i = 0; i < length; i++)
		{
			bits = bits | (getBit(source, index + i) << i);
		}
		return bits;
	}

	private static int getBit(int source, int index)
	{
		return ((source & (1 << index)) >> index);
	}
}
