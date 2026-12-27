package io.github.jmcjm.bte.config.biome;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.biome.*;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import lombok.Getter;
import lombok.Setter;

import java.nio.file.Path;

public class BiomeTemplate extends BiomeSettings {

    public BiomeTemplate(SettingsMap reader, DimensionPresetSettings parent) {
        super(reader, parent, new BiomeResourcesManager(parent.getWorldInfo()));
        this.configPath = reader.getPath();
        this.parent = parent;
    }

    @Getter
    @Setter
    private IBiomeResourceLocation registryKey;

    @Getter
    private final Path configPath;
    private final DimensionPresetSettings parent;

    @Override
    public boolean biomeConfigsHaveReplacement() {
        throw new UnsupportedOperationException(
                "Cannot query a template for whether biome configs have replacements"
        );
    }

    @Override
    public void writeConfigSettings(SettingsMap writer) {
        writer.putSetting(Constants.ConfigVersionSetting, Constants.ConfigVersion);
        super.writeConfigSettings(writer);
    }
}
