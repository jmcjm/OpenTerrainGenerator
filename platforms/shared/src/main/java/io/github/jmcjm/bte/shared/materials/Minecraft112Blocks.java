package io.github.jmcjm.bte.shared.materials;

import com.mojang.serialization.Dynamic;
import io.github.jmcjm.bte.exceptions.UnknownMaterialException;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.BlockStateData;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the blocks of 1.12 presets: numeric ids, OTG 1.12's own names and the names of the 1.12 registry, with or
 * without data. The result is the block state OTG 1.12 placed for the same text, brought to this version by
 * Minecraft's own flattening table and data fixers.
 */
final class Minecraft112Blocks {
    /** 1.13 snapshot whose block states the flattening table is written in. */
    private static final int FLATTENING_DATA_VERSION = 1451;

    // OTG 1.12 took a dot as well; after a name it is left alone here, only numbers were written that way (86.0).
    private static final Pattern NAME_AND_DATA = Pattern.compile("(.+(?=:)|[0-9]+(?=\\.))[:.]([0-9]{1,9})");

    private static final int PISTON_HEAD = 34;
    private static final int MOVING_PISTON = 36;
    private static final int VINE = 106;
    private static final int FLOWER_POT = 140;
    private static final int SKULL = 144;
    private static final int DOUBLE_PLANT = 175;
    private static final int STANDING_BANNER = 176;
    private static final int WALL_BANNER = 177;

