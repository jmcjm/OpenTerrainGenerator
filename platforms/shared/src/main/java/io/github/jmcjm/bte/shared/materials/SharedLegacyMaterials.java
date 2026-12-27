package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;

/**
 * Names BTE reads although neither this version nor 1.12 has them: today's ids with 1.12 data ({@code oak_log:4}), which
 * presets for 1.16 and later may contain, and BTE's own aliases. Everything 1.12 knew is in {@link Minecraft112Blocks}.
 */
class SharedLegacyMaterials
{
	static BlockState fromAlias(String name)
	{
        return switch (name) {
            case "ender_bricks" -> Blocks.END_STONE_BRICKS.defaultBlockState();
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

	static BlockState fromModernNameWithData(String blockName, int data)
	{
		try
		{
			switch(blockName)
			{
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
				case "oak_leaves":
                    return switch (data) {
                        default -> Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 1, 5, 9, 13 -> Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 2, 6, 10, 14 -> Blocks.BIRCH_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 3, 7, 11, 15 -> Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    };
				case "acacia_leaves":
                    return switch (data) {
                        default -> Blocks.ACACIA_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                        case 1, 5, 9, 13 ->
                                Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
                    };
				case "infested_stone":
                    return switch (data) {
                        default -> Blocks.INFESTED_STONE.defaultBlockState();
                        case 1 -> Blocks.INFESTED_COBBLESTONE.defaultBlockState();
                        case 2 -> Blocks.INFESTED_STONE_BRICKS.defaultBlockState();
                        case 3 -> Blocks.INFESTED_MOSSY_STONE_BRICKS.defaultBlockState();
                        case 4 -> Blocks.INFESTED_CRACKED_STONE_BRICKS.defaultBlockState();
                        case 5 -> Blocks.INFESTED_CHISELED_STONE_BRICKS.defaultBlockState();
                    };
				case "oak_planks":
                    return switch (data) {
                        default -> Blocks.OAK_PLANKS.defaultBlockState();
                        case 1 -> Blocks.SPRUCE_PLANKS.defaultBlockState();
                        case 2 -> Blocks.BIRCH_PLANKS.defaultBlockState();
                        case 3 -> Blocks.JUNGLE_PLANKS.defaultBlockState();
                        case 4 -> Blocks.ACACIA_PLANKS.defaultBlockState();
                        case 5 -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    };
				case "red_sandstone_slab":
                    if (data == 8) {
                        return Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
                    } else {
                        return Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                    }
				case "double_red_sandstone_slab":
					return data == 8 ? Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState()
						: Blocks.RED_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE);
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
				case "skeleton_skull":
					return Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, data);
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
				case "stone_bricks":
                    return switch (data) {
                        default -> Blocks.STONE_BRICKS.defaultBlockState();
                        case 1 -> Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                        case 2 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                        case 3 -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
                    };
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
				case "oak_pressure_plate":
					return Blocks.OAK_PRESSURE_PLATE.defaultBlockState().setValue(PressurePlateBlock.POWERED, getBit(data, 0) == 1);
				case "beetroot":
					return Blocks.BEETROOTS.defaultBlockState().setValue(BeetrootBlock.AGE, data);
				case "oak_log":
					return getLogWithData(data);
				case "acacia_log":
					return getLog2WithData(data);
				case "oak_button":
					return getLeverOrButtonWithData(2, data);
				case "oak_door":
					return getDoorWithData(0, data);
				case "oak_sign":
				case "sign":
					return getSignPostWithData(data);
				case "light_gray_shulker_box":
					return getShulkerBoxWithData(8, data);
				case "shulker_box":
					return  getShulkerBoxWithData(16, data);
				case "oak_wall_sign":
					return getWallSignWithData(data);
				case "carved_pumpkin":
					return getJackOLanternOrPumpkinWithData(0, data);
				case "repeater":
					return getRepeaterWithData(0, data);
				case "redstone":
					return Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, data);
				case "comparator":
					return getComparatorWithData(0, data);
				case "oak_trapdoor":
					return getTrapDoorBlockWithData(0, data);
				case "oak_fence_gate":
					return getFenceGateWithData(0, data);
                case "water_cauldron":
					return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, data);
                case "powder_snow_cauldron":
                    return Blocks.POWDER_SNOW_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, data);
                default:
					return null;
			}
		} catch(IllegalArgumentException ex) {
			BTELog.error(LogCategory.CONFIGS,
				"Could not parse block with data, illegal data: {}:{}. Exception: {}", blockName, data, ex.getMessage());
		}
		return null;
	}

	//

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

	private static BlockState getJackOLanternOrPumpkinWithData(int material, int data)
	{
		int facing = getBits(data, 0, 2);
        return switch (material) {
            case 0 -> Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, getFacingSouthWestNorthEast(facing));
            case 1 -> Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, getFacingSouthWestNorthEast(facing));
            default -> null;
        };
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

	//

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
