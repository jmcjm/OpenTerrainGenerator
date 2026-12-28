package io.github.jmcjm.bte.shared.time;

import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeGroupsTest {

    /** The first dimension of a group brings its time, so the order counts. */
    @Test
    void readsTheGroupsOfAWorldPreset() {
        var world = WorldPresetConfigLoader.fromYamlString("""
            DisplayName: Groups
            Dimensions:
              - { PresetFolderName: Sky Lands, TimeGroup: surface }
              - { DimensionName: hole, NonOTGWorldType: flat, TimeGroup: " deep " }
              - { PresetFolderName: Moon }
              - { PresetFolderName: Mars, TimeGroup: "" }
              - { PresetFolderName: Caves, TimeGroup: deep }
            End: { TimeGroup: surface }
            Nether: { TimeGroup: deep }
            Overworld: { NonOTGWorldType: normal, TimeGroup: surface }
            """);
        String groups = TimeGroups.members(world).entrySet().stream()
            .map(group -> group.getKey() + ": " + group.getValue().stream().map(key -> key.identifier().toString()).collect(Collectors.joining(" ")))
            .collect(Collectors.joining(", "));
        assertEquals("surface: minecraft:overworld minecraft:the_end bte:sky_lands, deep: minecraft:the_nether bte:hole bte:caves", groups);
    }
}
