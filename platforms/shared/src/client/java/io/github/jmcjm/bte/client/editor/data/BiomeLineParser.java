package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeResourcesManager;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Reads single lines of a biome file with the parser of worldgen. */
public final class BiomeLineParser {

    private final String biomeName;
    private final Path biomeFile;
    private final CustomStructureType structureType;
    private final BiomeSettings holder;
    private final BiomeResourcesManager resources;
    // The parser logs every line it cannot read, so each text is read once.
    private final Map<String, Optional<ConfigFunction<BiomeSettings>>> parsed = new HashMap<>();

    public BiomeLineParser(String biomeName, Path biomeFile, DimensionPresetConfig preset) {
        this.biomeName = biomeName;
        this.biomeFile = biomeFile;
        this.structureType = preset.getResourceSettings().getCustomStructureType();
        this.holder = new BiomeConfig(new SimpleSettingsMap(biomeName, biomeFile), preset);
        this.resources = new BiomeResourcesManager(preset.getWorldInfo());
    }

    public CustomStructureType structureType() { return structureType; }

    /** The resource in the line, an ErroredFunction if BTE cannot read it, or null if the line holds no resource. */
    public ConfigFunction<BiomeSettings> parse(String line) {
        return parsed.computeIfAbsent(line, text -> FileSettingsReader.read(biomeName, biomeFile, List.of(text))
            .getConfigFunctions(holder, resources).stream().findFirst()).orElse(null);
    }

    /** The resource in the line if it is of a kind that names objects, also when BTE cannot read it. */
    ConfigFunction<BiomeSettings> parseObjectLine(ResourceEntry entry) {
        ConfigFunction<BiomeSettings> function = parse(entry.getLine());
        if (function instanceof IObjectNamingResource) return function;
        boolean broken = function instanceof ErroredFunction<?> && namesObjects(entry.getFunctionName());
        return broken ? function : null;
    }

    private static boolean namesObjects(String functionName) {
        String wanted = functionName.trim().toLowerCase(Locale.ROOT);
        return BiomeConfig.RESOURCE_QUEUE_RESOURCES.entrySet().stream()
            .anyMatch(e -> e.getKey().toLowerCase(Locale.ROOT).equals(wanted) && IObjectNamingResource.class.isAssignableFrom(e.getValue()));
    }
}
