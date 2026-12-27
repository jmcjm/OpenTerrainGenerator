package io.github.jmcjm.bte.customobject.bo4;

import java.io.File;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectLoader;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4BlockFunction;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4BranchFunction;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4EntityFunction;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4RandomBlockFunction;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4WeightedBranchFunction;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;

public class BO4Loader implements CustomObjectLoader
{
	public BO4Loader(CustomObjectResourcesManager registry)
	{
		// Register BO4 ConfigFunctions
		registry.registerConfigFunction("Block", BO4BlockFunction.class);
		registry.registerConfigFunction("B", BO4BlockFunction.class);
		registry.registerConfigFunction("Branch", BO4BranchFunction.class);
		registry.registerConfigFunction("BR", BO4BranchFunction.class);
		registry.registerConfigFunction("WeightedBranch", BO4WeightedBranchFunction.class);
		registry.registerConfigFunction("WBR", BO4WeightedBranchFunction.class);
		registry.registerConfigFunction("RandomBlock", BO4RandomBlockFunction.class);
		registry.registerConfigFunction("RB", BO4RandomBlockFunction.class);
		registry.registerConfigFunction("Entity", BO4EntityFunction.class);
		registry.registerConfigFunction("E", BO4EntityFunction.class);
	}

	@Override
	public CustomObject loadFromFile(String objectName, File file)
	{
		return new BO4(objectName, file);
	}
}
