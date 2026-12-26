package com.pg85.otg.client.editor.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

public class ConfigLoader {

    private static final Logger LOG = LoggerFactory.getLogger(ConfigLoader.class);

    public record LoadResult(
        List<PropertyValue> properties,
        List<String> rawLines,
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

    /** The line of each key by {@code keyOf}. OTG uses the last line of a key that stands there twice. */
    static Map<String, Integer> lineOfKey(List<String> lines, Function<String, String> keyOf) {
        Map<String, Integer> lineOfKey = new HashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            String key = keyOf.apply(lines.get(i).trim());
            if (key != null) lineOfKey.put(key, i);
        }
        return lineOfKey;
    }

    /**
     * The resource lines that are in a biome file now, none if it cannot be read. Call it for an open biome after every
     * preset reload: depending on SettingsMode, OTG writes the lines anew and in another order.
     */
    public static List<ResourceEntry> loadResources(Path biomeFile) {
        try (var lines = Files.lines(biomeFile)) {
            return lines.map(String::trim).filter(ConfigLoader::isResourceLine).map(ResourceEntry::new).toList();
        } catch (IOException | UncheckedIOException e) {
            LOG.error("Failed to read config file: {}", biomeFile, e);
            return List.of();
        }
    }

    public static LoadResult load(Path iniPath, Map<String, PropertyDefinition> definitions) {
        List<String> lines;
        try {
            lines = Files.readAllLines(iniPath);
        } catch (IOException e) {
            LOG.error("Failed to read config file: {}", iniPath, e);
            return null;
        }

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

        LOG.info("Loaded {} properties from {}", propertyMap.size(), iniPath.getFileName());
        return new LoadResult(new ArrayList<>(propertyMap.values()), lines, resourceQueueLines);
    }
}
