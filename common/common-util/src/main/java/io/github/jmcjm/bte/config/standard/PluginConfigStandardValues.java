package io.github.jmcjm.bte.config.standard;

import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.constants.settings.LogLevels;

public class PluginConfigStandardValues extends Settings
{
	// Plugin Defaults
	
	public static final Setting<LogLevels> LOG_LEVEL = Settings.enumSetting("LogLevel", LogLevels.Standard);
	public static final Setting<Boolean> DECORATION_ENABLED = Settings.booleanSetting("DecorationEnabled", true);
	public static final Setting<Boolean> LOG_CUSTOM_OBJECTS = Settings.booleanSetting("LogCustomObjects", false);
	public static final Setting<Boolean> LOG_BO4_PLOTTING = Settings.booleanSetting("LogBO4Plotting", false);
	public static final Setting<Boolean> LOG_CONFIGS = Settings.booleanSetting("LogConfigs", false);
	public static final Setting<Boolean> LOG_BIOME_REGISTRY = Settings.booleanSetting("LogBiomeRegistry", false);
	public static final Setting<Boolean> LOG_DECORATION = Settings.booleanSetting("LogDecoration", false);
	public static final Setting<Boolean> LOG_MOBS = Settings.booleanSetting("LogMobs", false);
	public static final Setting<String> LOG_PRESETS = Settings.stringSetting("LogPresets", "all");
	public static final Setting<Boolean> LOG_PERFORMANCE = Settings.booleanSetting("LogPerformance", false);
	public static final Setting<Boolean> DEVELOPER_MODE = Settings.booleanSetting("DeveloperMode", false);
	public static final Setting<Boolean> DISTANT_HORIZONS_TERRAIN = Settings.booleanSetting("DistantHorizonsTerrain", true);
	// Cap at 8 threads - diminishing returns beyond that due to cache contention
	private static final int MAX_WORKER_THREADS = Math.min(8, Math.max(1, Runtime.getRuntime().availableProcessors() - 1));
	public static final Setting<Integer> WORKER_THREADS = Settings.intSetting("WorkerThreads", Math.min(4, MAX_WORKER_THREADS), 0, MAX_WORKER_THREADS);
}