    /**
     * Read out of Minecraft 1.12.2. Columns: id, registry name, OTG 1.12's name ({@code =} if it is the same, {@code -}
     * if it had none), data of the name without data, the data 1.12 stored for each data value from 0 to 15 (hex,
     * {@code -} if it refused the value), and the rule for higher values: {@code &} value modulo 16, {@code %} value
     * modulo 6, {@code ^} as 15, {@code 0} as 0, {@code -} refused.
     */
    private static final String TABLE = """
        0 air = 0 0000000000000000 &
        1 stone = 0 0123456000000000 ^
        2 grass = 0 0000000000000000 &
        3 dirt = 0 0120000000000000 ^
        4 cobblestone = 0 0000000000000000 &
        5 planks WOOD 0 0123450000000000 ^
        6 sapling = 0 0123450089abcd88 &
        7 bedrock = 0 0000000000000000 &
        8 flowing_water WATER 0 0123456789abcdef -
        9 water STATIONARY_WATER 0 0123456789abcdef -
        10 flowing_lava LAVA 0 0123456789abcdef -
        11 lava STATIONARY_LAVA 0 0123456789abcdef -
        12 sand = 0 0100000000000000 ^
        13 gravel = 0 0000000000000000 &
        14 gold_ore = 0 0000000000000000 &
        15 iron_ore = 0 0000000000000000 &
        16 coal_ore = 0 0000000000000000 &
        17 log = 0 0123456789abcdef &
        18 leaves = 8 0123456789abcdef &
        19 sponge = 0 0101010101010101 &
        20 glass = 0 0000000000000000 &
        21 lapis_ore = 0 0000000000000000 &
        22 lapis_block = 0 0000000000000000 &
        23 dispenser = 2 0123450189abcd89 &
        24 sandstone = 0 0120000000000000 ^
        25 noteblock NOTE_BLOCK 0 0000000000000000 &
        26 bed BED_BLOCK 2 0123012389abcdef &
        27 golden_rail POWERED_RAIL 0 012345--89abcd-- &
        28 detector_rail = 0 012345--89abcd-- &
        29 sticky_piston PISTON_STICKY_BASE 2 012345--89abcd-- &
        30 web = 0 0000000000000000 &
        31 tallgrass LONG_GRASS 0 0120000000000000 ^
        32 deadbush DEAD_BUSH 0 0000000000000000 &
        33 piston PISTON_BASE 2 012345--89abcd-- &
        34 piston_head PISTON_EXTENSION 2 012345--89abcd-- &
        35 wool = 0 0123456789abcdef 0
        36 piston_extension PISTON_MOVING_PIECE 2 012345--89abcd-- &
        37 yellow_flower = 0 0000000000000000 &
        38 red_flower RED_ROSE 0 0123456780000000 ^
        39 brown_mushroom = 0 0000000000000000 &
        40 red_mushroom = 0 0000000000000000 &
        41 gold_block = 0 0000000000000000 &
        42 iron_block = 0 0000000000000000 &
        43 double_stone_slab DOUBLE_STEP 0 0123456789abcdef &
        44 stone_slab STEP 0 0123456789abcdef &
        45 brick_block BRICK 0 0000000000000000 &
        46 tnt = 0 0101010101010101 &
        47 bookshelf = 0 0000000000000000 &
        48 mossy_cobblestone = 0 0000000000000000 &
        49 obsidian = 0 0000000000000000 &
        50 torch = 5 5123455555555555 ^
        51 fire = 0 0123456789abcdef -
        52 mob_spawner = 0 0000000000000000 &
        53 oak_stairs WOOD_STAIRS 3 0123456701234567 &
        54 chest = 2 2223452223452223 %
        55 redstone_wire = 0 0123456789abcdef -
        56 diamond_ore = 0 0000000000000000 &
        57 diamond_block = 0 0000000000000000 &
        58 crafting_table WORKBENCH 0 0000000000000000 &
        59 wheat CROPS 0 01234567-------- ^
        60 farmland SOIL 0 0123456701234567 &
        61 furnace = 2 2223452223452223 %
        62 lit_furnace BURNING_FURNACE 2 2223452223452223 %
        63 standing_sign SIGN_POST 0 0123456789abcdef -
        64 wooden_door = 3 0123456789ab89ab &
        65 ladder = 2 2223452223452223 %
        66 rail RAILS 0 0123456789000000 ^
        67 stone_stairs COBBLESTONE_STAIRS 3 0123456701234567 &
        68 wall_sign = 2 2223452223452223 %
        69 lever = 4 0123456789abcdef &
        70 stone_pressure_plate STONE_PLATE 0 0100000000000000 ^
        71 iron_door IRON_DOOR_BLOCK 3 0123456789ab89ab &
        72 wooden_pressure_plate WOOD_PLATE 0 0100000000000000 ^
        73 redstone_ore = 0 0000000000000000 &
        74 lit_redstone_ore GLOWING_REDSTONE_ORE 0 0000000000000000 &
        75 unlit_redstone_torch REDSTONE_TORCH_OFF 5 5123455555555555 ^
        76 redstone_torch REDSTONE_TORCH_ON 5 5123455555555555 ^
        77 stone_button = 4 0123455589abcddd &
        78 snow_layer SNOW 0 0123456701234567 &
        79 ice = 0 0000000000000000 &
        80 snow SNOW_BLOCK 0 0000000000000000 &
        81 cactus = 0 0123456789abcdef -
        82 clay = 0 0000000000000000 &
        83 reeds SUGAR_CANE_BLOCK 0 0123456789abcdef -
        84 jukebox = 0 0111111111111111 ^
        85 fence = 0 0000000000000000 &
        86 pumpkin = 2 0123012301230123 &
        87 netherrack = 0 0000000000000000 &
        88 soul_sand = 0 0000000000000000 &
        89 glowstone = 0 0000000000000000 &
        90 portal = 1 1121112111211121 &
        91 lit_pumpkin JACK_O_LANTERN 2 0123012301230123 &
        92 cake CAKE_BLOCK 0 0123456--------- ^
        93 unpowered_repeater DIODE_BLOCK_OFF 2 0123456789abcdef -
        94 powered_repeater DIODE_BLOCK_ON 2 0123456789abcdef -
        95 stained_glass = 0 0123456789abcdef 0
        96 trapdoor TRAP_DOOR 0 0123456789abcdef &
        97 monster_egg MONSTER_EGGS 0 0123450000000000 ^
        98 stonebrick SMOOTH_BRICK 0 0123000000000000 ^
        99 brown_mushroom_block HUGE_MUSHROOM_1 14 0123456789a000ef 0
        100 red_mushroom_block HUGE_MUSHROOM_2 14 0123456789a000ef 0
        101 iron_bars IRON_FENCE 0 0000000000000000 &
        102 glass_pane THIN_GLASS 0 0000000000000000 &
        103 melon_block = 0 0000000000000000 &
        104 pumpkin_stem = 0 01234567-------- ^
        105 melon_stem = 0 01234567-------- ^
        106 vine = 0 0123456789abcdef &
        107 fence_gate = 2 0123456789abcdef &
        108 brick_stairs = 3 0123456701234567 &
        109 stone_brick_stairs SMOOTH_STAIRS 3 0123456701234567 &
        110 mycelium MYCEL 0 0000000000000000 &
        111 waterlily WATER_LILY 0 0000000000000000 &
        112 nether_brick = 0 0000000000000000 &
        113 nether_brick_fence NETHER_FENCE 0 0000000000000000 &
        114 nether_brick_stairs = 3 0123456701234567 &
        115 nether_wart NETHER_WARTS 0 0123------------ ^
        116 enchanting_table ENCHANTMENT_TABLE 0 0000000000000000 &
        117 brewing_stand = 0 0123456701234567 &
        118 cauldron = 0 0123------------ ^
        119 end_portal ENDER_PORTAL 0 0000000000000000 &
        120 end_portal_frame ENDER_PORTAL_FRAME 2 0123456701234567 &
        121 end_stone ENDER_STONE 0 0000000000000000 &
        122 dragon_egg = 0 0000000000000000 &
        123 redstone_lamp REDSTONE_LAMP_OFF 0 0000000000000000 &
        124 lit_redstone_lamp REDSTONE_LAMP_ON 0 0000000000000000 &
        125 double_wooden_slab WOOD_DOUBLE_STEP 0 0123450001234500 &
        126 wooden_slab WOOD_STEP 0 0123450089abcd88 &
        127 cocoa = 2 0123456789ab---- &
        128 sandstone_stairs = 3 0123456701234567 &
        129 emerald_ore = 0 0000000000000000 &
        130 ender_chest = 2 2223452223452223 %
        131 tripwire_hook = 2 0123456789abcdef &
        132 tripwire = 0 010145458989cdcd &
        133 emerald_block = 0 0000000000000000 &
        134 spruce_stairs SPRUCE_WOOD_STAIRS 3 0123456701234567 &
        135 birch_stairs BIRCH_WOOD_STAIRS 3 0123456701234567 &
        136 jungle_stairs JUNGLE_WOOD_STAIRS 3 0123456701234567 &
        137 command_block COMMAND 2 0123450189abcd89 &
        138 beacon = 0 0000000000000000 &
        139 cobblestone_wall COBBLE_WALL 0 0100000000000000 ^
        140 flower_pot = 0 0000000000000000 &
        141 carrots CARROT 0 01234567-------- ^
        142 potatoes POTATO 0 01234567-------- ^
        143 wooden_button WOOD_BUTTON 4 0123455589abcddd &
        144 skull = 2 0123450189abcd89 &
        145 anvil = 2 0123456789ab---- &
        146 trapped_chest = 2 2223452223452223 %
        147 light_weighted_pressure_plate GOLD_PLATE 0 0123456789abcdef -
        148 heavy_weighted_pressure_plate IRON_PLATE 0 0123456789abcdef -
        149 unpowered_comparator REDSTONE_COMPARATOR_OFF 2 0123456789abcdef &
        150 powered_comparator REDSTONE_COMPARATOR_ON 2 0123456789abcdef &
        151 daylight_detector = 0 0123456789abcdef -
        152 redstone_block = 0 0000000000000000 &
        153 quartz_ore = 0 0000000000000000 &
        154 hopper = 0 0-23450-8-abcd8- &
        155 quartz_block = 0 0123400000000000 ^
        156 quartz_stairs = 3 0123456701234567 &
        157 activator_rail = 0 012345--89abcd-- &
        158 dropper = 2 0123450189abcd89 &
        159 stained_hardened_clay STAINED_CLAY 0 0123456789abcdef 0
        160 stained_glass_pane = 0 0123456789abcdef 0
        161 leaves2 LEAVES_2 8 01--45--89--cd-- &
        162 log2 LOG_2 0 01--45--89--cd-- &
        163 acacia_stairs = 3 0123456701234567 &
        164 dark_oak_stairs = 3 0123456701234567 &
        165 slime SLIME_BLOCK 0 0000000000000000 &
        166 barrier = 0 0000000000000000 &
        167 iron_trapdoor = 0 0123456789abcdef &
        168 prismarine = 0 0120000000000000 ^
        169 sea_lantern = 0 0000000000000000 &
        170 hay_block = 0 0000444488880000 &
        171 carpet = 0 0123456789abcdef 0
        172 hardened_clay HARD_CLAY 0 0000000000000000 &
        173 coal_block = 0 0000000000000000 &
        174 packed_ice = 0 0000000000000000 &
        175 double_plant = 0 01234500aaaaaaaa &
        176 standing_banner = 0 0123456789abcdef -
        177 wall_banner = 2 2223452223452223 %
        178 daylight_detector_inverted = 0 0123456789abcdef -
        179 red_sandstone = 0 0120000000000000 ^
        180 red_sandstone_stairs = 3 0123456701234567 &
        181 double_stone_slab2 = 0 0000000088888888 &
        182 stone_slab2 = 0 0000000088888888 &
        183 spruce_fence_gate = 2 0123456789abcdef &
        184 birch_fence_gate = 2 0123456789abcdef &
        185 jungle_fence_gate = 2 0123456789abcdef &
        186 dark_oak_fence_gate = 2 0123456789abcdef &
        187 acacia_fence_gate = 2 0123456789abcdef &
        188 spruce_fence = 0 0000000000000000 &
        189 birch_fence = 0 0000000000000000 &
        190 jungle_fence = 0 0000000000000000 &
        191 dark_oak_fence = 0 0000000000000000 &
        192 acacia_fence = 0 0000000000000000 &
        193 spruce_door = 3 0123456789ab89ab &
        194 birch_door = 3 0123456789ab89ab &
        195 jungle_door = 3 0123456789ab89ab &
        196 acacia_door = 3 0123456789ab89ab &
        197 dark_oak_door = 3 0123456789ab89ab &
        198 end_rod = 1 0123450123450123 %
        199 chorus_plant = 0 0000000000000000 &
        200 chorus_flower = 0 012345---------- ^
        201 purpur_block = 0 0000000000000000 &
        202 purpur_pillar = 4 0000444488880000 &
        203 purpur_stairs = 3 0123456701234567 &
        204 purpur_double_slab = 0 0000000000000000 &
        205 purpur_slab = 0 0000000088888888 &
        206 end_bricks = 0 0000000000000000 &
        207 beetroots BEETROOT_BLOCK 0 0123------------ ^
        208 grass_path = 0 0000000000000000 &
        209 end_gateway = 0 0000000000000000 &
        210 repeating_command_block COMMAND_REPEATING 2 0123450189abcd89 &
        211 chain_command_block COMMAND_CHAIN 2 0123450189abcd89 &
        212 frosted_ice = 0 0123333333333333 ^
        213 magma = 0 0000000000000000 &
        214 nether_wart_block = 0 0000000000000000 &
        215 red_nether_brick = 0 0000000000000000 &
        216 bone_block = 4 0000444488880000 &
        217 structure_void = 0 0000000000000000 &
        218 observer = 3 0123450101234501 &
        219 white_shulker_box = 1 0123450123450123 %
        220 orange_shulker_box = 1 0123450123450123 %
        221 magenta_shulker_box = 1 0123450123450123 %
        222 light_blue_shulker_box = 1 0123450123450123 %
        223 yellow_shulker_box = 1 0123450123450123 %
        224 lime_shulker_box = 1 0123450123450123 %
        225 pink_shulker_box = 1 0123450123450123 %
        226 gray_shulker_box = 1 0123450123450123 %
        227 silver_shulker_box - 1 0123450123450123 %
        228 cyan_shulker_box SILVER_SHULKER_BOX 1 0123450123450123 %
        229 purple_shulker_box = 1 0123450123450123 %
        230 blue_shulker_box = 1 0123450123450123 %
        231 brown_shulker_box = 1 0123450123450123 %
        232 green_shulker_box = 1 0123450123450123 %
        233 red_shulker_box = 1 0123450123450123 %
        234 black_shulker_box = 1 0123450123450123 %
        235 white_glazed_terracotta - 2 0123012301230123 &
        236 orange_glazed_terracotta - 2 0123012301230123 &
        237 magenta_glazed_terracotta - 2 0123012301230123 &
        238 light_blue_glazed_terracotta - 2 0123012301230123 &
        239 yellow_glazed_terracotta - 2 0123012301230123 &
        240 lime_glazed_terracotta - 2 0123012301230123 &
        241 pink_glazed_terracotta - 2 0123012301230123 &
        242 gray_glazed_terracotta - 2 0123012301230123 &
        243 silver_glazed_terracotta - 2 0123012301230123 &
        244 cyan_glazed_terracotta - 2 0123012301230123 &
        245 purple_glazed_terracotta - 2 0123012301230123 &
        246 blue_glazed_terracotta - 2 0123012301230123 &
        247 brown_glazed_terracotta - 2 0123012301230123 &
        248 green_glazed_terracotta - 2 0123012301230123 &
        249 red_glazed_terracotta - 2 0123012301230123 &
        250 black_glazed_terracotta - 2 0123012301230123 &
        251 concrete = 0 0123456789abcdef 0
        252 concrete_powder = 0 0123456789abcdef 0
        255 structure_block = 0 0123000000000000 ^
        """;

