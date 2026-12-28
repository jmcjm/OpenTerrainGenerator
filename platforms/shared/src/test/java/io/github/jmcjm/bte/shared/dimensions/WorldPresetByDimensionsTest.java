package io.github.jmcjm.bte.shared.dimensions;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which WorldPresets a world with a vanilla overworld, nether and end can come from. */
class WorldPresetByDimensionsTest {

    private static final List<WorldPresetConfig> WORLD_PRESETS = Stream.of("""
            DisplayName: Sky
            Overworld: { NonOTGWorldType: normal }
            Dimensions: [ { PresetFolderName: Sky Lands } ]
            """, """
            DisplayName: Sky and hole
            Overworld: { NonOTGWorldType: normal }
            Dimensions: [ { PresetFolderName: Sky Lands }, { DimensionName: hole, NonOTGWorldType: flat } ]
            """, """
            DisplayName: Sky and missing
            Overworld: { NonOTGWorldType: flat }
            Dimensions: [ { PresetFolderName: Sky Lands }, { PresetFolderName: Moon }, { PresetFolderName: Missing } ]
            """, """
            DisplayName: Flat hole
            Overworld: { NonOTGWorldType: flat }
            Dimensions: [ { DimensionName: hole, NonOTGWorldType: flat } ]
            """, """
            DisplayName: Normal hole
            Overworld: { NonOTGWorldType: normal }
            Dimensions: [ { DimensionName: hole, NonOTGWorldType: flat } ]
            """, """
            DisplayName: Own nether
            Overworld: { NonOTGWorldType: normal }
            Nether: { PresetFolderName: Fire }
            Dimensions: [ { PresetFolderName: Ice } ]
            """, """
            DisplayName: No dimensions
            Overworld: { NonOTGWorldType: normal }
            """).map(WorldPresetConfigLoader::fromYamlString).toList();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "sky_lands | Sky",
        "sky_lands hole | Sky and hole",
        // An entry whose preset is not installed gets no dimension.
        "sky_lands moon | Sky and missing",
        "hole | Flat hole, Normal hole",
        "sky_lands other | ''",
        // The world would have the preset Fire as its nether.
        "ice | ''",
        "'' | ''",
    })
    void theDimensionsHaveToBeTheSame(String dimensions, String expected) {
        Set<String> present = dimensions.isEmpty() ? Set.of() : Set.of(dimensions.split(" "));
        List<WorldPresetConfig> found = DimensionManager.withDimensions(WORLD_PRESETS, present, entry -> !"Missing".equals(entry.PresetFolderName));
        assertEquals(expected, String.join(", ", found.stream().map(config -> config.DisplayName).toList()));
    }
}
