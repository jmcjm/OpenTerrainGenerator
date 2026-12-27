package io.github.jmcjm.bte.presets;

import java.nio.file.Path;

/** The picture of a preset for the editor: {@code banner.png} in a DimensionPreset, {@code MyWorld.banner.png} beside {@code MyWorld.yaml}. */
public final class PresetBanner {
    private static final String DIMENSION_BANNER = "banner.png";
    /** In jars the banners of WorldPresets have a folder of their own: OTG up to 0.10 takes every file beside the YAMLs for one. */
    static final String JAR_FOLDER = "banners";

    private PresetBanner() {
    }

    /** @param preset the folder of a DimensionPreset or the file of a WorldPreset */
    public static Path of(Path preset, boolean isWorldPreset) {
        return isWorldPreset ? preset.resolveSibling(withoutEnding(preset.getFileName().toString()) + "." + DIMENSION_BANNER) : preset.resolve(DIMENSION_BANNER);
    }

    /** The name in {@link #JAR_FOLDER}. */
    static String nameInJar(String worldPreset) {
        return withoutEnding(worldPreset) + ".png";
    }

    private static String withoutEnding(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}
