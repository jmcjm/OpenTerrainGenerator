package io.github.jmcjm.bte.shared.tags;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagLoader;

import java.util.List;
import java.util.Map;

/**
 * The biome tag files of the last datapack load, as {@link TagLoader#load} read them: entries,
 * nested tag references and (on NeoForge) removals, before they were flattened into the registry.
 */
public final class BiomeTagDefinitions {

    private static final String BIOME_TAG_DIRECTORY = Registries.tagsDirPath(Registries.BIOME);

    private static volatile Map<Identifier, List<TagLoader.EntryWithSource>> definitions = Map.of();

    private BiomeTagDefinitions() {}

    public static void capture(String directory, Map<Identifier, List<TagLoader.EntryWithSource>> loaded) {
        if (BIOME_TAG_DIRECTORY.equals(directory) && loaded != null) {
            definitions = Map.copyOf(loaded);
        }
    }

    public static Map<Identifier, List<TagLoader.EntryWithSource>> get() {
        return definitions;
    }

    static String directory() {
        return BIOME_TAG_DIRECTORY;
    }
}
