package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** From the files of a preset and a WorldPreset to the rules of a dimension from Y -64 to 319. */
class DimensionRulesTest {

    private static HolderLookup.Provider registries;

    @TempDir
    Path folder;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        // A server does this when it loads its datapacks.
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
        BTEMaterialReader.set(new SharedMaterialReader());
    }

    private DimensionRules rules(String preset, String world, String dimension) throws IOException {
        Files.writeString(folder.resolve("WorldConfig.ini"), preset.replace("; ", "\n") + "\n");
        WorldPresetConfig yaml = WorldPresetConfigLoader.fromYamlString("""
            DisplayName: "World"
            DimensionRules: { %s }
            Dimensions:
            - PresetFolderName: "Void"
              DimensionRules: { %s }
            """.formatted(world, dimension));
        return DimensionRules.of("bte:void", LocalDimensionPresetLoader.loadPreset(folder).getConfig(), -64, 320, registries,
                yaml.DimensionRules, yaml.Dimensions.getFirst().DimensionRules);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', nullValues = "-", value = {
        // preset | world | dimension | below | above | floor | ceiling
        "DimensionBelow: | `` | `` | - | - | -64 | 320",
        "DimensionBelow: Skylands | `` | `` | Skylands | - | -64 | 320",
        "DimensionAbove: Skylands; DimensionBelowHeight: ; DimensionAboveHeight: 256 | `` | `` | - | Skylands | -64 | 256",
        "DimensionBelow: Skylands; DimensionBelowHeight: 0 | DimensionBelow: 'minecraft:overworld', DimensionBelowHeight: 10 | DimensionBelowHeight: -20 | minecraft:overworld | - | -20 | 320",
        "DimensionBelow: Skylands | `` | DimensionBelow: '' | - | - | -64 | 320",
        // Players must be gone before the void hurts them.
        "DimensionBelow: Skylands; DimensionBelowHeight: -500 | `` | `` | Skylands | - | -124 | 320",
        // Nobody could stay in such a dimension.
        "DimensionBelow: A; DimensionAbove: B; DimensionBelowHeight: 256; DimensionAboveHeight: 0 | `` | `` | - | - | -64 | 320",
    })
    void theStrongestLayerThatSetsAValueCounts(String preset, String world, String dimension, String below, String above, int floor, int ceiling) throws IOException {
        DimensionRules rules = rules(preset, world, dimension);
        assertEquals(Arrays.asList(below, above, floor, ceiling), Arrays.asList(rules.below(), rules.above(), rules.floor(), rules.ceiling()));
    }

    @Test
    void rulesForPlayersComeFromTheSameLayers() throws IOException {
        // As OTG 1.12.2 wrote it when nobody changed anything
        assertFalse(rules("GravityFactor: 0.08; PlayersCanBreakBlocks: true; WelcomeMessage: ; ItemsToAddOnRespawn: ", "", "").changesAnything());

        DimensionRules rules = rules("GravityFactor: 0.04; PlayersCanBreakBlocks: false; WelcomeMessage: Hello: you; ItemsToAddOnRespawn: { \"bread\", \"1\" }",
                "PlayersCanPlaceBlocks: false, DepartMessage: Bye, ExplosionsCanBreakBlocks: false",
                "PlayersCanBreakBlocks: true, GravityFactor: 0.02, ItemsToAddOnRespawn: ''");
        assertEquals(List.of(0.25, true, false, false, "Hello: you", "Bye", List.of()), List.of(rules.gravity(), rules.canPlayersBreak(),
                rules.canPlayersPlace(), rules.canExplosionsBreak(), rules.welcomeMessage(), rules.departMessage(), rules.itemsOnRespawn()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        // The examples of 1.12.2, with one item and with two
        "{ \"diamond_sword\", \"1\", \"0\", \"{ench:[{id:16,lvl:5}]}\" } | 1 minecraft:diamond_sword[minecraft:enchantments={minecraft:sharpness:5}]",
        "[{ \"bread\", \"3\", \"0\", \"\" }, { \"diamond_helmet\", \"-1\", \"-1\", \"\" }] | 3 minecraft:bread, -1 minecraft:diamond_helmet",
        // Names and data values that mean another item today
        "{ \"melon\", \"1\", \"0\", \"\" }, { \"wool\", \"2\", \"14\" }, { \"dye\", \"1\", \"4\" } | 1 minecraft:melon_slice, 2 minecraft:red_wool, 1 minecraft:lapis_lazuli",
        "{ \"melon\", \"1\" }, { \"elytra\" }, { \"diamond_sword[damage=2]\", \"1\" } | 1 minecraft:melon, 1 minecraft:elytra, 1 minecraft:diamond_sword[minecraft:damage=2]",
        "{ \"diamond_sword[enchantments={\\\"sharpness\\\":5}]\", \"1\" } | 1 minecraft:diamond_sword[minecraft:enchantments={minecraft:sharpness:5}]",
        // A mistake costs one item only
        "{ \"no_such_thing\", \"1\" }, { \"bread\", \"many\" }, { \"bread\", \"2\" } | 2 minecraft:bread",
    })
    void itemsOf1122AndOfTodayAreRead(String text, String expected) {
        assertEquals(expected, RuleItem.parse(text, "test", registries).stream().map(DimensionRulesTest::describe).collect(Collectors.joining(", ")));
    }

    private static String describe(RuleItem item) {
        String components = item.stack().getComponentsPatch().split().added().stream()
                .map(component -> component.type() + "=" + (component.value() instanceof ItemEnchantments enchantments
                        ? enchantments.entrySet().stream().map(entry -> entry.getKey().unwrapKey().orElseThrow().identifier() + ":" + entry.getIntValue()).toList().toString().replace('[', '{').replace(']', '}')
                        : component.value()))
                .sorted().collect(Collectors.joining(","));
        return item.amount() + " " + BuiltInRegistries.ITEM.getKey(item.stack().getItem()) + (components.isEmpty() ? "" : "[" + components + "]");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "{ \"wool\", \"1\", \"-1\" } | red_wool | true",
        "{ \"wool\", \"1\", \"0\" } | red_wool | false",
        "{ \"diamond_sword\", \"1\", \"0\" } | diamond_sword[damage=5] | false",
        "{ \"diamond_sword\", \"1\" } | diamond_sword[damage=5,enchantments={sharpness:5}] | true",
        "{ \"diamond_sword\", \"1\", \"-1\", \"{ench:[{id:16,lvl:5}]}\" } | diamond_sword[damage=5,enchantments={sharpness:5,unbreaking:1}] | true",
        "{ \"diamond_sword\", \"1\", \"-1\", \"{ench:[{id:16,lvl:5}]}\" } | diamond_sword[enchantments={sharpness:4}] | false",
    })
    void itemsToRemoveMatchAsIn1122(String setting, String item, boolean isTaken) throws CommandSyntaxException {
        ItemStack stack = new ItemParser(registries).parse(new StringReader(item)).createItemStack(1);
        assertEquals(isTaken, RuleItem.parse(setting, "test", registries).getFirst().matches(stack));
    }

    // Heights at which 1.12.2 began to hurt, worked out by hand from its formula; at 1 it is the 3 blocks of the game.
    @ParameterizedTest
    @CsvSource({ "1, 3", "0.5, 15", "0.25, 57", "2, 1", "0, 1024" })
    void theSafeFallGrowsWithLessGravity(double gravity, double blocks) {
        assertEquals(blocks, DimensionGravity.safeFall(3, gravity), 1e-9);
    }
}
