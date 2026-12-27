package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class IdentitySettings extends ConfigSection {
    private final String biomeName;
    private final String displayName;
    private final String vanillaBiome;
    private final String registryPath;
    private final boolean isTemplateForBiome;

    @Override
    public String getSectionName() {
        return "Biome Identity Settings";
    }

    public static final Setting<String> DISPLAY_NAME = Settings.stringSetting(
            "DisplayName",
            "",
            t -> ((IdentitySettings)t).getDisplayName(),
            "Used for generating language files, which determines what will show up in f3 and similar info screens.",
            "Defaults to the biome name if left blank."
    );

    public static final Setting<String> VANILLA_BIOME = Settings.stringSetting(
            "VanillaBiome",
            "",
            t -> ((IdentitySettings)t).getVanillaBiome(),
            "The vanilla biome this biome represents, for example minecraft:forest. Leave empty to disable.",
            "When set, the biome joins every biome tag that vanilla biome belongs to (in addition to the",
            "tags derived from BiomeDictTags) and inherits its environment attributes (environment sounds,",
            "music, gameplay flags, ambient particles, ...) and its climate settings (precipitation,",
            "temperature modifier). Values configured in this file still take precedence; for",
            "AmbientSound, MoodSound, AdditionsSound and Music an empty value inherits the vanilla",
            "biome's value and \"none\" disables it.",
            "Accepts vanilla or modded biome ids that exist in the biome registry."
    );

    public static IdentitySettings buildIdentitySettings(SettingsMap reader, DimensionPresetSettings presetSettings) {
        var builder = builder();

        builder.biomeName(reader.getName());
        builder.displayName(reader.getSetting(DISPLAY_NAME));
        builder.vanillaBiome(reader.getSetting(VANILLA_BIOME));
        if (builder.displayName.isBlank()) {
            builder.displayName(BTEBiomeResourceLocation.addSpaceToCamelCase(builder.biomeName));
        }

        builder.isTemplateForBiome(reader.getSetting(OutdatedSettings.IS_TEMPLATE_FOR_BIOME));


        String namespace = presetSettings.getPresetInfo().getRegistryName();
        String path = BTEBiomeResourceLocation.stringToPath(reader.getName()); // Remove any illegal characters

        builder.registryPath(String.format("%s:%s", namespace, path));

        return builder.build();
    }

}
