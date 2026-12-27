package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.util.function.Function;

/**
 * Reads and writes a material. Materials are read using
 * {@link BTE#readMaterial(String)} and written using
 * {@link LocalMaterialData#toString()}.
 *
 */
public class MaterialSetting extends Setting<LocalMaterialData>
{
	private final String defaultValue;
	private boolean processedMaterial = false;
	private LocalMaterialData defaultMaterial;

	public MaterialSetting(String name, String defaultValue)
	{
		super(name);
		this.defaultValue = defaultValue;
	}

	public MaterialSetting(String name, String defaultValue, Function<ConfigSection, LocalMaterialData> getter, String ...comments)
	{
		super(name, getter, comments);
		this.defaultValue = defaultValue;
	}

	@Override
	public LocalMaterialData getDefaultValue()
	{		
		if(!processedMaterial)
		{
			processedMaterial = true;
			try {
				defaultMaterial = BTEMaterialReader.get().readMaterial(defaultValue);
			} catch (InvalidConfigException e) {
				BTELog.error(LogCategory.CONFIGS, "Failed to read default material: {}", e.getMessage());
			}
		}
		return defaultMaterial;
	}

	@Override
	public LocalMaterialData read(String string) throws InvalidConfigException
	{
		return BTEMaterialReader.get().readMaterial(string);
	}

	@Override
	public String getTypeAsString() {
		return "string";
	}
}
