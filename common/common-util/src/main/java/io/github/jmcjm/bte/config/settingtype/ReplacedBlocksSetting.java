package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;

import java.util.function.Function;

/**
 * Setting that handles {@link ReplaceBlockMatrix}.
 *
 */
public class ReplacedBlocksSetting extends Setting<ReplaceBlockMatrix>
{

	public ReplacedBlocksSetting(String name, Function<ConfigSection, ReplaceBlockMatrix> getter, String ...description)
	{
		super(name, getter, description);
	}

	@Override
	public ReplaceBlockMatrix getDefaultValue()
	{
		return ReplaceBlockMatrix.createEmptyMatrix();
	}

	@Override
	public ReplaceBlockMatrix read(String string) throws InvalidConfigException
	{
		return new ReplaceBlockMatrix(string);
	}

	@Override
	public String getTypeAsString() {
		return "string";
	}
}
