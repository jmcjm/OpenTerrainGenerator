package io.github.jmcjm.bte.config.io;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.io.RawSettingValue.ValueType;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.nio.file.Path;
import java.util.*;

/**
 * The default implementation of {@link SettingsMap}.
 */
public final class SimpleSettingsMap implements SettingsMap
{
	private final List<RawSettingValue> configFunctions;
	private SettingsMap fallback;
	private final String name;
	private final Path path;
	private final KeptSettingTexts keptSettingTexts;

	/**
	 * Stores all the settings. Settings like Name:Value or Name=Value are
	 * stored as name. Because this is a linked hashmap,
	 * you're guaranteed that the lines will be read in order when iterating
	 * over this map.
	 */
	private final Map<String, RawSettingValue> settingsCache;
	private int dummyKeyIndex = 0;

	/**
	 * Creates a new settings reader.
	 *
	 * @param name     Name of the config file, like "DimensionPresetConfig" or "Taiga".
	 *                 //@param isNewConfig True if this config is newly created.
	 * @param filePath
	 */
	public SimpleSettingsMap(String name, Path filePath)
	{
		this(name, filePath, new KeptSettingTexts());
	}

	/**
	 * Creates a map to write a config to, with the texts kept by the read the config was built from.
	 */
	public SimpleSettingsMap(String name, Path filePath, KeptSettingTexts keptSettingTexts)
	{
		this.name = name;
		this.path = filePath;
		this.keptSettingTexts = keptSettingTexts;
		this.settingsCache = new LinkedHashMap<String, RawSettingValue>();
		this.configFunctions = new ArrayList<RawSettingValue>();
	}

	/**
	 * Returns a dummy key suitable as a key for {@link #settingsCache}.
	 *
	 * <p>Settings are indexed by their name in {@link #settingsCache}, but what
	 * are functions and titles indexed by? There are no useful options here,
	 * so we just use a dummy key.
	 * @return A dummy key.
	 */
	private String nextDummyKey()
	{
		dummyKeyIndex++;
		return "__key" + dummyKeyIndex;
	}

	@Override
	public void addConfigFunctions(Collection<? extends ConfigFunction<?>> functions)
	{
		for (ConfigFunction<?> function : functions)
		{
			RawSettingValue value = RawSettingValue.create(ValueType.FUNCTION, function.toString());

			configFunctions.add(value);
			settingsCache.put(nextDummyKey(), value);
		}
	}

	@Override
	public <T> List<ConfigFunction<T>> getConfigFunctions(T holder, IConfigFunctionProvider biomeResourcesManager)
	{
		return this.getConfigFunctions(holder, biomeResourcesManager, null);
	}

	@Override
	public <T> List<ConfigFunction<T>> getConfigFunctions(T holder, IConfigFunctionProvider configFunctionProvider, String presetFolderName)
	{
		ILogger logger = BTELog.getLogger();
		List<ConfigFunction<T>> result = new ArrayList<ConfigFunction<T>>(configFunctions.size());
		for (RawSettingValue configFunctionLine : configFunctions)
		{
			String configFunctionString = configFunctionLine.getRawValue();
			int bracketIndex = configFunctionString.indexOf('(');
			String functionName = configFunctionString.substring(0, bracketIndex);
			String parameters = configFunctionString.substring(bracketIndex + 1, configFunctionString.length() - 1);
			List<String> args = Arrays.asList(StringHelper.readCommaSeperatedString(parameters));
			Object previousLocation = ConfigReadLocation.enter(fileLabel(), configFunctionLine.getLineNumber());
			ConfigFunction<T> function;
			try
			{
				function = configFunctionProvider.getConfigFunction(functionName, holder, args);
			} finally {
				ConfigReadLocation.restore(previousLocation);
			}
			if (function == null)
			{
				// Function is in wrong config file,
				// allowed for config file inheritance.
				continue;
			}
			result.add(function);
			if (function instanceof ErroredFunction<?> errored)
			{
				if (presetFolderName == null || logger.canLogForPreset(presetFolderName))
				{
					logger.error(LogCategory.CONFIGS, "Invalid resource {} in {} on line {}: {}",
							functionName, this.name, configFunctionLine.getLineNumber(), errored.error);
				}
			}
		}

		return result;
	}

	private String fileLabel()
	{
		return this.path != null ? this.path.toString() : this.name;
	}

	@Override
	public String getName()
	{
		return name;
	}

	@Override
	public int getVersion()
	{
		RawSettingValue val = settingsCache.get(Constants.ConfigVersionSetting.getName().toLowerCase());
		if (val == null)
		{
			// ConfigVersion is introduced as of version 2, so anything before 2 is considered version 1
			return 1;
		}
		try {
			return Integer.parseInt(val.getRawValue().split(":", 2)[1].trim());
		} catch (NumberFormatException e) {
			BTELog.error(LogCategory.CONFIGS,
				"Failed to parse the version number in {} on line {}: {}",
				name, val.getLineNumber(), e.getMessage());
			return 1;
		}
	}

