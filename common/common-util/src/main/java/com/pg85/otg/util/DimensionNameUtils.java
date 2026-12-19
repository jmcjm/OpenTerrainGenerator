package com.pg85.otg.util;

import java.util.Locale;

public final class DimensionNameUtils {

    private DimensionNameUtils() {}

    /**
     * Lowercase, spaces and any other character outside {@code [a-z0-9_.-]} to underscores, so the result
     * is always a valid ResourceLocation path ("My Preset!" becomes "my_preset_").
     */
    public static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        return name.toLowerCase(Locale.ROOT).replace(" ", "_").replaceAll("[^a-z0-9_.-]", "_");
    }

    public static String normalizeColor(String color) {
        return color == null ? "default" : color.toLowerCase().trim();
    }
}
