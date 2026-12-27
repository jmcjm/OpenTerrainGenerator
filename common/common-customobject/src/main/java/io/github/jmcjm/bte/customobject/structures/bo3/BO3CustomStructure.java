package io.github.jmcjm.bte.customobject.structures.bo3;

import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.Branch;
import io.github.jmcjm.bte.customobject.structures.CustomStructure;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCoordinate;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.customobject.util.BO3Enums.SpawnHeightEnum;
import io.github.jmcjm.bte.interfaces.ICustomObject;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;

import java.nio.file.Path;
import java.util.*;

/**
 * Represents a collection of all {@link CustomObject}s in a structure. It is
 * calculated by finding the branches of one object, then finding the branches
 * of those branches, etc., until
 * {@link BO3#getMaxBranchDepth()} is reached.
 */
public class BO3CustomStructure extends CustomStructure
{
	private SpawnHeightEnum height;
	private int maxBranchDepth;

	public BO3CustomStructure(BO3CustomStructureCoordinate start)
	{
		this.start = start;
	}

	public BO3CustomStructure(IWorldGenRegion worldGenRegion, BO3CustomStructureCoordinate start, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		StructuredCustomObject object = (StructuredCustomObject)start.getObject(bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);

		if(object == null)
		{
			return;
		}
		if(!(object instanceof BO3))
		{
			worldGenRegion.getLogger().error(LogCategory.CUSTOM_OBJECTS, "BO3CustomStructure loaded with non-BO3 object {}", object.getName());
			return;
		}

		this.start = start;
		this.height = ((BO3)object).getStructurePartSpawnHeight();
		this.maxBranchDepth = ((BO3)object).getMaxBranchDepth();
		this.random = RandomHelper.getRandomForCoords(start.getX(), start.getY(), start.getZ(), worldGenRegion.getSeed());

		// Calculate all branches and add them to a list
		this.objectsToSpawn = new LinkedHashMap<>();

		addToSpawnList(start, object, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker); // Add the object itself
		addBranches(start, 1, worldGenRegion, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}

	private void addBranches(BO3CustomStructureCoordinate coordObject, int depth, IWorldGenRegion worldGenRegion, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		ILogger logger = worldGenRegion.getLogger();
		IStructuredCustomObject object = coordObject.getObject(bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);

		if(object != null)
		{
			for (Branch branch : getBranches(object, coordObject.getRotation()))
			{
				// TODO: Does passing null as startbo3name work?
				BO3CustomStructureCoordinate childCoordObject = (BO3CustomStructureCoordinate)branch.toCustomObjectCoordinate(worldGenRegion.getPresetFolderName(), this.random, coordObject.getRotation(), coordObject.getX(), coordObject.getY(), coordObject.getZ(), null, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);

				// Don't add null objects
				if (childCoordObject == null)
				{
					continue;
				}

				// Add this object to the chunk
				addToSpawnList(childCoordObject, object, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);

				// Also add the branches of this object
				if (depth < this.maxBranchDepth)
				{
					addBranches(childCoordObject, depth + 1, worldGenRegion, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
				}
			}
		}
	}

	private Branch[] getBranches(ICustomObject customObject, Rotation rotation)
	{
		return ((BO3)customObject).getBranches(rotation);
	}

	/**
	 * Adds the object to the spawn list of each chunk that the object
	 * touches.
	 * @param coordObject The object.
	 */
	private void addToSpawnList(BO3CustomStructureCoordinate coordObject, ICustomObject parent, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		ChunkCoordinate chunkCoordinate = coordObject.getDecoratingChunk(bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
		if(chunkCoordinate != null)
		{
            Set<CustomStructureCoordinate> objectsInChunk = this.objectsToSpawn.computeIfAbsent(chunkCoordinate, k -> new LinkedHashSet<>());
            objectsInChunk.add(coordObject);
		} else {
			BTELog.error(LogCategory.CUSTOM_OBJECTS, "Error reading branch in BO3 {} Could not find BO3: {}", parent.getName(), coordObject.bo3Name);
		}
	}

	public void spawnInChunk(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		Set<CustomStructureCoordinate> objectsInChunk = this.objectsToSpawn.get(worldGenRegion.getDecorationArea().getChunkBeingDecorated());
		if (objectsInChunk != null)
		{
			for (CustomStructureCoordinate coordObject : objectsInChunk)
			{
				BO3 bo3 = ((BO3)((BO3CustomStructureCoordinate)coordObject).getObject(bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker));
				bo3.trySpawnAt(this, structureCache, worldGenRegion, this.random, coordObject.rotation, coordObject.x, getCorrectY(worldGenRegion, coordObject.x, coordObject.y, coordObject.z), coordObject.z, bo3.getConfig().minHeight, bo3.getConfig().maxHeight, coordObject.y);
			}
		}
	}

	public int getCorrectY(IWorldGenRegion worldGenRegion, int x, int y, int z)
	{
        return switch (this.height) {
            case randomY -> y;
            case highestBlock, surface -> worldGenRegion.getHighestBlockAboveYAt(x, z);
            case highestSolidBlock, solidSurface -> worldGenRegion.getBlockAboveSolidHeight(x, z);
        };
	}
}
