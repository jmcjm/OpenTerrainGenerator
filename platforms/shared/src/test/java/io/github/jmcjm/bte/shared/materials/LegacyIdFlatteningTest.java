package io.github.jmcjm.bte.shared.materials;

import com.mojang.serialization.Dynamic;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.BlockStateData;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Every legacy id:data, and every bare id, through the numeric path must give the block vanilla's flattening (plus later renames) gives.
class LegacyIdFlatteningTest {

    // 1.13 snapshot the flattening table produces states for.
    private static final int FLATTENING_DATA_VERSION = 1451;

    // 1.12 names that are also modern ids of another block: minecraft:name is the modern block (minecraft:grass, which no
    // longer exists, is refused as ambiguous). In upper case or with data they are read as 1.12 names.
    private static final Set<String> ACCEPTED_NAMES = Set.of("grass", "pumpkin", "purple_shulker_box", "snow", "stone_slab", "stone_stairs");

    // Deliberate deviations, by legacy id.
    private static final Map<Integer, IntPredicate> ACCEPTED = Map.of(
        36, data -> true,                   // moving_piston is technical; BTE places a piston head
        50, data -> data == 0,              // invalid torch data
        75, data -> data == 0,
        76, data -> data == 0,
        140, data -> true,                  // flower pot content lives in the block entity
        144, data -> true,                  // skull type lives in the block entity
        175, data -> data >= 8,             // 1.12 upper halves carry no species; setBlock takes it from the lower half
        176, data -> true,                  // banner colour lives in the block entity
        177, data -> true
    );