	@Override
	public Collection<RawSettingValue> getRawSettings()
	{
		return Collections.unmodifiableCollection(this.settingsCache.values());
	}
	
	@Override
	public <S> S getSetting(Setting<S> setting)
	{
		return getSetting(setting, setting.getDefaultValue());
	}
	
	@Override
	public <S> S getSetting(Setting<S> setting, S defaultValue)
	{
		RawSettingValue stringWithLineNumber = this.settingsCache.get(setting.getName().toLowerCase());
		if (stringWithLineNumber == null)
		{
			return getFallbackSetting(setting, defaultValue);
		}

		String stringValue = stringWithLineNumber.getRawValue().split(":", 2)[1].trim();
		Object previousLocation = ConfigReadLocation.enter(fileLabel(), stringWithLineNumber.getLineNumber());
		ConfigReadLocation.beginSetting();
		S value = null;
		boolean read = false;
		boolean unresolved;
		try
		{
			value = setting.read(stringValue);
			read = true;
			unresolved = ConfigReadLocation.endSetting();
		}
		catch (InvalidConfigException e)
		{
			ConfigReadLocation.endSetting();
			unresolved = ConfigReadLocation.isUnresolved(e);
			BTELog.getLogger().error(LogCategory.CONFIGS,
					"The value \"{}\" is not valid for the setting {} in {} on line {}: {}",
					stringValue, setting, name, stringWithLineNumber.getLineNumber(), e.getMessage());
		} finally {
			ConfigReadLocation.restore(previousLocation);
		}
		if (!read)
		{
			value = getFallbackSetting(setting, defaultValue);
		}
		if (unresolved)
		{
			// Generation uses the value, the file gets the setting back as it was written.
			this.keptSettingTexts.keep(setting, stringValue, value);
		} else {
			this.keptSettingTexts.forget(setting);
		}
		return value;
	}

	@Override
	public boolean hasSetting(Setting<?> setting)
	{
		if (settingsCache.containsKey(setting.getName().toLowerCase()))
		{
			return true;
		}
		if (fallback != null)
		{
			return fallback.hasSetting(setting);
		}
		return false;
	}

	@Override
	public <S> void putSetting(Setting<S> setting, S value, String... comments)
	{
		RawSettingValue settingValue = plainSetting(setting, value).withComments(comments);
		this.settingsCache.put(setting.getName().toLowerCase(), settingValue);
	}

	@Override
	public <S> void putSetting(Setting<S> setting, ConfigSection holder) {
		RawSettingValue settingValue = plainSetting(setting, setting.getGetter().apply(holder)).withComments(setting.getDescription());
		this.settingsCache.put(setting.getName().toLowerCase(), settingValue);
	}

	private <S> S getFallbackSetting(Setting<S> setting, S defaultValue)
	{
		return this.fallback != null ? this.fallback.getSetting(setting, defaultValue) : defaultValue;
	}

	@Override
	public KeptSettingTexts getKeptSettingTexts()
	{
		return this.keptSettingTexts;
	}

	private <S> RawSettingValue plainSetting(Setting<S> setting, S value)
	{
		String kept = this.keptSettingTexts.textFor(setting, value);
		if (kept != null)
		{
			return RawSettingValue.create(ValueType.PLAIN_SETTING, setting.getName() + ": " + kept);
		}
		return RawSettingValue.ofPlainSetting(setting, value);
	}

	@Override
	public void renameOldSetting(String oldValue, Setting<?> newValue)
	{
		if (this.settingsCache.containsKey(oldValue.toLowerCase()))
		{
			this.settingsCache.put(newValue.getName().toLowerCase(), this.settingsCache.get(oldValue.toLowerCase()));
		}
	}

	@Override
	public void setFallback(SettingsMap reader)
	{
		this.fallback = reader;
	}

	@Override
	public void addRawSetting(RawSettingValue value)
	{
		switch (value.getType())
		{
			case PLAIN_SETTING:
				String[] split = value.getRawValue().split(":", 2);
				String settingName = split[0].toLowerCase().trim();
				this.settingsCache.put(settingName, value);
				break;
			case FUNCTION:
				this.configFunctions.add(value);
				this.settingsCache.put(nextDummyKey(), value);
				break;
			default:
				this.settingsCache.put(nextDummyKey(), value);
				break;
		}
	}

	@Override
	public void smallTitle(String title, String... comments)
	{
		this.settingsCache.put(nextDummyKey(), RawSettingValue.create(ValueType.SMALL_TITLE, title).withComments(comments));
	}
	
	@Override
	public void header1(String title, String... comments)
	{
		this.settingsCache.put(nextDummyKey(), RawSettingValue.create(ValueType.BIG_TITLE, title).withComments(comments));
	}

	@Override
	public void header2(String title, String... comments)
	{
		this.settingsCache.put(nextDummyKey(), RawSettingValue.create(ValueType.BIG_TITLE_2, title).withComments(comments));
	}

	@Override
	public Path getPath() {
		return path;
	}

	@Override
	public String toString()
	{
		return "SimpleSettingsMap [name=" + name + ", fallback=" + fallback + "]";
	}

}
