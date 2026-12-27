package io.github.jmcjm.bte;

import io.github.jmcjm.bte.config.PluginConfig;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.FileSettingsWriter;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.presets.PresetUnpacker;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;
import lombok.Getter;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * Implemented and provided by the platform-specific layer on app start and accessed via BTE.startEngine()/BTE.getEngine(),
 * this class holds any objects and methods used during an app session.
 * 
 * Constructor parameters are platform-specific implementations of wrapper classes, such as a logger, material reader, 
 * preset loader etc. Implement these to provide support for a platform (Forge, Spigot etc).
 *  
 * BTEEngine.onStart() should be called on mod/plugin start and creates all BTE files and folders. Presets are read by
 * the platform-specific preset loader provided as a constructor parameter when they are first used.
 */
public abstract class BTEEngine
{
	// Classes implemented/provided by the platform-specific layer.
	
	@Getter
    protected final LocalDimensionPresetLoader dimensionPresetLoader;
	@Getter
    protected final ILogger logger;
	@Getter
    private final IModLoadedChecker modLoadedChecker;

	// Common classes
	
	private final Path bteRootFolder;
	@Getter
    private final Path globalObjectsFolder;
	protected PluginConfig pluginConfig;
	/** The names of the jars that bring presets, by the path of the preset in the BTE folder. */
	@Getter
    private Map<String, String> presetSources = Map.of();

    // Create manager objects

    @Getter
    private final CustomObjectResourcesManager customObjectResourcesManager = new CustomObjectResourcesManager();
	@Getter
    private CustomObjectManager customObjectManager;
	
	protected BTEEngine(ILogger logger, Path bteRootFolder, IModLoadedChecker modLoadedChecker, LocalDimensionPresetLoader dimensionPresetLoader)
	{
		this.logger = logger;
		this.bteRootFolder = bteRootFolder;
		this.globalObjectsFolder = bteRootFolder.resolve(Constants.GLOBAL_OBJECTS_FOLDER);
		this.dimensionPresetLoader = dimensionPresetLoader;
		this.modLoadedChecker = modLoadedChecker;
	}
	
	// Get jar file that's running BTE, where we will find our default preset
	public abstract File getJarFileFromModLoader();

	/** The jar files of all other mods or plugins that depend on BTE, which can contain presets. */
	public abstract List<File> getPresetJarsFromModLoader();

	// Startup / shutdown

	public void onStart()
	{
		// Load plugin config

		File pluginConfigFile = Paths.get(getBTERootFolder().toString(), Constants.PluginConfigFilename).toFile();
		this.pluginConfig = new PluginConfig(
				FileSettingsReader.read(Constants.PluginConfigFilename, pluginConfigFile),
				pluginConfigFile.toPath()
		);
		this.logger.init(
			this.pluginConfig.getLogLevel().getLevel(),
			this.pluginConfig.getEnabledLogCategories(),
			this.pluginConfig.logPresets()
		);
		FileSettingsWriter.writeToFile(this.pluginConfig.getSettingsAsMap(), pluginConfigFile, this.pluginConfig.getSettingsMode());

		Path oldPresetsDir = Paths.get(getBTERootFolder().toString(), "Presets");
		if (oldPresetsDir.toFile().exists() && !Paths.get(getBTERootFolder().toString(), Constants.DIMENSION_PRESETS_FOLDER).toFile().exists()) {
			this.logger.error(LogCategory.MAIN, "==============================================");
			this.logger.error(LogCategory.MAIN, "BREAKING CHANGE: 'Presets/' has been renamed to 'DimensionPresets/'");
			this.logger.error(LogCategory.MAIN, "Please rename your Presets folder to DimensionPresets");
			this.logger.error(LogCategory.MAIN, "==============================================");
		}

		Path oldDimConfigsDir = Paths.get(getBTERootFolder().toString(), "DimensionConfigs");
		if (oldDimConfigsDir.toFile().exists() && !Paths.get(getBTERootFolder().toString(), Constants.WORLD_PRESETS_FOLDER).toFile().exists()) {
			this.logger.error(LogCategory.MAIN, "==============================================");
			this.logger.error(LogCategory.MAIN, "BREAKING CHANGE: 'DimensionConfigs/' has been renamed to 'WorldPresets/'");
			this.logger.error(LogCategory.MAIN, "Please rename your DimensionConfigs folder to WorldPresets");
			this.logger.error(LogCategory.MAIN, "==============================================");
		}

		// Create BTE folders

		File presetsDir = Paths.get(getBTERootFolder().toString(), Constants.DIMENSION_PRESETS_FOLDER).toFile();
		if(!presetsDir.exists())
		{
			presetsDir.mkdirs();
		}

		File dimensionConfigsDir = Paths.get(getBTERootFolder().toString(), Constants.WORLD_PRESETS_FOLDER).toFile();
		if(!dimensionConfigsDir.exists())
		{
			dimensionConfigsDir.mkdirs();
		}

		File globalObjectsDir = this.globalObjectsFolder.toFile();
		if(!globalObjectsDir.exists())
		{
			globalObjectsDir.mkdirs();
		}

		File jarFile = getJarFileFromModLoader();
		if (jarFile == null || !jarFile.isFile())
		{
			this.logger.warn(LogCategory.MAIN, "OTG does not run from a jar file ({}). Skipping default preset unpack (copy manually for development).", jarFile);
			jarFile = null;
		}
		this.presetSources = new PresetUnpacker(getBTERootFolder(), this.logger).unpack(jarFile, getPresetJarsFromModLoader());

        this.customObjectManager = new CustomObjectManager(
			getPluginConfig().getDeveloperModeEnabled(),
			this.bteRootFolder, 
			getPresetsDirectory(), 
			this.customObjectResourcesManager
		);
		// Presets are loaded on first use, see LocalDimensionPresetLoader.ensureLoaded().
	}

	public void onShutdown()
	{
		// Shutdown all loaders
		this.customObjectManager.shutdown();
	}

    // BTE Configs
	
	public IPluginConfig getPluginConfig()
	{
		return this.pluginConfig;
	}

	// BTE dirs

	public Path getBTERootFolder()
	{
		return this.bteRootFolder;
	}

    public Path getPresetsDirectory()
	{
		return Paths.get(this.getBTERootFolder().toString(), Constants.DIMENSION_PRESETS_FOLDER);
	}

	// Logging

    // Builders/Factories
	
	public CustomStructureCache createCustomStructureCache(String presetFolderName, Path worldSavepath, long worldSeed, boolean isBo4Enabled)
	{
		// TODO: ModLoadedChecker
		return new CustomStructureCache(
			presetFolderName, 
			worldSavepath, 
			worldSeed, 
			isBo4Enabled, 
			getBTERootFolder(),
			getCustomObjectManager(),
			BTEMaterialReader.get(),
			getCustomObjectResourcesManager(), 
			null
		);
	}
}
