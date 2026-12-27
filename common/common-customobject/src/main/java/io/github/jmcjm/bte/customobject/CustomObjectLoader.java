package io.github.jmcjm.bte.customobject;

import java.io.File;

import io.github.jmcjm.bte.util.nbt.NBTHelper;

public interface CustomObjectLoader
{
	/**
	 * Returns a CustomObject with the given name and file. The object shouldn't yet be initialisized.
	 *
	 * @param objectName Name of the object.
	 * @param file		File of the object.
	 * @return The object.
	 */
    CustomObject loadFromFile(String objectName, File file);

	/**
	 * Called whenever BetterTerrainEngine is being shut down / reloaded.
	 */
	default void onShutdown()
	{
		// Clean up the cache
		NBTHelper.clearCache();
	}
}
