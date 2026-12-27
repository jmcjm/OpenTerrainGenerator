package io.github.jmcjm.bte.client.editor.data;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A biome that is open in the editor: its settings and its resource lines, with the edits that are not saved yet. */
public final class BiomeDocument {

    private final BiomeFileScanner.BiomeEntry biome;
    private final List<PropertyValue> properties;
    private List<ResourceEntry> resources;
    private List<String> savedLines;

    BiomeDocument(BiomeFileScanner.BiomeEntry biome, List<PropertyValue> properties, List<ResourceEntry> resources) {
        this.biome = biome;
        this.properties = properties;
        this.resources = resources;
        this.savedLines = lines();
    }

    public BiomeFileScanner.BiomeEntry getBiome() { return biome; }
    public String getName() { return biome.name(); }
    public List<PropertyValue> getProperties() { return properties; }
    /** With the deleted ones: Save needs them to know which lines of the file go. */
    public List<ResourceEntry> getResources() { return resources; }
    public void setResources(List<ResourceEntry> resources) { this.resources = resources; }

    public boolean hasChangedResources() {
        return !lines().equals(savedLines);
    }

    /** How many lines were added, taken out or changed; one when they only stand in another order. Biomes can have 20,000 lines. */
    int changedLines() {
        if (!hasChangedResources()) return 0;
        Map<String, Integer> count = new HashMap<>();
        lines().forEach(line -> count.merge(line, 1, Integer::sum));
        savedLines.forEach(line -> count.merge(line, -1, Integer::sum));
        int added = count.values().stream().filter(number -> number > 0).mapToInt(number -> number).sum();
        int gone = -count.values().stream().filter(number -> number < 0).mapToInt(number -> number).sum();
        return Math.max(1, Math.max(added, gone));
    }

    /** The document for the file as it is now, with the settings of this one. What was made from the old lines no longer fits. */
    BiomeDocument withLinesOfFile() throws IOException {
        return new BiomeDocument(biome, properties, new ArrayList<>(ConfigLoader.loadResources(biome.path())));
    }

    private List<String> lines() {
        return resources.stream().filter(entry -> !entry.isDeleted()).map(ResourceEntry::getLine).toList();
    }
}
