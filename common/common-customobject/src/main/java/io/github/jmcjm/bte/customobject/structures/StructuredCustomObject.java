package io.github.jmcjm.bte.customobject.structures;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFile;
import io.github.jmcjm.bte.customobject.creator.ObjectType;
import io.github.jmcjm.bte.customobject.util.BoundingBox;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;
import io.github.jmcjm.bte.util.bo3.Rotation;

/**
 * Represents CustomObjects that can have other objects attached
 * to it making a structure.
 *
 */
public interface StructuredCustomObject extends CustomObject, IStructuredCustomObject
{
	ObjectType getType();
	CustomObjectConfigFile getConfig();
	BoundingBox getBoundingBox(Rotation north);
}
