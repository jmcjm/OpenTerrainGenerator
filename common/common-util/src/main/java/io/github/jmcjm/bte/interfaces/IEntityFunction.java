package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;

public interface IEntityFunction
{
	public double getX();
	public int getY();
	public double getZ();
	public int getGroupSize();
	public String getNameTagOrNBTFileName();
	public String getResourceLocation();
	public String getMetaData();
	NamedBinaryTag getNBTTag();
	/** Counterclockwise quarter turns of the object the entity belongs to. */
	public int getRotation();
	public String makeString();
}
