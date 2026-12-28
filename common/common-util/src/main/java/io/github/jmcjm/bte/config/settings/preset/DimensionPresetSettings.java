package io.github.jmcjm.bte.config.settings.preset;

import io.github.jmcjm.bte.config.ConfigFile;
import io.github.jmcjm.bte.config.io.KeptSettingTexts;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import lombok.Getter;

/**
 * DimensionPresetConfig.ini classes
 * <p>
 * DimensionPresetSettings defines anything that's used/exposed between projects.
 * DimensionPresetConfig contains only fields/methods used for io/serialisation/instantiation.
 * <p>
 * DimensionPresetConfig should be used only in common-core and platform-specific layers, when reading/writing settings on app start.
 * DimensionPresetSettings should be used wherever settings are used in code.
 */
@Getter
public abstract class DimensionPresetSettings implements ConfigFile {
	/* This class is a container for all settings at the preset level
	* In order to add a new setting, there are four steps:
	* 1. Add a field to one of the classes below
	* 2. Add a public static setting to the class, including a getter and a description
	* 3. Add the setting to the builder of the class
	* 4. Add the setting to the write method of the class
	* 4a. If the class has no write method yet, add it to the DimensionPresetWriter directly in the appropriate section
	 */
	protected GameRuleSettings gameRuleSettings;
	protected StructureSettings structureSettings;
	protected CarverSettings carverSettings;
	protected SpawnSettings spawnSettings;
	protected PortalSettings portalSettings;
	protected DimensionSettings dimensionSettings;
	protected DimensionTravelSettings dimensionTravelSettings;
	protected PlayerRuleSettings playerRuleSettings;
	protected GenerationSettings generationSettings;
    protected TerrainSettings terrainSettings;
    protected NoiseCaveSettings noiseCaveSettings;
	protected ImageSettings imageSettings;
	protected VisualSettings visualSettings;
	protected DimensionPresetInfo presetInfo;
	protected ResourceSettings resourceSettings;
	protected BlockSettings blockSettings;
	private final String configName;
	private final KeptSettingTexts keptSettingTexts;
	private BTEWorldInfo bteWorldInfo = null;

    protected DimensionPresetSettings(String configName, KeptSettingTexts keptSettingTexts) {
        this.configName = configName;
        this.keptSettingTexts = keptSettingTexts;
    }

	@Override
	public String getConfigName() {
		return configName;
	}

	public BTEWorldInfo getWorldInfo() {
		if (bteWorldInfo == null) {
            switch (dimensionSettings.getDimensionType()) {
                case NETHER, END -> bteWorldInfo = new BTEWorldInfo(0, 127);
                case OVERWORLD, OTG -> bteWorldInfo = new BTEWorldInfo(-64, 319);
                default -> {
					int maxY = dimensionSettings.getMinY() + dimensionSettings.getHeight() - 1;
					return bteWorldInfo = new BTEWorldInfo(dimensionSettings.getMinY(), maxY);
				}
            }
		}
		return bteWorldInfo;
	}
}
