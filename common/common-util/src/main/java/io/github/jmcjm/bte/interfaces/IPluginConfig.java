package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.constants.settings.ConfigMode;
import io.github.jmcjm.bte.constants.settings.LogLevels;

/**
 * BTE.ini / PluginConfig classes
 * 
 * IPluginConfig defines anything that's used/exposed between projects.
 * PluginConfigBase implements anything needed for IPresetConfig. 
 * PluginConfig contains only fields/methods used for io/serialisation/instantiation.
 * 
 * PluginConfig should be used only in common-core and platform-specific layers, when reading/writing settings on app start.
 * IPluginConfig should be used wherever settings are used in code.
 */
public interface IPluginConfig
{
	LogLevels getLogLevel();
	int getMaxWorkerThreads();
	boolean getDeveloperModeEnabled();
	boolean logCustomObjects();
	boolean logStructurePlotting();
	boolean logConfigs();
	boolean logPerformance();
	boolean logDecoration();
	boolean logBiomeRegistry();
	boolean getDecorationEnabled();
	boolean getDistantHorizonsTerrain();
	boolean logMobs();
	String logPresets();
	ConfigMode getSettingsMode();
}