    private record LegacyBlock(int id, String registryName, int defaultData, String storedData, char higherData) {
        /** @return the data 1.12 stored for the given data, or -1 if it refused it. */
        int stored(int data) {
            int index = data;
            if (data > 15) {
                switch (this.higherData) {
                    case '&' -> index = data & 15;
                    case '%' -> index = data % 6;
                    case '^' -> index = 15;
                    case '0' -> index = 0;
                    default -> {
                        return -1;
                    }
                }
            }
            return Character.digit(this.storedData.charAt(index), 16);
        }
    }

    private static final Map<String, LegacyBlock> BY_NAME = new HashMap<>();
    private static final Map<String, LegacyBlock> BY_REGISTRY_NAME = new HashMap<>();

    static {
        Map<String, LegacyBlock> bteNames = new HashMap<>();
        TABLE.lines().forEach(line -> {
            String[] columns = line.split(" ");
            LegacyBlock block = new LegacyBlock(Integer.parseInt(columns[0]), columns[1], Integer.parseInt(columns[3]), columns[4], columns[5].charAt(0));
            BY_NAME.put(columns[0], block);
            BY_REGISTRY_NAME.put(columns[1], block);
            bteNames.put(columns[2].toLowerCase(Locale.ROOT), block);
        });
        bteNames.forEach(BY_NAME::putIfAbsent);
        // OTG 1.12 asked the registry first, except for these three.
        BY_NAME.putAll(BY_REGISTRY_NAME);
        BY_NAME.put("water", BY_NAME.get("8"));
        BY_NAME.put("lava", BY_NAME.get("10"));
        BY_NAME.put("snow", BY_NAME.get("78"));
    }

