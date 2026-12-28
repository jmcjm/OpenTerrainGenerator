package io.github.jmcjm.bte.config.settings.preset;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settingtype.OptionalIntSetting;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import lombok.Builder;
import lombok.Getter;

import java.util.OptionalInt;

/** Falling and climbing into another dimension. */
@Builder
@Getter
public class DimensionTravelSettings extends ConfigSection {
    private final String dimensionBelow;
    private final String dimensionAbove;
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private final OptionalInt dimensionBelowHeight;
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private final OptionalInt dimensionAboveHeight;

    public static final Setting<String> DIMENSION_BELOW = Settings.stringSetting(
            "DimensionBelow", "",
            t -> ((DimensionTravelSettings) t).getDimensionBelow(),
            "Players who fall below DimensionBelowHeight arrive at the top of this dimension. Empty: nothing happens.",
            "Either the name of a preset, such as Skylands, or the id of a dimension, such as bte:skylands or minecraft:overworld."
    );
    public static final Setting<String> DIMENSION_ABOVE = Settings.stringSetting(
            "DimensionAbove", "",
            t -> ((DimensionTravelSettings) t).getDimensionAbove(),
            "Players who get above DimensionAboveHeight arrive on the ground of this dimension. Empty: nothing happens.",
            "The name of a preset or the id of a dimension, as for DimensionBelow."
    );
    public static final Setting<OptionalInt> DIMENSION_BELOW_HEIGHT = new OptionalIntSetting(
            "DimensionBelowHeight", -999999, 999999,
            t -> ((DimensionTravelSettings) t).getDimensionBelowHeight(),
            "The height for DimensionBelow. Empty: the bottom of this dimension, which is its MinY."
    );
    public static final Setting<OptionalInt> DIMENSION_ABOVE_HEIGHT = new OptionalIntSetting(
            "DimensionAboveHeight", -999999, 999999,
            t -> ((DimensionTravelSettings) t).getDimensionAboveHeight(),
            "The height for DimensionAbove. Empty: the top of this dimension, which is its MinY plus its Height."
    );

    public static DimensionTravelSettings getDimensionTravelSettings(SettingsMap reader) {
        return builder()
                .dimensionBelow(reader.getSetting(DIMENSION_BELOW))
                .dimensionAbove(reader.getSetting(DIMENSION_ABOVE))
                .dimensionBelowHeight(reader.getSetting(DIMENSION_BELOW_HEIGHT))
                .dimensionAboveHeight(reader.getSetting(DIMENSION_ABOVE_HEIGHT))
                .build();
    }

    public void writeSettings(SettingsMap writer) {
        writer.putSetting(DIMENSION_BELOW, this);
        writer.putSetting(DIMENSION_ABOVE, this);
        writer.putSetting(DIMENSION_BELOW_HEIGHT, this);
        writer.putSetting(DIMENSION_ABOVE_HEIGHT, this);
    }

    @Override
    public String getSectionName() {
        return "Dimension Travel Settings";
    }
}
