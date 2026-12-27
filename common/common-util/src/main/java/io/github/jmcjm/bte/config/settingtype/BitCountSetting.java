package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.util.function.Function;

/**
 * An integer bit count. Before 26.4 DimensionPresetWriter wrote {@code 1 << bits} under these keys; a power of two
 * above the maximum is read as its exponent and then clamped, so 256 and 512 both read as 8: a file written twice
 * went 8 -> 256 -> clamped to 9 -> 512, and 8 is the most OTG 1.12 allowed.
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
		// The old writer wrote only 32..512.
		if (value >= 32 && value <= 512 && Integer.bitCount(value) == 1)
		{
			value = Integer.numberOfTrailingZeros(value);
		}
		return Math.max(getMinValue(), Math.min(getMaxValue(), value));
	}
}
