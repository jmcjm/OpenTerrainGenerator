package io.github.jmcjm.bte.customobject.bo3.bo3function;

import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bofunctions.BranchNode;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCoordinate;
import io.github.jmcjm.bte.customobject.structures.bo3.BO3CustomStructureCoordinate;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.util.bo3.Rotation;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

public class BO3WeightedBranchFunction extends BO3BranchFunction
{	
	private double cumulativeChance = 0;
		
	@Override
	public void load(List<String> args,  IMaterialReader materialReader) throws InvalidConfigException
	{
		branches = new TreeSet<>();
		cumulativeChance = readArgs(args, true);
	}

	@Override
	public CustomStructureCoordinate toCustomObjectCoordinate(String presetFolderName, Random random, Rotation rotation, int x, int y, int z, String startBO3Name, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		double randomChance = random.nextDouble() * (totalChanceSet
				? totalChance
				: (cumulativeChance >= 100
					? cumulativeChance
					: 100));
		
		for (BranchNode branch : branches)
		{
			if (branch.getChance() >= randomChance)
			{
				return new BO3CustomStructureCoordinate(presetFolderName, branch.getCustomObject(false, presetFolderName, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker), branch.customObjectName, branch.getRotation(), x + this.x, (short)(y + this.y), z + this.z);
			}
		}
		return null;
	}

	@Override
	protected String getConfigName()
	{
		return "WeightedBranch";
	}
}