    private Minecraft112Blocks() {
    }

    /**
     * Whether the text can only be meant for 1.12: a number, a name with data, or a 1.12 name in upper case. BTE has
     * written lower case ids since 1.16, so {@code minecraft:pumpkin} and {@code pumpkin} are today's block, while
     * {@code PUMPKIN} is the carved one of 1.12. Presets carry no version that tells the two apart.
     */
    static boolean isLegacyForm(String input) {
        Matcher matcher = NAME_AND_DATA.matcher(input);
        if (matcher.matches()) {
            return find(matcher.group(1)) != null;
        }
        return input.equals(input.toUpperCase(Locale.ROOT)) && find(input) != null;
    }

    /**
     * @return the block state, or null if 1.12 had no block of that name
     * @throws UnknownMaterialException if 1.12 had the block but refused the data
     */
    static BlockState read(String input) throws UnknownMaterialException {
        LegacyBlock block = find(input);
        int data;
        if (block != null) {
            data = block.stored(isNumberReadAsDataZero(input, block) ? 0 : block.defaultData);
        } else {
            Matcher matcher = NAME_AND_DATA.matcher(input);
            block = matcher.matches() ? find(matcher.group(1)) : null;
            if (block == null) {
                return null;
            }
            data = block.stored(Integer.parseInt(matcher.group(2)));
            if (data < 0) {
                throw UnknownMaterialException.invalidProperties(input);
            }
        }
        return toState(block.id, data);
    }

