package io.github.jmcjm.bte.config.settings.preset;

import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.util.Color;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class VisualSettings extends ConfigSection {
    public static final Setting<Color> PRESET_FOG_COLOR = Settings.colorSetting(
            "WorldFog", "0xC0D8FF",
            t -> ((VisualSettings) t).getFogColor(),
            "Color of the distance fog, can be overridden per biome."
    );

    private final Color fogColor;

    @Override
    public String getSectionName() {
        return "Visual Settings";
    }
}