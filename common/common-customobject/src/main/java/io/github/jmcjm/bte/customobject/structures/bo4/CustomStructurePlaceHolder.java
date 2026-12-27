package io.github.jmcjm.bte.customobject.structures.bo4;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Stack;

import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.bo4.smoothing.SmoothingAreaLine;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.util.ChunkCoordinate;

public class CustomStructurePlaceHolder extends BO4CustomStructure
{
	public CustomStructurePlaceHolder(long worldSeed, BO4CustomStructureCoordinate structureStart, Map<ChunkCoordinate, Stack<BO4CustomStructureCoordinate>> objectsToSpawn, Map<ChunkCoordinate, ArrayList<SmoothingAreaLine>> smoothingAreasToSpawn, int minY, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		super(worldSeed, structureStart, objectsToSpawn, smoothingAreasToSpawn, minY, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
	}

	public void mergeWithCustomStructure(BO4CustomStructure structure)
	{		
		structure.getObjectsToSpawn().putAll(this.getObjectsToSpawn());
		
		Map<ChunkCoordinate, ArrayList<SmoothingAreaLine>> mergedSmoothingAreas = new HashMap<>();
		mergedSmoothingAreas.putAll(structure.getSmoothingAreaManager().smoothingAreasToSpawn);
		mergedSmoothingAreas.putAll(this.getSmoothingAreaManager().smoothingAreasToSpawn);
		structure.getSmoothingAreaManager().fillSmoothingLineCaches(mergedSmoothingAreas);		
	}
}
