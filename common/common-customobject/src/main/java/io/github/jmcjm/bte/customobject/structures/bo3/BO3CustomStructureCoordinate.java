package io.github.jmcjm.bte.customobject.structures.bo3;

import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.gen.DecorationArea;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.nio.file.Path;

import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCoordinate;
import io.github.jmcjm.bte.customobject.util.BoundingBox;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;

/**
 * Represents an object along with its location in the world.
 */
public class BO3CustomStructureCoordinate extends CustomStructureCoordinate
{
	public BO3CustomStructureCoordinate(String presetFolderName, IStructuredCustomObject object, String customObjectName, Rotation rotation, int x, short y, int z)
	{
		this.presetFolderName = presetFolderName;
		this.object = object;

		bo3Name = object != null ? object.getName() : customObjectName != null && !customObjectName.isEmpty() ? customObjectName : null;

		this.rotation = rotation;
		this.x = x;
		this.y = y;
		this.z = z;
	}

	/**
	 * Gets the chunk that should spawn this object during decoration.
	 */
	ChunkCoordinate getDecoratingChunk(Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		// In the past we simply returned the chunk decorating for the origin
		// of the object. However, the origin is not guaranteed to be at the
		// center of the object. We need to know the exact center to choose
		// the appropriate spawning chunk.

		IStructuredCustomObject object = getObject(bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
		if(object == null)
		{
			return null;
		}
		if(!(object instanceof BO3))
		{
			BTELog.error(LogCategory.CUSTOM_OBJECTS, "BO3CustomStructure loaded with non-BO3 object {}", object.getName());
			return null;
		}

		BoundingBox box = ((BO3)object).getBoundingBox(this.rotation);
		int centerX = this.x + box.getMinX() + (box.getWidth() / 2);
		int centerZ = this.z + box.getMinZ() + (box.getDepth() / 2);
		// TODO: Remove this offset for 1.16, to align with other resources?
		return ChunkCoordinate.fromBlockCoords(
			centerX - DecorationArea.DECORATION_OFFSET,
			centerZ - DecorationArea.DECORATION_OFFSET
		);
	}
}
