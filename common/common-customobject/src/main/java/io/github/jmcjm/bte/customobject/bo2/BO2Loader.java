package io.github.jmcjm.bte.customobject.bo2;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectLoader;
import io.github.jmcjm.bte.customobject.config.io.FileSettingsReaderBO4;

import java.io.File;

public class BO2Loader implements CustomObjectLoader
{
	@Override
	public CustomObject loadFromFile(String objectName, File file)
	{
		return new BO2(new FileSettingsReaderBO4(objectName, file));
	}

	@Override
	public void onShutdown() { }
}
