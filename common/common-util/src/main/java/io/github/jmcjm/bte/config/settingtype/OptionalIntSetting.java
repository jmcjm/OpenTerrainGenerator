package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.util.OptionalInt;
import java.util.function.Function;

/** A whole number that can be left empty. */
public class OptionalIntSetting extends Setting<OptionalInt>
{
	private final int minValue;
	private final int maxValue;

	public OptionalIntSetting(String name, int minValue, int maxValue, Function<ConfigSection, OptionalInt> getter, String ... description)
	{
		super(name, getter, description);
		this.minValue = minValue;
		this.maxValue = maxValue;
	}

	@Override
	public OptionalInt getDefaultValue()
	{
		return OptionalInt.empty();
	}

	@Override
	public OptionalInt read(String string) throws InvalidConfigException
	{
		return string.isBlank() ? OptionalInt.empty() : OptionalInt.of(StringHelper.readInt(string.trim(), minValue, maxValue));
	}

	@Override
	public String write(OptionalInt value)
	{
		return value.isPresent() ? String.valueOf(value.getAsInt()) : "";
	}

	@Override
	public String getTypeAsString()
	{
		return "integer";
	}

	@Override
	public Integer getMinValue()
	{
		return minValue;
	}

	@Override
	public Integer getMaxValue()
	{
		return maxValue;
	}
}
