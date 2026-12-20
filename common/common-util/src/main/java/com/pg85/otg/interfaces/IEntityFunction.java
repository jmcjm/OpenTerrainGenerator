package com.pg85.otg.interfaces;

import com.pg85.otg.util.nbt.NamedBinaryTag;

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