    // OTG 1.12's DefaultMaterial names (Bukkit's), indexed by legacy id from 1; 253 and 254 did not exist.
    private static final List<String> OTG_112_NAMES = List.of(
        "STONE", "GRASS", "DIRT", "COBBLESTONE", "WOOD", "SAPLING", "BEDROCK", "WATER", "STATIONARY_WATER", "LAVA",
        "STATIONARY_LAVA", "SAND", "GRAVEL", "GOLD_ORE", "IRON_ORE", "COAL_ORE", "LOG", "LEAVES", "SPONGE", "GLASS",
        "LAPIS_ORE", "LAPIS_BLOCK", "DISPENSER", "SANDSTONE", "NOTE_BLOCK", "BED_BLOCK", "POWERED_RAIL",
        "DETECTOR_RAIL", "PISTON_STICKY_BASE", "WEB", "LONG_GRASS", "DEAD_BUSH", "PISTON_BASE", "PISTON_EXTENSION",
        "WOOL", "PISTON_MOVING_PIECE", "YELLOW_FLOWER", "RED_ROSE", "BROWN_MUSHROOM", "RED_MUSHROOM", "GOLD_BLOCK",
        "IRON_BLOCK", "DOUBLE_STEP", "STEP", "BRICK", "TNT", "BOOKSHELF", "MOSSY_COBBLESTONE", "OBSIDIAN", "TORCH",
        "FIRE", "MOB_SPAWNER", "WOOD_STAIRS", "CHEST", "REDSTONE_WIRE", "DIAMOND_ORE", "DIAMOND_BLOCK", "WORKBENCH",
        "CROPS", "SOIL", "FURNACE", "BURNING_FURNACE", "SIGN_POST", "WOODEN_DOOR", "LADDER", "RAILS",
        "COBBLESTONE_STAIRS", "WALL_SIGN", "LEVER", "STONE_PLATE", "IRON_DOOR_BLOCK", "WOOD_PLATE", "REDSTONE_ORE",
        "GLOWING_REDSTONE_ORE", "REDSTONE_TORCH_OFF", "REDSTONE_TORCH_ON", "STONE_BUTTON", "SNOW", "ICE", "SNOW_BLOCK",
        "CACTUS", "CLAY", "SUGAR_CANE_BLOCK", "JUKEBOX", "FENCE", "PUMPKIN", "NETHERRACK", "SOUL_SAND", "GLOWSTONE",
        "PORTAL", "JACK_O_LANTERN", "CAKE_BLOCK", "DIODE_BLOCK_OFF", "DIODE_BLOCK_ON", "STAINED_GLASS", "TRAP_DOOR",
        "MONSTER_EGGS", "SMOOTH_BRICK", "HUGE_MUSHROOM_1", "HUGE_MUSHROOM_2", "IRON_FENCE", "THIN_GLASS",
        "MELON_BLOCK", "PUMPKIN_STEM", "MELON_STEM", "VINE", "FENCE_GATE", "BRICK_STAIRS", "SMOOTH_STAIRS", "MYCEL",
        "WATER_LILY", "NETHER_BRICK", "NETHER_FENCE", "NETHER_BRICK_STAIRS", "NETHER_WARTS", "ENCHANTMENT_TABLE",
        "BREWING_STAND", "CAULDRON", "ENDER_PORTAL", "ENDER_PORTAL_FRAME", "ENDER_STONE", "DRAGON_EGG",
        "REDSTONE_LAMP_OFF", "REDSTONE_LAMP_ON", "WOOD_DOUBLE_STEP", "WOOD_STEP", "COCOA", "SANDSTONE_STAIRS",
        "EMERALD_ORE", "ENDER_CHEST", "TRIPWIRE_HOOK", "TRIPWIRE", "EMERALD_BLOCK", "SPRUCE_WOOD_STAIRS",
        "BIRCH_WOOD_STAIRS", "JUNGLE_WOOD_STAIRS", "COMMAND", "BEACON", "COBBLE_WALL", "FLOWER_POT", "CARROT",
        "POTATO", "WOOD_BUTTON", "SKULL", "ANVIL", "TRAPPED_CHEST", "GOLD_PLATE", "IRON_PLATE",
        "REDSTONE_COMPARATOR_OFF", "REDSTONE_COMPARATOR_ON", "DAYLIGHT_DETECTOR", "REDSTONE_BLOCK", "QUARTZ_ORE",
        "HOPPER", "QUARTZ_BLOCK", "QUARTZ_STAIRS", "ACTIVATOR_RAIL", "DROPPER", "STAINED_CLAY", "STAINED_GLASS_PANE",
        "LEAVES_2", "LOG_2", "ACACIA_STAIRS", "DARK_OAK_STAIRS", "SLIME_BLOCK", "BARRIER", "IRON_TRAPDOOR",
        "PRISMARINE", "SEA_LANTERN", "HAY_BLOCK", "CARPET", "HARD_CLAY", "COAL_BLOCK", "PACKED_ICE", "DOUBLE_PLANT",
        "STANDING_BANNER", "WALL_BANNER", "DAYLIGHT_DETECTOR_INVERTED", "RED_SANDSTONE", "RED_SANDSTONE_STAIRS",
        "DOUBLE_STONE_SLAB2", "STONE_SLAB2", "SPRUCE_FENCE_GATE", "BIRCH_FENCE_GATE", "JUNGLE_FENCE_GATE",
        "DARK_OAK_FENCE_GATE", "ACACIA_FENCE_GATE", "SPRUCE_FENCE", "BIRCH_FENCE", "JUNGLE_FENCE", "DARK_OAK_FENCE",
        "ACACIA_FENCE", "SPRUCE_DOOR", "BIRCH_DOOR", "JUNGLE_DOOR", "ACACIA_DOOR", "DARK_OAK_DOOR", "END_ROD",
        "CHORUS_PLANT", "CHORUS_FLOWER", "PURPUR_BLOCK", "PURPUR_PILLAR", "PURPUR_STAIRS", "PURPUR_DOUBLE_SLAB",
        "PURPUR_SLAB", "END_BRICKS", "BEETROOT_BLOCK", "GRASS_PATH", "END_GATEWAY", "COMMAND_REPEATING",
        "COMMAND_CHAIN", "FROSTED_ICE", "MAGMA", "NETHER_WART_BLOCK", "RED_NETHER_BRICK", "BONE_BLOCK",
        "STRUCTURE_VOID", "OBSERVER", "WHITE_SHULKER_BOX", "ORANGE_SHULKER_BOX", "MAGENTA_SHULKER_BOX",
        "LIGHT_BLUE_SHULKER_BOX", "YELLOW_SHULKER_BOX", "LIME_SHULKER_BOX", "PINK_SHULKER_BOX", "GRAY_SHULKER_BOX",
        "SILVER_SHULKER_BOX", "CYAN_SHULKER_BOX", "PURPLE_SHULKER_BOX", "BLUE_SHULKER_BOX", "BROWN_SHULKER_BOX",
        "GREEN_SHULKER_BOX", "RED_SHULKER_BOX", "BLACK_SHULKER_BOX", "WHITE_GLAZED_TERRACOTTA",
        "ORANGE_GLAZED_TERRACOTTA", "MAGENTA_GLAZED_TERRACOTTA", "LIGHT_BLUE_GLAZED_TERRACOTTA",
        "YELLOW_GLAZED_TERRACOTTA", "LIME_GLAZED_TERRACOTTA", "PINK_GLAZED_TERRACOTTA", "GRAY_GLAZED_TERRACOTTA",
        "SILVER_GLAZED_TERRACOTTA", "CYAN_GLAZED_TERRACOTTA", "PURPLE_GLAZED_TERRACOTTA", "BLUE_GLAZED_TERRACOTTA",
        "BROWN_GLAZED_TERRACOTTA", "GREEN_GLAZED_TERRACOTTA", "RED_GLAZED_TERRACOTTA", "BLACK_GLAZED_TERRACOTTA",
        "CONCRETE", "CONCRETE_POWDER"
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void numericLegacyIdsMatchVanillaFlattening() {
        List<String> mismatches = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        SharedMaterialReader reader = new SharedMaterialReader();
        for (int id = 1; id < 256; id++) {
            for (int data = 0; data < 16; data++) {
                // A bare id is read as data 0.
                compare(reader, id, data, data == 0 ? List.of(id + ":0", String.valueOf(id)) : List.of(id + ":" + data), true, mismatches, unknown);
            }
        }
        assertEquals(List.of(), mismatches);
        assertEquals(List.of("253", "254"), unknown.stream().filter(input -> !input.contains(":")).toList());
    }

    // A 1.12 block name, bare or with data, must give the block its legacy id gives. OTG 1.12's own names first, then 1.12's registry names, with and without minecraft:.
    @Test
    void legacyBlockNamesMatchVanillaFlattening() throws Exception {
        Map<String, Integer> names = new LinkedHashMap<>();
        for (int i = 0; i < OTG_112_NAMES.size(); i++) {
            names.put(OTG_112_NAMES.get(i).toLowerCase(Locale.ROOT), i + 1);
        }
        Field field = BlockStateData.class.getDeclaredField("ID_BY_OLD_NAME");
        field.setAccessible(true);
        // Keyed by namespaced 1.12 name, valued by the state id (id << 4 | data) of its default state.
        Map<String, Integer> registryNames = new TreeMap<>();
        ((Map<String, Integer>) field.get(null)).forEach((name, stateId) -> registryNames.put(name, stateId >> 4));
        for (Map.Entry<String, Integer> entry : registryNames.entrySet()) {
            String name = entry.getKey().substring("minecraft:".length());
            // Where the two disagree on a bare name, OTG 1.12 read its own name first.
            names.putIfAbsent(name, entry.getValue());
        }
        List<String> mismatches = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        SharedMaterialReader reader = new SharedMaterialReader();
        for (Map.Entry<String, Integer> entry : names.entrySet()) {
            String name = entry.getKey();
            int id = entry.getValue();
            for (int data = 0; data < 16; data++) {
                List<String> inputs = new ArrayList<>(List.of(name.toUpperCase(Locale.ROOT) + ":" + data));
                if (data == 0) {
                    inputs.add(name.toUpperCase(Locale.ROOT));
                }
                compare(reader, id, data, inputs, false, mismatches, unknown);
            }
        }
        for (Map.Entry<String, Integer> entry : registryNames.entrySet()) {
            String name = entry.getKey().substring("minecraft:".length());
            for (int data = 0; data < 16; data++) {
                List<String> inputs = new ArrayList<>();
                // minecraft:name:data is read as name:data, where OTG 1.12's own name wins (SNOW is the snow layer).
                if (names.get(name).equals(entry.getValue())) {
                    inputs.add(entry.getKey() + ":" + data);
                }
                if (data == 0 && !ACCEPTED_NAMES.contains(name)) {
                    inputs.add(entry.getKey());
                }
                compare(reader, entry.getValue(), data, inputs, false, mismatches, unknown);
            }
        }
        assertEquals(List.of(), mismatches);
        // compare() checks the block only; 1.12's redstone_torch is the lit one.
        assertEquals(true, ((SharedMaterialData) reader.readMaterial("minecraft:redstone_torch:1")).getState().getValue(BlockStateProperties.LIT));
        // 1.12 refused some data values, never a name.
        assertEquals(List.of(), unknown.stream().filter(input -> !input.matches(".*:[0-9]+")).toList());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void compare(SharedMaterialReader reader, int id, int data, List<String> inputs, boolean refusedIsAir,
                                List<String> mismatches, List<String> unknown) {
        IntPredicate accepted = ACCEPTED.get(id);
        if (accepted != null && accepted.test(data)) {
            return;
        }
        if (data > 0 && BlockStateData.getTag(id << 4 | data) == BlockStateData.getTag(id << 4)) {
            // Data the block never stored: the table falls back to data 0, while 1.12 masked or refused it.
            return;
        }
        int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        Dynamic<?> flattened = DataFixers.getDataFixer().update(References.BLOCK_STATE,
            (Dynamic) BlockStateData.getTag(id << 4 | data), FLATTENING_DATA_VERSION, currentVersion);
        String expected = flattened.get("id").asString(flattened.get("Name").asString("?"));
        if (expected.contains("FILTER_ME")) {
            return;
        }
        for (String input : inputs) {
            String actual;
            try {
                LocalMaterialData material = reader.readMaterial(input);
                actual = BuiltInRegistries.BLOCK.getKey(((SharedMaterialData) material).getState().getBlock()).toString();
            } catch (InvalidConfigException e) {
                unknown.add(input);
                if (!refusedIsAir) {
                    continue;
                }
                // An id 1.12 did not have is refused, not placed as the air vanilla's table gives it.
                actual = "minecraft:air";
            }
            if (!expected.equals(actual)) {
                mismatches.add(input + " expected " + expected + " but was " + actual);
            }
        }
    }
}
