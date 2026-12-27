package io.github.jmcjm.bte.customobject.resource;

import java.nio.file.Path;
import java.util.Random;

import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.structures.bo3.BO3CustomStructure;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;

public interface ICustomStructureResource
{
	// This code is only used for BO3 custom structures, they share the same biomeconfig
	// resource with bo4's though, so this is probably as clean a separation as we'll get.

	default void processForChunkDecoration(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, Random random, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		// TODO: Fire Forge resource decoration events, when they're available.
		spawnForChunkDecoration(structureCache, worldGenRegion, random, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}

	// Only used for BO3 CustomStructure
	default void spawnForChunkDecoration(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, Random random, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		// Don't process BO4's, they're plotted and spawned separately from other resources.
		if(worldGenRegion.getConfig().getResourceSettings().getCustomStructureType() != CustomStructureType.BO4)
		{
			// Find all structures that reach this chunk, and spawn them
			int searchRadius = worldGenRegion.getConfig().getResourceSettings().getMaximumCustomStructureRadius();
			int currentChunkX = worldGenRegion.getDecorationArea().getChunkBeingDecorated().getChunkX();
			int currentChunkZ = worldGenRegion.getDecorationArea().getChunkBeingDecorated().getChunkZ();
			BO3CustomStructure structureStart;
			for (int searchChunkX = currentChunkX - searchRadius; searchChunkX < currentChunkX + searchRadius; searchChunkX++)
			{
				for (int searchChunkZ = currentChunkZ - searchRadius; searchChunkZ < currentChunkZ + searchRadius; searchChunkZ++)
				{
					structureStart = structureCache.getBo3StructureStart(worldGenRegion, random, searchChunkX, searchChunkZ, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
					if (structureStart != null)
					{
						structureStart.spawnInChunk(structureCache, worldGenRegion, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
					}
				}
			}
		}
	}
}
