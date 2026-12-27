package io.github.jmcjm.bte.customobject.resource;

import java.util.List;

/** A line of a biome config that names custom objects. Lets the editor list and edit them with the parser of worldgen. */
public interface IObjectNamingResource
{
	/**
	 * One object as the parser read it.
	 *
	 * @param name          Name the object is looked up by.
	 * @param chance        Chance in percent, or null if the line has none and the object's own file decides.
	 * @param argument      Index of the object's first argument in the line.
	 * @param argumentCount Arguments that belong to it; 0 if the line does not write the name.
	 */
	record NamedObject(String name, Double chance, int argument, int argumentCount) {}

	List<NamedObject> getNamedObjects();

	/** Looks the objects up again at the next use. Only for a preset that no world uses. */
	default void forgetObjects() {}
}
