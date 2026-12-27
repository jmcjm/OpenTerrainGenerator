package io.github.jmcjm.bte.loader;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeTemplate;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.FileSettingsWriter;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.biome.OutdatedSettings;
import io.github.jmcjm.bte.config.settings.biome.UndergroundBiomeSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;

import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * This class searches for the appropriate file for each biome.
 * You give it a list of folders to search in, and it will find the location of
 * all BiomeConfigs. Files will be created for non-existing BiomeConfigs.
 * 
 */
public final class BiomeConfigLoader {
	// >> Biome Extensions & Related
	public static final Collection<String> BiomeConfigExtensions = Arrays.asList(
		"BiomeConfig.ini",
		".biome",
		".bc",
		".bc.ini",
		".biome.ini"
	);

	public static final Collection<String> BiomeTemplateExtensions = Arrays.asList(
		".bct",
		".bt"
	);

	public enum BiomeSettingType {
		CONFIG,
		TEMPLATE
	};

	private BiomeConfigLoader() { }

	/**
	 * Finds the biomes in the given directories.
	 *
	 * @param directory The directory to search for biomes in.
	 * @param type The type of biome settings file to read
	 * @return A map of biome name --> location on disk.
	 */
	public static Map<String, SettingsMap> readAllBiomeFiles(File directory, BiomeSettingType type)
	{
		List<BiomeFile> biomeFiles = new ArrayList<>();

		// Account for the possibility that folder creation failed
		if (directory.exists())
		{
			readBiomeFilesRecursive(biomeFiles, directory, type);
		} else {
			BTELog.error(LogCategory.CONFIGS, "Biome directory {} does not exist.", directory);
		}

		// Biome ids follow the order of this map, and the regions of a cave biome follow its id. A HashMap keeps names
		// that share a bucket in the order they came in, which was the order of the disk, so that order has to be fixed.
		biomeFiles.sort(Comparator.comparing(BiomeFile::surface).thenComparing(BiomeFile::name).thenComparing(BiomeFile::path));
		Map<String, SettingsMap> biomeSettingsStore = new HashMap<>();
		for (BiomeFile biomeFile : biomeFiles) {
			biomeSettingsStore.put(biomeFile.name(), biomeFile.settings());
		}
		return biomeSettingsStore;
	}

	private record BiomeFile(String name, String path, SettingsMap settings) {
		boolean surface() {
			return !this.settings.hasSetting(UndergroundBiomeSettings.IS_UNDERGROUND_BIOME)
					|| !this.settings.getSetting(UndergroundBiomeSettings.IS_UNDERGROUND_BIOME);
		}
	}

	/**
	 * Loads the biomes from the given directory.
	 *
	 * @param biomeFiles List to store all the found biome configs in.
	 * @param directory	 The directory to load from.
	 */
	private static void readBiomeFilesRecursive(List<BiomeFile> biomeFiles, File directory, BiomeSettingType type)
	{
		for (File file : Objects.requireNonNull(directory.listFiles()))
		{
			// Search recursively
			if (file.isDirectory())
			{
				readBiomeFilesRecursive(biomeFiles, file, type);
				continue;
			}
			// Which type of biome settings are we reading?
			switch (type) {
				case CONFIG -> {
					String biomeName = toBiomeName(file);
					if (biomeName == null) {
						continue;
					}
					File renamedFile = renameBiomeFile(file, biomeName);
					SettingsMap settings = FileSettingsReader.read(biomeName, renamedFile);
					biomeFiles.add(new BiomeFile(biomeName, renamedFile.getPath(), settings));
				}
                case TEMPLATE -> {
					String templateName = toTemplateName(file);
					if (templateName == null) {
						continue;
					}
					SettingsMap settings = FileSettingsReader.read(templateName, file);
					biomeFiles.add(new BiomeFile(templateName, file.getPath(), settings));
                }
            }
		}
	}