    /**
     * OTG 1.12 read stairs and dispensers without data as data 0 (stairs face east). That is right for numbers, which
     * were only exported before Minecraft 1.8, when no data meant 0. Later exports use names and leave out the data of
     * the default state (stairs face north), so a name is read as that.
     */
    private static boolean isNumberReadAsDataZero(String input, LegacyBlock block) {
        return Character.isDigit(input.charAt(0))
            && (block.registryName.endsWith("_stairs") || block.registryName.equals("dispenser"));
    }

    private static LegacyBlock find(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (key.startsWith("minecraft:")) {
            key = key.substring("minecraft:".length());
            LegacyBlock block = BY_REGISTRY_NAME.get(key);
            if (block != null) {
                return block;
            }
        }
        return BY_NAME.get(key);
    }

    private static BlockState toState(int id, int data) {
        switch (id) {
            // Kept their content in the block entity, so the flattening table has no answer. These are the blocks
            // without one; LegacyBlockEntities applies the content an NBT file gives.
            case FLOWER_POT -> {
                return Blocks.FLOWER_POT.defaultBlockState();
            }
            case SKULL -> {
                return switch (data & 7) {
                    case 2 -> wallSkull(Direction.NORTH);
                    case 3 -> wallSkull(Direction.SOUTH);
                    case 4 -> wallSkull(Direction.WEST);
                    case 5 -> wallSkull(Direction.EAST);
                    default -> Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0);
                };
            }
            case STANDING_BANNER -> {
                return Blocks.BANNER.black().withPropertiesOf(flatten(id, data));
            }
            case WALL_BANNER -> {
                return Blocks.WALL_BANNER.black().withPropertiesOf(flatten(id, data));
            }
            // A moving piston without its block entity is invisible; the head it carries is placed instead.
            case MOVING_PISTON -> {
                return flatten(PISTON_HEAD, data);
            }
            case DOUBLE_PLANT -> {
                // 1.12 stores no species in an upper half; SharedWorldGenRegion takes it from the lower one.
                if (data >= 8) {
                    return Blocks.SUNFLOWER.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER);
                }
            }
            case VINE -> {
                // 1.12 drew the top face from the block above and did not store it.
                if (data == 0) {
                    return Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, true);
                }
            }
            default -> { }
        }
        BlockState state = flatten(id, data);
        if (state.getBlock() instanceof LeavesBlock) {
            // Bit 4 is 1.12's "not decayable", which only the chunk fixer of the game turns into persistent.
            return state.setValue(LeavesBlock.DISTANCE, 1).setValue(LeavesBlock.PERSISTENT, (data & 4) != 0);
        }
        if (state.getBlock() instanceof WallBlock) {
            // The post, like the sides, was drawn from the neighbours.
            return state.setValue(WallBlock.UP, true);
        }
        return state;
    }

    private static BlockState wallSkull(Direction facing) {
        return Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, facing);
    }

    private static BlockState flatten(int id, int data) {
        return flatten(BlockStateData.getTag(id << 4 | data));
    }

    private static <T> BlockState flatten(Dynamic<T> tag) {
        Dynamic<T> current = DataFixers.getDataFixer().update(References.BLOCK_STATE, tag, FLATTENING_DATA_VERSION,
            SharedConstants.getCurrentVersion().dataVersion().version());
        return BlockState.CODEC.parse(current).getOrThrow();
    }
}
