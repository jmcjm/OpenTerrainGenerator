package com.pg85.otg.client.editor.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

public class OverrideResolver {

    private static final Logger LOG = LoggerFactory.getLogger(OverrideResolver.class);

    /**
     * The values to write, and for each property whose value the overrides changed, the group or groups that
     * decided it.
     */
    public record Resolution(List<PropertyValue> values, Map<String, String> changedBy) {}

    private record Resolved(String value, String groups) {}

    public static Resolution resolve(
            List<PropertyValue> templateProperties,
            String biomeName,
            List<BiomeGroupData> allGroups,
            Map<String, Map<String, GroupOverrideStore.GroupPropertyOverride>> overrides,
            Map<String, PropertyDefinition> definitions) {

        List<BiomeGroupData> relevantGroups = allGroups.stream()
            .filter(g -> !g.isDeleted() && g.getBiomes().contains(biomeName))
            .collect(Collectors.toList());

        List<PropertyValue> resolved = deepCopy(templateProperties);
        Map<String, String> changedBy = new LinkedHashMap<>();
        if (relevantGroups.isEmpty()) {
            return new Resolution(resolved, changedBy);
        }

        for (PropertyValue pv : resolved) {
            String propName = pv.getDefinition().name();
            Resolved r = resolveProperty(propName, pv.getValue(), relevantGroups, overrides, definitions);
            if (r != null && !Objects.equals(r.value(), pv.getValue())) {
                pv.setValue(r.value());
                changedBy.put(propName, r.groups());
            }
        }

        return new Resolution(resolved, changedBy);
    }

    private static Resolved resolveProperty(
            String propName,
            String templateValue,
            List<BiomeGroupData> relevantGroups,
            Map<String, Map<String, GroupOverrideStore.GroupPropertyOverride>> overrides,
            Map<String, PropertyDefinition> definitions) {

        BiomeGroupData opvGroup = null;
        boolean anyOverride = false;
        for (BiomeGroupData group : relevantGroups) {
            var prop = override(overrides, group, propName);
            if (prop == null) continue;
            anyOverride = true;
            if (prop.opv()) {
                opvGroup = group;
            }
        }
        if (!anyOverride) return null;

        if (opvGroup != null) {
            return new Resolved(override(overrides, opvGroup, propName).value(), opvGroup.getName());
        }

        PropertyDefinition def = definitions.get(propName);
        boolean isList = def != null && def.type() == PropertyType.STRING_LIST;

        String result = templateValue;
        List<String> deciding = new ArrayList<>();
        for (BiomeGroupData group : relevantGroups) {
            var prop = override(overrides, group, propName);
            if (prop == null || prop.value() == null) continue;
            if (isList && prop.merge()) {
                String merged = mergeList(result, prop.value());
                if (!Objects.equals(merged, result)) deciding.add(group.getName());
                result = merged;
            } else {
                result = prop.value();
                deciding.clear();
                deciding.add(group.getName());
            }
        }
        return new Resolved(result, String.join(", ", deciding));
    }

    private static GroupOverrideStore.GroupPropertyOverride override(
            Map<String, Map<String, GroupOverrideStore.GroupPropertyOverride>> overrides,
            BiomeGroupData group, String propName) {
        var groupOverrides = overrides.get(group.getName());
        if (groupOverrides == null) return null;
        var prop = groupOverrides.get(propName);
        return prop != null && prop.override() ? prop : null;
    }

    /**
     * Adds the items of {@code addition} that {@code list} lacks. The .bc written by the last Save already holds the
     * merged items, so appending them blindly would repeat them on every Save.
     */
    static String mergeList(String list, String addition) {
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

    private static List<PropertyValue> deepCopy(List<PropertyValue> properties) {
        // The copies keep their dirty flag: ConfigWriter writes only dirty values, so the user's edits must stay marked
        List<PropertyValue> copy = new ArrayList<>(properties.size());
        for (PropertyValue pv : properties) {
            copy.add(pv.copy());
        }
        return copy;
    }
}