	/**
	 * Tries to rename the config file so that it has the correct extension.
	 * Does nothing if the config file already has the correct extension. If
	 * the rename fails, a message is printed.
	 *
	 * @param toRename  The file that should be renamed.
	 * @param biomeName The biome that the file has settings for.
	 * @return The renamed file.
	 */
	private static File renameBiomeFile(File toRename, String biomeName)
	{
		String preferredFileName = BiomeConfigLoader.toFileName(biomeName);
		if (toRename.getName().equalsIgnoreCase(preferredFileName))
		{
			// No need to rename
			return toRename;
		}

		// Wrong extension, rename
		File newFile = new File(toRename.getParentFile(), preferredFileName);
		if (toRename.renameTo(newFile))
		{
			return newFile;
		} else {
			BTELog.error(LogCategory.CONFIGS, "Failed to rename biome file {} to {}", toRename.getAbsolutePath(), newFile.getAbsolutePath());
			return toRename;
		}
	}

	/**
	 * Extracts the biome name out of the file name.
	 * 
	 * @param file The file to extract the biome name out of.
	 * @return The biome name, or null if the file is not a biome config file.
	 */
	private static String toBiomeName(File file)
	{
		return checkExtension(file, BiomeConfigExtensions);
	}

	/**
	 * Extracts the template name out of the file name
	 *
	 * @param file The file to extract the template name out of
	 * @return The template name, or null if the file is not a biome template file
	 */
	private static String toTemplateName(File file)
	{
		return checkExtension(file, BiomeTemplateExtensions);
	}

	private static String checkExtension(File file, Collection<String> extensions)
	{
		String fileName = file.getName();
		for (String extension : extensions)
		{
			if (fileName.endsWith(extension))
			{
				return fileName.substring(0, fileName.lastIndexOf(extension));
			}
		}

		// Invalid file name
		return null;
	}

	/**
	 * Gets the name of the file the biome should be saved in. This will use
	 * the extension as defined in the PluginConfig.ini file.
	 * 
	 * @param biomeName The biome.
	 * @return The name of the file the biome should be saved in.
	 */
	private static String toFileName(String biomeName)
	{
		return biomeName + Constants.BiomeConfigFileExtension;
	}

	public static File getBiomeDirectory(Path presetDir) {
		File biomesDirectory = new File(presetDir.toString(), Constants.BIOMES_FOLDER);
        if (biomesDirectory.exists()) {
            return biomesDirectory;
        } else {
			return new File(presetDir.toString(), Constants.LEGACY_WORLD_BIOMES_FOLDER);
		}
	}

	public static List<BiomeTemplate> loadBiomeTemplates(Path presetDir, DimensionPresetConfig presetConfig) {
		List<BiomeSettings> list = loadBiomeSettings(presetDir, presetConfig, BiomeSettingType.TEMPLATE);
		return list.stream().map(t -> (BiomeTemplate) t).toList();
	}

	/**
	 * Loads the biome configs from the given preset directory. May return biome templates if legacy TemplateForBiome setting is set.
	 */
	public static List<BiomeSettings> loadBiomeConfigs(Path presetDir, DimensionPresetConfig presetConfig) {
		return loadBiomeSettings(presetDir, presetConfig, BiomeSettingType.CONFIG);
	}

	public static List<BiomeSettings> loadBiomeSettings(Path presetDir, DimensionPresetConfig presetConfig, BiomeSettingType type)
	{
		File biomesDirectory = getBiomeDirectory(presetDir);
		// Load all files
        Map<String, SettingsMap> biomeConfigStore = readAllBiomeFiles(biomesDirectory, type);

		// Read all settings
		List<BiomeSettings> biomeSettings = readSettings(presetConfig, biomeConfigStore, type);

		// Write normalized settings back to disk (adds new settings to old configs)
		writeSettings(biomeSettings, presetConfig);

		// Update settings dynamically, these changes don't get written back to the file
		processSettings(presetConfig, biomeSettings);

		ILogger logger = BTELog.getLogger();
		if (logger.isEnabled(LogLevel.INFO, LogCategory.CONFIGS) && logger.canLogForPreset(presetDir.getFileName().toString()))
		{
			logger.info(LogCategory.CONFIGS, "{} {} loaded for preset {}",
				biomeSettings.size(),
				type == BiomeSettingType.CONFIG ? "biome configs" : "biome templates",
				presetConfig.getConfigName()
			);
			if (!biomeSettings.isEmpty()) {
				logger.info(LogCategory.CONFIGS,
						biomeSettings.stream().map(
								item -> item.getIdentitySettings().getBiomeName()
						).collect(
								Collectors.joining(", ")
						)
				);
			}
		}
		return biomeSettings;
	}


