package io.github.jmcjm.bte.util.minecraft;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents all sapling types, including mushrooms. Note that not every
 * {@link TreeType} in Minecraft has its own sapling.
 *
 */
public enum SaplingType
{
	/**
	 * Used as a wildcard for defining something that grows from all saplings.
	 */
	All,
	Oak,
	Redwood,
	Birch,
	SmallJungle,
	BigJungle,
	RedMushroom,
	BrownMushroom,
	Acacia,
	DarkOak,
	HugeRedwood,
	Bamboo,
	Custom;
	// Custom represents any non-vanilla tree species, used in Forge.

	// Case insensitive index
	private static Map<String, SaplingType> BY_NAME = new HashMap<String, SaplingType>();
	static
	{
		for (SaplingType type : values())
		{
			BY_NAME.put(type.name().toLowerCase(), type);
		}
	}

	/**
	 * Gets whether this sapling grows a tree. For example,
	 * {@link SaplingType#RedMushroom} doesn't grow a tree.
	 *
	 * @return Whether this sapling grows a tree.
	 */
	public boolean growsTree()
	{
		return this != RedMushroom && this != BrownMushroom;
	}

	/**
	 * Gets the sapling type by its name. Name is case insensitive.
	 * 
	 * @param name
	 *			The name to look up.
	 * @return The sapling type.
	 */
	public static SaplingType get(String name)
	{
		return BY_NAME.get(name.toLowerCase());
	}
}
