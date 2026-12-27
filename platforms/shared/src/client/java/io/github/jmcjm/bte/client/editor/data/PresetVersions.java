package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.presets.PresetPacker;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Writes MajorVersion and MinorVersion into the configs of DimensionPresets and the YAML of WorldPresets. */
public final class PresetVersions {

    private PresetVersions() {}

    /** Changes no file when one of the presets needs the author. */
    public static void write(List<PresetPacker.Outdated> presets) throws PresetPacker.PackException, IOException {
        Map<Path, byte[]> contents = new LinkedHashMap<>();
        for (var outdated : presets) {
            // A link stays a link.
            Path config = outdated.preset().config().toRealPath();
            if (!Files.isWritable(config)) throw new AccessDeniedException(config.toString());
            contents.put(config, PresetPacker.withVersion(outdated.preset(), outdated.major(), outdated.minor()));
        }
        for (var file : contents.entrySet()) ConfigWriter.writeReplacing(file.getKey(), file.getValue());
    }
}
