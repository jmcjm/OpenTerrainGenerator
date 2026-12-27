package io.github.jmcjm.bte.customobject.bo3;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectLoader;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3BlockFunction;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3BranchFunction;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3EntityFunction;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3MinecraftObjectFunction;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3RandomBlockFunction;
import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3WeightedBranchFunction;
import io.github.jmcjm.bte.customobject.bo3.checks.BlockCheck;
import io.github.jmcjm.bte.customobject.bo3.checks.BlockCheckNot;
import io.github.jmcjm.bte.customobject.bo3.checks.LightCheck;
import io.github.jmcjm.bte.customobject.bo3.checks.ModCheck;
import io.github.jmcjm.bte.customobject.bo3.checks.ModCheckNot;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;

import java.io.*;

public class BO3Loader implements CustomObjectLoader
{
	public BO3Loader(CustomObjectResourcesManager registry)
	{
		// Register BO3 ConfigFunctions
		registry.registerConfigFunction("Block", BO3BlockFunction.class);
		registry.registerConfigFunction("B", BO3BlockFunction.class);
		registry.registerConfigFunction("Branch", BO3BranchFunction.class);
		registry.registerConfigFunction("BR", BO3BranchFunction.class);
		registry.registerConfigFunction("WeightedBranch", BO3WeightedBranchFunction.class);
		registry.registerConfigFunction("WBR", BO3WeightedBranchFunction.class);
		registry.registerConfigFunction("RandomBlock", BO3RandomBlockFunction.class);
		registry.registerConfigFunction("RB", BO3RandomBlockFunction.class);
		registry.registerConfigFunction("MinecraftObject", BO3MinecraftObjectFunction.class);
		registry.registerConfigFunction("MCO", BO3MinecraftObjectFunction.class);
		registry.registerConfigFunction("BlockCheck", BlockCheck.class);
		registry.registerConfigFunction("BC", BlockCheck.class);
		registry.registerConfigFunction("BlockCheckNot", BlockCheckNot.class);
		registry.registerConfigFunction("BCN", BlockCheckNot.class);
		registry.registerConfigFunction("LightCheck", LightCheck.class);
		registry.registerConfigFunction("LC", LightCheck.class);
		registry.registerConfigFunction("Entity", BO3EntityFunction.class);
		registry.registerConfigFunction("E", BO3EntityFunction.class);
		registry.registerConfigFunction("ModCheck", ModCheck.class);
		registry.registerConfigFunction("MC", ModCheck.class);
		registry.registerConfigFunction("ModCheckNot", ModCheckNot.class);
		registry.registerConfigFunction("MCN", ModCheckNot.class);
	}

	@Override
	public CustomObject loadFromFile(String objectName, File file)
	{
		return new BO3(objectName, file);
	}
}
