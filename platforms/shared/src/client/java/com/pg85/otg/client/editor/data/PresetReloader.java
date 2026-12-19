package com.pg85.otg.client.editor.data;

import com.pg85.otg.OTG;

public final class PresetReloader {

    private PresetReloader() {}

    public static void reload() {
        var engine = OTG.getEngine();
        if (engine != null) {
            engine.getDimensionPresetLoader().loadDimensionPresetsFromDisk();
        }
    }
}
