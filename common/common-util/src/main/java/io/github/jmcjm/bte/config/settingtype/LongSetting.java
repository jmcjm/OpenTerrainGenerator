package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.util.function.Function;

/**
 * Reads and writes a single long.
 *
 * <p>Numbers are limited to the given min and max values.
 */
public class LongSetting extends Setting<Long>
{
	private final long defaultValue;
	private final long minValue;
	private final long maxValue;

	public LongSetting(String name, long defaultValue, long minValue, long maxValue)
	{
		super(name);
		this.defaultValue = defaultValue;
		this.minValue = minValue;
		this.maxValue = maxValue;
	}

	public LongSetting(String name, long defaultValue, long minValue, long maxValue, Function<ConfigSection, Long> getter, String ...description)
	{
		super(name, getter, description);
		this.defaultValue = defaultValue;
		this.minValue = minValue;
		this.maxValue = maxValue;
	}

	@Override
	public Long getDefaultValue()
	{
		return defaultValue;
	}

	@Override
	public Long read(String string) throws InvalidConfigException
	{
		return StringHelper.readLong(string, minValue, maxValue);
	}

	@Override
	public String getTypeAsString() {
		return "integer";
	}

	@Override
	public Long getMinValue()
	{
		return minValue;
	}

	@Override
	public Long getMaxValue()
	{
		return maxValue;
	}	
}
