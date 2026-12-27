package io.github.jmcjm.bte.config.settingtype;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.gen.surface.IcebergSurfaceGenerator;
import io.github.jmcjm.bte.gen.surface.MesaSurfaceGenerator;
import io.github.jmcjm.bte.gen.surface.MultipleLayersSurfaceGenerator;
import io.github.jmcjm.bte.gen.surface.SimpleSurfaceGenerator;
import io.github.jmcjm.bte.interfaces.ISurfaceGenerator;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.util.function.Function;

/**
 * Setting that handles the {@link ISurfaceGenerator}.
 *
 */
public class SurfaceGeneratorSetting extends Setting<ISurfaceGenerator>
{
	SurfaceGeneratorSetting(String name, Function<ConfigSection, ISurfaceGenerator> getter, String ...comments)
	{
		super(name, getter, comments);
	}

	@Override
	public ISurfaceGenerator getDefaultValue()
	{
		return new SimpleSurfaceGenerator();
	}

	@Override
	public ISurfaceGenerator read(String string) throws InvalidConfigException
	{
		if (!string.isEmpty())
		{
			ISurfaceGenerator mesa = MesaSurfaceGenerator.getFor(string);
			if (mesa != null)
			{
				return mesa;
			}

			ISurfaceGenerator iceberg = IcebergSurfaceGenerator.getFor(string, BTEMaterialReader.get());
			if (iceberg != null)
			{
				return iceberg;
			}

			String[] parts = StringHelper.readCommaSeperatedString(string);
			return new MultipleLayersSurfaceGenerator(parts, BTEMaterialReader.get());
		}
		return new SimpleSurfaceGenerator();
	}

	@Override
	public String getTypeAsString() {
		return "string";
	}
}
