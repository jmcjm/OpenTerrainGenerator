package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.biome.ColorSet;
import io.github.jmcjm.bte.util.biome.SimpleColorSet;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.util.function.Function;

public class ColorSetSetting extends Setting<ColorSet>
{

	@Override
	public ColorSet getDefaultValue()
	{
		return new ColorSet();
	}

	public ColorSetSetting(String name, Function<ConfigSection, ColorSet> getter, String ...description)
	{
		super(name, getter, description);
	}

	@Override
	public ColorSet read(String string) throws InvalidConfigException
	{
		return new SimpleColorSet(StringHelper.readCommaSeperatedString(string));
	}

	@Override
	public String getTypeAsString() {
		return "object";
	}

	@Override
	public String getComplexTypeSchema() {
		return "ColorSet";
	}
}
