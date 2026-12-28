package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** From the files of a preset and a WorldPreset to the rules of a dimension from Y -64 to 319. */
class DimensionRulesTest {

    @TempDir
    Path folder;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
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
        return DimensionRules.of("bte:void", LocalDimensionPresetLoader.loadPreset(folder).getConfig(), -64, 320,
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
        assertEquals(new DimensionRules(below, above, floor, ceiling), rules(preset, world, dimension));
    }
}
