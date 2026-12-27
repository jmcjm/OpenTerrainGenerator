package io.github.jmcjm.bte.customobject.bo3.checks;

import io.github.jmcjm.bte.customobject.bo3.BO3Config;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;

public class BlockCheck extends BO3Check
{
	MaterialSet toCheck;

	@Override
	public boolean preventsSpawn(IWorldGenRegion worldGenregion, int x, int y, int z)
	{
		return y >= worldGenregion.getWorldInfo().minY() && y <= worldGenregion.getWorldInfo().maxY() && !this.toCheck.contains(worldGenregion.getMaterial(x, y, z));
	}

	@Override
	public void load(List<String> args,  IMaterialReader materialReader) throws InvalidConfigException
	{
		assureSize(4, args);
		this.x = readInt(args.get(0), -100, 100);
		this.y = readInt(args.get(1), -100, 100);
		this.z = readInt(args.get(2), -100, 100);
		this.toCheck = readMaterials(args, 3, materialReader);
	}

	// The normal constructor, as used by CustomObjectConfigFunction::create
	public BlockCheck() {}

	// A specific constructor used when converting BO2's to BO3's
	public BlockCheck (int x, int y, int z, MaterialSet toCheck)
	{
		this.x = x;
		this.y = y;
		this.z = z;
		this.toCheck = toCheck;
	}

	@Override
	public String makeString()
	{
		return makeString("BlockCheck");
	}

	/**
	 * Gets the string representation with the given check name.
	 *
	 * @param name Name of the check, like BlockCheck.
	 * @return The string representation.
	 */
	protected String makeString(String name)
	{
		return name + '(' + x + ',' + y + ',' + z + makeMaterials(toCheck) + ')';
	}

	@Override
	public BO3Check rotate()
	{
		BlockCheck rotatedCheck = new BlockCheck();
		rotatedCheck.x = z;
		rotatedCheck.y = y;
		rotatedCheck.z = -x;
		rotatedCheck.toCheck = this.toCheck.rotate();
		return rotatedCheck;
	}
	
	@Override
	public Class<BO3Config> getHolderType()
	{
		return BO3Config.class;
	}
}
