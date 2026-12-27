package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.preview.biome.PreviewRegistries;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PresetReloader {

    /** The preset configs at the last reload by folder, or null if they are not known. */
    private static Map<String, String> configs;

    private PresetReloader() {}

    public static void reload() {
        var engine = BTE.getEngine();
        if (engine != null) {
            if (!isWorldOpen()) {
                engine.getCustomObjectManager().reloadChangedFiles();
            }
            engine.getDimensionPresetLoader().loadDimensionPresetsFromDisk();
            // They take seconds to load, and saving a biome does not change them.
            Map<String, String> before = configs;
            configs = readConfigs(engine.getDimensionPresetLoader().getAllDimensionPresets());
            if (configs == null || !configs.equals(before)) {
                PreviewRegistries.forget();
            }
        }
    }

    private static Map<String, String> readConfigs(List<DimensionPreset> presets) {
        Map<String, String> texts = new HashMap<>();
        try {
            for (DimensionPreset preset : presets) {
                Path file = preset.getFolder().resolve(Constants.DIMENSION_PRESET_CONFIG_FILE);
                Path legacy = preset.getFolder().resolve(Constants.LEGACY_WORLD_CONFIG_FILE);
                texts.put(preset.getFolderName(), Files.readString(Files.exists(file) ? file : legacy));
            }
            return texts;
        } catch (IOException e) {
            return null;
        }
    }

    /** An open world keeps the custom objects it has loaded, so that they do not change halfway. */
    public static boolean isWorldOpen() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.getSingleplayerServer() != null;
    }
}
