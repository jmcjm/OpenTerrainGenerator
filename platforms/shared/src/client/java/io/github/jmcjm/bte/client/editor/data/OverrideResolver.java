package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.GroupPropertyOverride;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.Source;

import org.jspecify.annotations.Nullable;

import java.util.*;

/** Works out what a setting of a biome is, from its own value and those of its groups. */
public final class OverrideResolver {

    /**
     * @param value   what Save writes into the biome
     * @param choices the places the value can come from; only OWN when no group sets it
     * @param groups  the groups whose value is used
     * @param inFile  what the file of the biome has as long as Save has not written the value, or null
     */
    public record Resolved(String value, Source source, List<Source> choices, List<String> groups, @Nullable String inFile) {
        Resolved(String value, Source source, List<Source> choices, List<String> groups) {
            this(value, source, choices, groups, null);
        }

        Resolved waiting(String inFile) {
            return new Resolved(value, source, choices, groups, inFile);
        }
    }

    private OverrideResolver() {}

    /** @param choice what the user chose for this biome, or null */
    static Resolved resolve(PropertyDefinition definition, String own, List<BiomeGroupData> groupsOfBiome,
                            GroupOverrideStore store, Source choice) {
        Map<String, GroupPropertyOverride> values = groupValues(definition.name(), groupsOfBiome, store);
        boolean isList = definition.type() == PropertyType.STRING_LIST;
        Source source = source(values, isList, choice);
        List<Source> choices = values.isEmpty() ? List.of(Source.OWN)
            : isList ? List.of(Source.values()) : List.of(Source.OWN, Source.GROUP);
        if (source == Source.OWN) return new Resolved(own, source, choices, List.of());

        String result = null;
        List<String> deciding = new ArrayList<>();
        for (var entry : values.entrySet()) {
            boolean adds = isList && entry.getValue().merge() && !entry.getValue().opv() && result != null;
            if (!adds) deciding.clear();
            result = adds ? mergeList(result, entry.getValue().value()) : entry.getValue().value();
            deciding.add(entry.getKey());
        }
        return new Resolved(source == Source.BOTH ? mergeList(own, result) : result, source, choices, List.copyOf(deciding));
    }

    /** Everything that decides about the value apart from the own one; equal rules give equal values. */
    static Object rule(PropertyDefinition definition, List<BiomeGroupData> groupsOfBiome, GroupOverrideStore store, Source choice) {
        Map<String, GroupPropertyOverride> values = groupValues(definition.name(), groupsOfBiome, store);
        Source source = source(values, definition.type() == PropertyType.STRING_LIST, choice);
        if (source == Source.OWN) return source;
        return List.of(source, List.copyOf(values.values()));
    }

    /** A biome takes the value of its group, and adds a list when no group replaces it. */
    static Source usualSource(PropertyDefinition definition, List<BiomeGroupData> groupsOfBiome, GroupOverrideStore store) {
        return source(groupValues(definition.name(), groupsOfBiome, store), definition.type() == PropertyType.STRING_LIST, null);
    }

    private static Source source(Map<String, GroupPropertyOverride> values, boolean isList, Source choice) {
        if (values.isEmpty()) return Source.OWN;
        if (choice != null) return choice == Source.BOTH && !isList ? Source.GROUP : choice;
        return isList && values.values().stream().allMatch(value -> value.merge() && !value.opv()) ? Source.BOTH : Source.GROUP;
    }

    /** By group, in the order of the file; only the last OPV entry when there is one. */
    private static Map<String, GroupPropertyOverride> groupValues(String setting, List<BiomeGroupData> groupsOfBiome, GroupOverrideStore store) {
        Map<String, GroupPropertyOverride> values = new LinkedHashMap<>();
        for (BiomeGroupData group : groupsOfBiome) {
            GroupPropertyOverride value = store.ofGroup(group.getName()).get(setting);
            if (value == null || !value.override() || value.value() == null) continue;
            if (value.opv()) values.clear();
            else if (values.values().stream().anyMatch(GroupPropertyOverride::opv)) continue;
            values.put(group.getName(), value);
        }
        return values;
    }

    /**
     * Adds the items of {@code addition} that {@code list} lacks. The .bc written by the last Save already holds the
     * merged items, so appending them blindly would repeat them on every Save.
     */
    private static String mergeList(String list, String addition) {
        Set<String> present = new HashSet<>(items(list));
        List<String> missing = new ArrayList<>();
        for (String item : items(addition)) {
            if (present.add(item)) missing.add(item);
        }
        if (missing.isEmpty()) return list;
        String joined = String.join(", ", missing);
        return list == null || list.isBlank() ? joined : list + ", " + joined;
    }

    private static List<String> items(String list) {
        if (list == null) return List.of();
        return Arrays.stream(list.split(",")).map(String::trim).filter(item -> !item.isEmpty()).toList();
    }
}
