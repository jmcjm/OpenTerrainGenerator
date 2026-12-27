package io.github.jmcjm.bte.config;

import io.github.jmcjm.bte.config.io.KeptSettingTexts;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Abstract base class for all configuration files. Configuration files read
 * the desired settings from a {@link SettingsMap}, and can then write the
 * settings back to such a map.
 *
 */
public interface ConfigFile
{
	/**
	 * Gets the name of this config file. For biomes, this is the biome name, for presets it's the preset folder name, etc.
	 * @return The name of this config file.
	 */
	String getConfigName();

	/**
	 * Gets the path of this config file. For biomes, this is the path to the biome file, for presets it's the path to the preset file, etc.
	 * @return The path of this config file.
	 */
	Path getConfigPath();

	/**
	 * Gets all settings of this config file.
	 * @return All settings.
	 */
	default SettingsMap getSettingsAsMap()
	{
		SettingsMap settingsMap = new SimpleSettingsMap(getConfigName(), getConfigPath(), getKeptSettingTexts());
		writeConfigSettings(settingsMap);
		return settingsMap;
	}

	/**
	 * The texts kept by the read this config was built from, see {@link KeptSettingTexts}.
	 */
	default KeptSettingTexts getKeptSettingTexts()
	{
		return new KeptSettingTexts();
	}

	/**
	 * Methods that subclasses must override to write the actual settings.
	 * @param settingsMap The map to write the settings to.
	 */
	void writeConfigSettings(SettingsMap settingsMap);

	/**
	 * rewrite configs in old formats to the modern format, so that they can be read.
	 *
	 * @param reader The settings reader.
	 */
	void renameOldSettings(SettingsMap reader);

	static List<String> filterBiomes(List<String> biomes, List<String> customBiomes)
	{
		ArrayList<String> output = new ArrayList<String>();

		for (String key : biomes)
		{
			key = key.trim();
			if (customBiomes.contains(key))
			{
				output.add(key);
				continue;
			}
		}
		return output;
	}
}
