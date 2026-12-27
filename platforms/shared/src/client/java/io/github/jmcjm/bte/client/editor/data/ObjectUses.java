package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner.BiomeEntry;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Which objects the biomes of a preset name in their files. */
public final class ObjectUses {

    private static final Logger LOG = LoggerFactory.getLogger(ObjectUses.class);

    private final Map<String, Set<String>> objectsByBiome = new HashMap<>();
    private final DimensionPresetConfig preset;

    private ObjectUses(DimensionPresetConfig preset) {
        this.preset = preset;
    }

    /** Reads all files, so not on the render thread. */
    public static ObjectUses read(List<BiomeEntry> biomes, DimensionPresetConfig preset) {
        ObjectUses uses = new ObjectUses(preset);
        for (BiomeEntry biome : biomes) {
            ConfigText text;
            try {
                text = ConfigText.read(biome.path());
            } catch (IOException e) {
                LOG.warn("Could not read {}", biome.path(), e);
                continue;
            }
            List<ResourceEntry> lines = IntStream.range(0, text.size()).mapToObj(text::trimmed)
                .filter(ConfigLoader::isResourceLine).map(ResourceEntry::new).toList();
            uses.objectsByBiome.put(biome.name(), uses.objects(biome, lines));
        }
        return uses;
    }

    private Set<String> objects(BiomeEntry biome, List<ResourceEntry> lines) {
        return BiomeObjects.read(lines, new BiomeLineParser(biome.name(), biome.path(), preset)).stream()
            .flatMap(line -> line.objects().stream()).map(object -> object.name().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    /** The names of the biomes with this object, in the order of the preset; unsaved edits count. */
    public List<String> biomesWith(String object, PresetWorkspace workspace) {
        String wanted = object.toLowerCase(Locale.ROOT);
        return workspace.getBiomes().stream().filter(biome -> {
            BiomeDocument edited = workspace.changedDocument(biome);
            return (edited != null ? objects(biome, edited.getResources()) : objectsByBiome.getOrDefault(biome.name(), Set.of())).contains(wanted);
        }).map(BiomeEntry::name).toList();
    }
}
