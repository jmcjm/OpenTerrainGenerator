package com.pg85.otg.config.settingtype;

import com.pg85.otg.config.settings.ConfigSection;
import com.pg85.otg.exceptions.InvalidConfigException;
import com.pg85.otg.util.helpers.StringHelper;

import java.util.function.Function;

/**
 * An integer bit count. A power of two above the maximum is read as its exponent, because
 * DimensionPresetWriter wrote {@code 1 << bits} under these keys before 26.4 (512 means 9).
 */
public class BitCountSetting extends IntSetting
{
	public BitCountSetting(String name, int defaultValue, int minValue, int maxValue, Function<ConfigSection, Integer> getter, String... description)
	{
		super(name, defaultValue, minValue, maxValue, getter, description);
	}

	@Override
	public Integer read(String string) throws InvalidConfigException
	{
		int value = StringHelper.readInt(string, getMinValue(), Integer.MAX_VALUE);
		if (value > getMaxValue() && Integer.bitCount(value) == 1)
		{
			value = Integer.numberOfTrailingZeros(value);
		}
		return Math.max(getMinValue(), Math.min(getMaxValue(), value));
	}
}
