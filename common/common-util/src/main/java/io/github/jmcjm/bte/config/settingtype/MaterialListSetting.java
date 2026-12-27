package io.github.jmcjm.bte.config.settingtype;

import java.util.ArrayList;
import java.util.function.Function;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

/**
 * Reads and writes a material. Materials are read using
 * {@link BTE#readMaterial(String)} and written using
 * {@link LocalMaterialData#toString()}.
 */
public class MaterialListSetting extends Setting<ArrayList<LocalMaterialData>>
{
	private final String[] defaultValue;
	private boolean processedMaterials;
	private ArrayList<LocalMaterialData> defaultMaterials;

	public MaterialListSetting(String name, String[] defaultValue)
	{
		super(name);
		this.defaultValue = defaultValue;
	}

	public MaterialListSetting(String name, String[] defaultValue, Function<ConfigSection, ArrayList<LocalMaterialData>> getter, String ...comments)
	{
		super(name, getter, comments);
		this.defaultValue = defaultValue;
	}

	@Override
	public ArrayList<LocalMaterialData> getDefaultValue()
	{
		if(!this.processedMaterials)
		{
			this.processedMaterials = true;
			ArrayList<LocalMaterialData> materials = new ArrayList<LocalMaterialData>();
			for(String defaultMaterial : this.defaultValue)
			{
				LocalMaterialData material = null;
				try {
					material = BTEMaterialReader.get().readMaterial(defaultMaterial);
				} catch (InvalidConfigException e) {
					BTELog.error(LogCategory.CONFIGS, "Failed to read default material: {}", e.getMessage());
				}
				if(material != null)
				{
					materials.add(material);
				}
			}
			this.defaultMaterials = materials;
		}
		return this.defaultMaterials;
	}

	@Override
	public ArrayList<LocalMaterialData> read(String string) throws InvalidConfigException
	{
		String[] materialNames = string.split(",(?![^\\(\\[]*[\\]\\)])"); // Splits on any comma not inside brackets
		ArrayList<LocalMaterialData> materials = new ArrayList<LocalMaterialData>();
		UnresolvedMaterialException unresolved = null;
		for(String materialName : materialNames)
		{
			try
			{
				materials.add(BTEMaterialReader.get().readMaterial(materialName.trim()));
			}
			catch (UnresolvedMaterialException e)
			{
				unresolved = e;
			}
		}
		if(unresolved != null)
		{
			if(materials.isEmpty())
			{
				throw unresolved;
			}
			ConfigReadLocation.markSettingUnresolved();
		}
		return materials;
	}
	
	@Override
	public String write(ArrayList<LocalMaterialData> value)
	{
		return StringHelper.join(value, ", ");
	}

	@Override
	public String getTypeAsString() {
		return "array";
	}

	@Override
	public String getComplexTypeSchema() {
		return "string";
	}

	@Override
	public String getDefaultValueAsString() {
		if (defaultValue.length == 0) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		for (String s : defaultValue) {
			sb.append('"');
			sb.append(s);
			sb.append("\", ");
		}
		sb.setLength(sb.length() - 2);
		return sb.toString();
	}
}
