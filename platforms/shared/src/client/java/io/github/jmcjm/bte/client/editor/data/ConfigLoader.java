package io.github.jmcjm.bte.client.editor.data;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

public class ConfigLoader {

    public record LoadResult(
        List<PropertyValue> properties,
        List<String> resourceQueueLines
    ) {}

    /** Whether a trimmed line is a resource and not a property, by the rule of FileSettingsReader: which of ( and : comes first. */
    static boolean isResourceLine(String trimmed) {
        int bracket = trimmed.indexOf('('), colon = trimmed.indexOf(':');
        return bracket >= 0 && (colon < 0 || bracket < colon) && !trimmed.startsWith("#") && !trimmed.startsWith("<");
    }

    /** The key of a trimmed {@code Key: Value} line, or null for any other line. */
    static String propertyKey(String trimmed) {
        if (trimmed.startsWith("#") || trimmed.startsWith("<") || !trimmed.contains(":") || isResourceLine(trimmed)) return null;
        return trimmed.substring(0, trimmed.indexOf(':')).trim();
    }

    /** The line of each key by {@code keyOf}. BTE uses the last line of a key that stands there twice. */
    static Map<String, Integer> lineOfKey(List<String> lines, Function<String, String> keyOf) {
        Map<String, Integer> lineOfKey = new HashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            String key = keyOf.apply(lines.get(i).trim());
            if (key != null) lineOfKey.put(key, i);
        }
        return lineOfKey;
    }

    /**
     * The resource lines that are in a biome file now. Call it for an open biome after every preset reload: depending on
     * SettingsMode, BTE writes the lines anew and in another order.
     */
    public static List<ResourceEntry> loadResources(Path biomeFile) throws IOException {
        return Files.readAllLines(biomeFile).stream().map(String::trim).filter(ConfigLoader::isResourceLine).map(ResourceEntry::new).toList();
    }

    /** Reads a biome file. */
    public static LoadResult load(Path file, Map<String, PropertyDefinition> definitions) throws IOException {
        List<String> lines = Files.readAllLines(file);

        Map<String, PropertyValue> propertyMap = new LinkedHashMap<>();
        List<String> resourceQueueLines = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("<")) continue;
            if (isResourceLine(trimmed)) {
                resourceQueueLines.add(trimmed);
                continue;
            }

            int colonIdx = trimmed.indexOf(':');
            if (colonIdx < 0) continue;

            String key = trimmed.substring(0, colonIdx).trim();
            String value = trimmed.substring(colonIdx + 1).trim();

            PropertyDefinition def = definitions.get(key);
            if (def == null) {
                def = new PropertyDefinition(key, PropertyType.STRING, PropertyCategory.UNCATEGORIZED,
                    value, null, null, null, null);
            }

            propertyMap.put(key, new PropertyValue(def, value));
        }

        for (var entry : definitions.entrySet()) {
            if (!propertyMap.containsKey(entry.getKey())) {
                PropertyDefinition def = entry.getValue();
                propertyMap.put(def.name(), new PropertyValue(def, def.defaultValue()));
            }
        }

        return new LoadResult(new ArrayList<>(propertyMap.values()), resourceQueueLines);
    }
}