	/**
	 * Reads a biome from lines that need not be on disk, as {@link #loadBiomeConfigs} reads its file. Writes nothing.
	 *
	 * @param file where the biome belongs
	 */
	public static BiomeSettings readBiomeConfig(String biomeName, Path file, List<String> lines, DimensionPresetConfig presetConfig)
	{
		SettingsMap settings = FileSettingsReader.read(biomeName, file, lines);
		List<BiomeSettings> biome = readSettings(presetConfig, Map.of(biomeName, settings), BiomeSettingType.CONFIG);
		processSettings(presetConfig, biome);
		return biome.getFirst();
	}

	private static ArrayList<BiomeSettings> readSettings(
			DimensionPresetConfig presetConfig,
			Map<String, SettingsMap> biomeSettingStore,
			BiomeSettingType type
	) {
		ArrayList<BiomeSettings> biomeSettingList = new ArrayList<>();

		for (SettingsMap settingsMap : biomeSettingStore.values())
		{
			switch (type) {
                case CONFIG -> {
					BiomeSettings biomeSettings;
					if (settingsMap.hasSetting(OutdatedSettings.IS_TEMPLATE_FOR_BIOME) && settingsMap.getSetting(OutdatedSettings.IS_TEMPLATE_FOR_BIOME)) {
						biomeSettings = new BiomeTemplate(settingsMap, presetConfig);
					} else {
						biomeSettings = new BiomeConfig(settingsMap, presetConfig);
					}
					biomeSettingList.add(biomeSettings);
                }
                case TEMPLATE -> {
					BiomeTemplate biomeTemplate = new BiomeTemplate(settingsMap, presetConfig);
					biomeSettingList.add(biomeTemplate);
                }
                default -> BTELog.warn("Could not read; unknown setting type: "+settingsMap.getName());
            }
        }

		return biomeSettingList;
	}

	private static void writeSettings(
			List<BiomeSettings> biomeSettings,
			DimensionPresetConfig presetConfig
	) {
		for (BiomeSettings settings : biomeSettings) {
			SettingsMap updatedMap = settings.getSettingsAsMap();
			Path writeFile = updatedMap.getPath();
			if (writeFile != null) {
				FileSettingsWriter.writeToFile(updatedMap, writeFile.toFile(), presetConfig.getPresetInfo().getSettingsMode());
			}
		}
	}

	private static void processSettings(DimensionPresetConfig presetConfig, List<BiomeSettings> biomeSettingMaps)
	{
		for(BiomeSettings biomeSettings : biomeSettingMaps)
		{
			// Index ReplacedBlocks
			if (!presetConfig.isBiomeConfigsHaveReplacement())
			{
				presetConfig.setBiomeConfigsHaveReplacement(biomeSettings.getSurfaceSettings().getReplacedBlocks().hasReplaceSettings());
			}

			// Index maxSmoothRadius
			if (presetConfig.getMaxSmoothRadius() < biomeSettings.getTerrainSettings().getSmoothRadius())
			{
				presetConfig.setMaxSmoothRadius(biomeSettings.getTerrainSettings().getSmoothRadius());
			}
			if (presetConfig.getMaxSmoothRadius() < biomeSettings.getTerrainSettings().getCHCSmoothRadius())
			{
				presetConfig.setMaxSmoothRadius(biomeSettings.getTerrainSettings().getCHCSmoothRadius());
			}
		}
	}
}
