package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.materials.LocalMaterialBase;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialTag;

public interface IMaterialReader
{
	LocalMaterialData readMaterial(String material) throws InvalidConfigException;
	LocalMaterialTag readTag(String tag) throws InvalidConfigException;

	/**
	 * For ids BTE derives itself (a flower pot's content, a skull type), not ids written in a config:
	 * returns null instead of throwing or logging when the id does not resolve.
	 */
	default LocalMaterialData readDerivedMaterial(String material)
	{
		try
		{
			return readMaterial(material);
		}
		catch (InvalidConfigException e)
		{
			return null;
		}
	}
	default LocalMaterialBase read(String input) throws InvalidConfigException {
		if (input.startsWith("#") || input.startsWith("otg:")) {
			return readTag(input);
		}
		return readMaterial(input);
//		LocalMaterialTag tag = readTag(input);
//		if(tag != null) {
//			return tag;
//		}
//		return readMaterial(input);
	}
}
