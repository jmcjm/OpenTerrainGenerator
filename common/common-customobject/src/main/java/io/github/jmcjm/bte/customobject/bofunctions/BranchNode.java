package io.github.jmcjm.bte.customobject.bofunctions;

import java.nio.file.Path;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.util.bo3.Rotation;

/**
 * Simple class to hold the spawn chance and rotation of a BO3 in the Branch or
 * WeightedBranch function in the BO3 file.
 */
public class BranchNode implements Comparable<BranchNode>
{
	/**
	 * The rotation of a branch
	 */
	protected Rotation rotation;
	/**
	 * The chance of a branch
	 */
	protected double chance;
	/**
	 * The branch with associated rotation and chance values
	 */
	protected StructuredCustomObject customObject;
	public String customObjectName;

	protected BranchNode() {}
	
	public BranchNode(Rotation rotation, double chance, StructuredCustomObject branch, String customObjectName)
	{
		this.rotation = rotation;
		this.chance = chance;
		this.customObject = branch;
		this.customObjectName = branch != null ? branch.getName() : customObjectName != null && !customObjectName.isEmpty() ? customObjectName : null;
	}

	/**
	 * @return the spawn chance of the branch
	 */
	public double getChance()
	{
		return chance;
	}

	/**
	 * @return the rotation object associated with the branch
	 */
	public Rotation getRotation()
	{
		return rotation;
	}

	/**
	 * @return the branch CustomObject
	 */
	public StructuredCustomObject getCustomObject(boolean lazyLoad, String presetFolderName, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		if(customObject != null || !lazyLoad)
		{
			return customObject;
		}

		CustomObject customObject = customObjectManager.getGlobalObjects().getObjectByName(customObjectName, presetFolderName, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
		if(customObject != null && !(customObject instanceof StructuredCustomObject))
		{
			customObject = null;
		}
		customObjectName = customObject != null ? customObject.getName() : null;

		return (StructuredCustomObject)customObject;
	}

	/**
	 * @return The string representation of this branch as seen in BO3 configs
	 */
	protected String toBranchString()
	{
		return ',' + customObjectName + ',' + rotation.name() + ',' + chance;
	}

	@Override
	public int compareTo(BranchNode that)
	{
		return (int) (this.chance - that.chance);
	}
}
