package com.pg85.otg.client.editor.data;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OverrideResolverTest {

    // Every Biome Editor Save resolves the overrides against the value it read from the .bc, which already holds what
    // the last Save merged in.
    @Test
    void mergeOverrideAddsItsItemsOnlyOnce() {
        PropertyDefinition tags = new PropertyDefinition("BiomeTags", PropertyType.STRING_LIST, PropertyCategory.WORLD,
            "", null, null, List.of(), null);
        List<BiomeGroupData> groups = List.of(new BiomeGroupData("Hot", 1, 50, List.of("Desert"), 0, 1));
        var overrides = Map.of("Hot", Map.of("BiomeTags",
            new GroupOverrideStore.GroupPropertyOverride("hot, sandy", true, true, false)));
        Map<String, PropertyDefinition> definitions = Map.of("BiomeTags", tags);

        List<PropertyValue> read = List.of(new PropertyValue(tags, "dry"));
        String firstSave = OverrideResolver.resolve(read, "Desert", groups, overrides, definitions)
            .values().get(0).getValue();
        List<PropertyValue> reread = List.of(new PropertyValue(tags, firstSave));
        String secondSave = OverrideResolver.resolve(reread, "Desert", groups, overrides, definitions)
            .values().get(0).getValue();

        assertEquals("dry, hot, sandy", firstSave);
        assertEquals("dry, hot, sandy", secondSave);
    }
}
