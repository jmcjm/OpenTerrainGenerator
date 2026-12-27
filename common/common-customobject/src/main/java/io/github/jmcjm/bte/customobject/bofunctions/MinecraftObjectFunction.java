package io.github.jmcjm.bte.customobject.bofunctions;

import io.github.jmcjm.bte.customobject.bo3.BO3Config;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFile;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFunction;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.minecraft.DefaultStructurePart;

import java.util.List;
import java.util.Random;

/**
 * Represents a block in a BO3.
 */
public abstract class MinecraftObjectFunction<T extends CustomObjectConfigFile> extends BlockFunction<T>
{
	private DefaultStructurePart structurePart;
	protected Rotation rotation = Rotation.NORTH;

	public MinecraftObjectFunction()
	{
		super();
	}

	public MinecraftObjectFunction(BO3Config config, List<String> args) throws InvalidConfigException
	{
		assureSize(4, args);
		// Those limits are arbitrary, LocalWorld.setBlock will limit it
		// correctly based on what chunks can be accessed
		x = readInt(args.get(0), -100, 100);
		y = (short) readInt(args.get(1), -1000, 1000);
		z = readInt(args.get(2), -100, 100);
		structurePart = DefaultStructurePart.getDefaultStructurePart(args.get(3));
	}

	@Override
	public String makeString()
	{
		return "MinecraftObject(" + x + ',' + y + ',' + z + ',' + structurePart + ')';
	}

	// TODO: Implement spawning of vanilla NBT structures (e.g. igloos, fossils).
	//  Requires platform-side placeStructure(ResourceLocation, pos, rotation) bridge.
	@Override
	public void spawn(IWorldGenRegion worldGenRegion, Random random, int x, int y, int z)
	{
		BTELog.warn(LogCategory.CUSTOM_OBJECTS, "MinecraftObject({},{},{},{}) is not implemented and will be skipped", x, y, z, structurePart);
	}

	@Override
	public void spawn(IWorldGenRegion worldGenRegion, Random random, int x, int y, int z, ReplaceBlockMatrix replaceBlocks)
	{
		BTELog.warn(LogCategory.CUSTOM_OBJECTS, "MinecraftObject({},{},{},{}) is not implemented and will be skipped", x, y, z, structurePart);
	}

	@Override
	public boolean isAnalogousTo(CustomObjectConfigFunction<T> other)
	{
		if(!getClass().equals(other.getClass()))
		{
			return false;
		}
		MinecraftObjectFunction<T> block = (MinecraftObjectFunction<T>) other;
		return block.x == x && block.y == y && block.z == z;
	}
}
