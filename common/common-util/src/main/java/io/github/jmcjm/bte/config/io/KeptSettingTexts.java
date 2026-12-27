package io.github.jmcjm.bte.config.io;

import io.github.jmcjm.bte.config.settingtype.Setting;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The text of settings whose block ids did not resolve in one read of a config file. The config object built from
 * that read hands it to the map it writes to, so the setting is written back as it was instead of as the value BTE
 * fell back to. Nothing outlives the read: a line the author deletes or changes is read afresh next time.
 */
public final class KeptSettingTexts
{
	private record Kept(String text, String fallback) { }

	// Lower-case setting name -> text as written and the fallback value as it would be written.
	private final Map<String, Kept> texts = new ConcurrentHashMap<>();

	<S> void keep(Setting<S> setting, String text, S fallback)
	{
		this.texts.put(setting.getName().toLowerCase(), new Kept(text, write(setting, fallback)));
	}

	void forget(Setting<?> setting)
	{
		this.texts.remove(setting.getName().toLowerCase());
	}

	/**
	 * Returns the text to write for the setting, or null to write the value. A value other than the fallback was
	 * set after the read and wins over the old text.
	 */
	<S> String textFor(Setting<S> setting, S value)
	{
		Kept kept = this.texts.get(setting.getName().toLowerCase());
		if (kept == null || !Objects.equals(kept.fallback(), write(setting, value)))
		{
			return null;
		}
		return kept.text();
	}

	private static <S> String write(Setting<S> setting, S value)
	{
		return value == null ? null : setting.write(value);
	}
}
