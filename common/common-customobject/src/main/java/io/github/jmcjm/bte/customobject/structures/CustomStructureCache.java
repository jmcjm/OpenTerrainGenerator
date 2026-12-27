package io.github.jmcjm.bte.customobject.structures;

import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.bo3.BO3CustomStructure;
import io.github.jmcjm.bte.customobject.structures.bo3.BO3CustomStructureCoordinate;
import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructure;
import io.github.jmcjm.bte.customobject.structures.bo4.Bo4PlotResult;
import io.github.jmcjm.bte.customobject.structures.bo4.CustomStructurePlotter;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IChunkDecorator;
import io.github.jmcjm.bte.interfaces.ICustomObjectManager;
import io.github.jmcjm.bte.interfaces.ICustomObjectResourcesManager;
import io.github.jmcjm.bte.interfaces.ICustomStructureGen;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.ThreadSafeLRUCache;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

// TODO: spawners/particles/moddata for customobjects also use this, so not just structures. refactor?
/**
 * Each world has a CustomObjectStructureCache with data for spawned and unfinished structures
 */
public class CustomStructureCache
{
	private final Path worldSaveDir;
	private final boolean isBO4Enabled;
	private final String presetFolderName;
	private final long worldSeed;
	
	// BO3
	private final ThreadSafeLRUCache<ChunkCoordinate, BO3CustomStructure> bo3StructureCache;
	
	// BO4
	
	// Contains bo4StructureCache of plotted but not yet decorated branches
	private final CustomStructurePlotter plotter;

	// Common

	// WorldInfoChunks holds info on all chunks that had structures plotted on them for this world. 
	// Used for /bte structure and spawners/particles/moddata for BO structures and objects.
	// For BO4's this is also used used to avoid resources like lakes spawning on structures.
	// WorldInfoChunks is persisted to disk, the bo4 plotter's structurecache (of plotted but
	// not yet decorated branches) is assembled from WorldInfoChunks when loaded from disk.
	// WorldInfoChunks is used as little as possible, due to its size and slowness.
	private Map<ChunkCoordinate, StructureDataRegion> worldInfoChunks;

	// Throwaway chunks

	private final boolean isForThrowawayChunks;
	private CustomStructureCache throwawayChunksCache;
	// Chunks that have their BO4 pieces, only as long as somebody else holds the chunk.
	private final Set<Object> throwawayChunksWithBo4s;
	
	public CustomStructureCache(String presetFolderName, Path worldSaveDir, long worldSeed, boolean isBO4Enabled, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		this.worldInfoChunks = new HashMap<>();
		this.plotter = new CustomStructurePlotter();
		this.bo3StructureCache = new ThreadSafeLRUCache<>(400);
		this.worldSaveDir = worldSaveDir;
		this.isBO4Enabled = isBO4Enabled;
		this.presetFolderName = presetFolderName;
		this.worldSeed = worldSeed;
		this.isForThrowawayChunks = false;
		this.throwawayChunksWithBo4s = null;
		loadStructureCache(bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}
	
	private CustomStructureCache(CustomStructureCache world)
	{
		this.worldInfoChunks = new HashMap<>();
		this.plotter = new CustomStructurePlotter(world.plotter);
		this.bo3StructureCache = new ThreadSafeLRUCache<>(400);
		this.worldSaveDir = world.worldSaveDir;
		this.isBO4Enabled = world.isBO4Enabled;
		this.presetFolderName = world.presetFolderName;
		this.worldSeed = world.worldSeed;
		this.isForThrowawayChunks = true;
		this.throwawayChunksWithBo4s = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
	}

	/**
	 * The cache for chunks that are generated and then thrown away, for example by a mod that draws distant terrain.
	 * It shows the structures that the world has plotted and plots its own everywhere else, but it changes nothing in
	 * the cache of the world and is never saved. It keeps the most recently used regions only.
	 */
	public synchronized CustomStructureCache forThrowawayChunks()
	{
		if(this.isForThrowawayChunks)
		{
			return this;
		}
		if(this.throwawayChunksCache == null)
		{
			this.throwawayChunksCache = new CustomStructureCache(this);
		}
		return this.throwawayChunksCache;
	}

	public boolean isForThrowawayChunks()
	{
		return this.isForThrowawayChunks;
	}

	// WorldInfoChunks
	
	private boolean worldInfoChunksContainsKey(ChunkCoordinate chunkCoordinate)
	{
		ChunkCoordinate regionCoord = chunkCoordinate.toRegionCoord();		
		StructureDataRegion chunkRegion = worldInfoChunks.get(regionCoord);
		return chunkRegion != null && chunkRegion.getStructure(chunkCoordinate.getRegionInternalX(), chunkCoordinate.getRegionInternalZ()) != null;
	}
	
	private CustomStructure getFromWorldInfoChunks(ChunkCoordinate chunkCoordinate)
	{
		ChunkCoordinate regionCoord = chunkCoordinate.toRegionCoord();
		StructureDataRegion chunkRegion = this.worldInfoChunks.get(regionCoord);
		if(chunkRegion != null)
		{
			return chunkRegion.getStructure(chunkCoordinate.getRegionInternalX(), chunkCoordinate.getRegionInternalZ());
		}
		return null;
	}
	
	private void addToWorldInfoChunks(CustomStructure structure, ChunkCoordinate chunkCoordinate, boolean requiresSave)
	{
		ChunkCoordinate regionCoord = chunkCoordinate.toRegionCoord();
		StructureDataRegion chunkRegion = this.worldInfoChunks.get(regionCoord);
		if(chunkRegion == null)
		{
			chunkRegion = new StructureDataRegion();
			this.worldInfoChunks.put(regionCoord, chunkRegion);
		}
		chunkRegion.setStructure(chunkCoordinate.getRegionInternalX(), chunkCoordinate.getRegionInternalZ(), structure, requiresSave);
	}

	public void markRegionForSaving(ChunkCoordinate regionCoordinate)
	{
		StructureDataRegion region = this.worldInfoChunks.get(regionCoordinate);
		if(region != null)
		{
			region.markSaveRequired();
		}
	}
	
	private void addToWorldInfoChunks(ChunkCoordinate chunkCoord, CustomStructure structure, boolean canOverride)
	{		
		if(this.isForThrowawayChunks)
		{
			return;
		}

		// Add Structure  to worldInfoChunks for /bte structure and spawners/particles/moddata
		// Make sure not to override any ModData/Spawner/Particle data added by CustomObjects
		if(worldInfoChunksContainsKey(chunkCoord))
		{
			CustomStructure existingObject = getFromWorldInfoChunks(chunkCoord);
			if(existingObject != structure)
			{
				if(canOverride)
				{
					addToWorldInfoChunks(structure, chunkCoord, true);
				}
			}
		} else {
			addToWorldInfoChunks(structure, chunkCoord, true);	
		}
	}
	
	// TODO: This is only used for fetching spawner/particles/moddata,
	// doesn't really need to know about structure. refactor?
	public CustomStructure getChunkData(ChunkCoordinate chunkCoord)
	{
		return getFromWorldInfoChunks(chunkCoord);
	}
	
	// BO3 methods

	public BO3CustomStructure getBo3StructureStart(IWorldGenRegion worldGenRegion, Random worldRandom, int chunkX, int chunkZ, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		ChunkCoordinate chunkCoord = ChunkCoordinate.fromChunkCoords(chunkX, chunkZ);
		BO3CustomStructure structureStart = bo3StructureCache.get(chunkCoord);

		if (structureStart != null)
		{
			if(structureStart.start == null)
			{
				return null;
			}
			return structureStart;
		}

		// No structure found, create one
		Random random = RandomHelper.getRandomForCoords(chunkX ^ 2, (chunkZ + 1) * 2, worldGenRegion.getSeed());
		BiomeSettings biomeConfig = worldGenRegion.getCachedBiomeProvider().getBiomeConfig(chunkX * 16 + 15, chunkZ * 16 + 15);
		ICustomStructureGen structureGen = biomeConfig.getStructureGen();

		if (structureGen != null)
		{
			BO3CustomStructureCoordinate customObject = getRandomObjectCoordinate(structureGen, worldGenRegion, random, chunkX, chunkZ, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
			if (customObject != null)
			{
				structureStart = new BO3CustomStructure(worldGenRegion, customObject, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
				bo3StructureCache.put(chunkCoord, structureStart);
				return structureStart;
			}
		}
		bo3StructureCache.put(chunkCoord, new BO3CustomStructure(null));
		return null;
	}
	
	// TODO: Taken from structuregen, duplicate code, clean this up.
	private BO3CustomStructureCoordinate getRandomObjectCoordinate(ICustomStructureGen structureGen, IWorldGenRegion worldGenRegion, Random random, int chunkX, int chunkZ, Path bteRootFolder, ICustomObjectManager customObjectManager, IMaterialReader materialReader, ICustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		if (structureGen.isEmpty())
		{
			return null;
		}
		for (int objectNumber = 0; objectNumber < structureGen.getObjects(worldGenRegion.getPresetFolderName(), bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker).size(); objectNumber++)
		{
			if (random.nextDouble() * 100.0 < structureGen.getObjectChance(objectNumber))
			{
				IStructuredCustomObject object = structureGen.getObjects(worldGenRegion.getPresetFolderName(), bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker).get(objectNumber);
				if(object != null && object instanceof BO3)
				{
					return (BO3CustomStructureCoordinate)((BO3)object).makeCustomStructureCoordinate(worldGenRegion.getPresetFolderName(), worldGenRegion.getConfig().getResourceSettings().isUseOldBO3StructureRarity(), random, chunkX, chunkZ);
				} else {
					if(worldGenRegion.getLogger().isEnabled(LogLevel.INFO, LogCategory.CUSTOM_OBJECTS))
					{
						BiomeSettings biomeConfig = worldGenRegion.getCachedBiomeProvider().getBiomeConfig(chunkX * 16 + 15, chunkZ * 16 + 15);
						worldGenRegion.getLogger().error(LogCategory.CUSTOM_OBJECTS, "Error: Could not find BO3 for CustomStructure in biome {}. BO3: {}", biomeConfig.getIdentitySettings().getBiomeName(), structureGen.getObjectName(objectNumber));
					}
				}
			}
		}
		return null;
	}
	
	public void addBo3ToStructureCache(ChunkCoordinate chunkCoord, CustomStructure structure, boolean canOverride)
	{
		addToWorldInfoChunks(chunkCoord, structure, canOverride);
	}
	
	// BO4 methods

	// Used while calculating branches during plotting
	public boolean isChunkOccupied(ChunkCoordinate chunkCoordinate)
	{
		return this.plotter.isBo4ChunkPlotted(chunkCoordinate);
	}

	// Called for each structure start plotted, and each ObjectToSpawn / 
	// SmoothingArea chunk after branches have been calculated
	public void addBo4ToStructureCache(ChunkCoordinate chunkCoord, BO4CustomStructure structure)
	{
		this.plotter.addBo4ToStructureCache(chunkCoord, structure);		
		addToWorldInfoChunks(chunkCoord, structure, true);
	}
	
	// Only used by ChunkDecorator during decoration
	public void plotBo4Structures(IWorldGenRegion worldGenRegion, Random rand, ChunkCoordinate chunkCoord, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		plotter.plotStructures(this, worldGenRegion, rand, chunkCoord, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}

	// Only used by ChunkDecorator during decoration
	public void spawnBo4Chunk(IWorldGenRegion worldGenRegion, ChunkCoordinate chunkCoord, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		// The pieces of a throwaway chunk are not used up, so each decoration of a neighbour would place them again.
		if(this.isForThrowawayChunks && !this.throwawayChunksWithBo4s.add(worldGenRegion.getChunkIdentity(chunkCoord)))
		{
			return;
		}
		this.plotter.spawnBO4Chunk(chunkCoord, this, worldGenRegion, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}
	
	// Only used by /spawn command	
	public Bo4PlotResult tryPlotBo4Structure(IWorldGenRegion worldGenRegion, BO4 structure, ArrayList<String> biomes, ChunkCoordinate chunkCoord, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker, boolean force)
	{
		return plotter.tryPlotStructure(structure, biomes, this, worldGenRegion, new Random(), chunkCoord, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker, force);
	}

	// Persistence - WorldInfoChunks for BO3+BO4, plotter structurecache for BO4

	public void saveToDisk(IChunkDecorator chunkPopulator)
	{
		BTELog.info("Saving structure and pregenerator data.");
		boolean firstLog = false;
		long starTime = System.currentTimeMillis();
		while(true)
		{
			// TODO: Make this prettier
			synchronized(chunkPopulator.getLockingObject())
			{
				if(!chunkPopulator.isDecorating())
				{
					chunkPopulator.beginSave();
					break;
				}
			}
            int interval = 300;
			if(System.currentTimeMillis() - starTime > (interval * 1000))
			{
				BTELog.fatal("SaveToDisk waited on decorate longer than " + interval + " seconds, something went wrong!");
				throw new RuntimeException("SaveToDisk waited on decorate longer than " + interval + " seconds, something went wrong!");
			}
		}

		saveStructureCache();

		synchronized(chunkPopulator.getLockingObject())
		{
			chunkPopulator.endSave();
		}
		BTELog.info("Structure and pregenerator data saved.");
	}

	private void saveStructureCache()
	{
		CustomStructureFileManager.saveStructureData(this.worldInfoChunks, this.presetFolderName, this.worldSaveDir);
		
		if(this.isBO4Enabled)
		{
			plotter.saveStructureCache(this.worldSaveDir, this.presetFolderName, true);
		}
	}

	private void loadStructureCache(Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{		
		BTELog.info("Loading structure data");

		this.worldInfoChunks = new HashMap<>();
		
		Map<CustomStructure, ArrayList<ChunkCoordinate>> loadedStructures = CustomStructureFileManager.loadStructureData(this.presetFolderName, this.worldSaveDir, this.worldSeed, this.isBO4Enabled, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
		if(loadedStructures != null)
		{
			if(this.isBO4Enabled)
			{
				this.plotter.loadStructureCache(this.worldSaveDir, this.presetFolderName, true, loadedStructures);
			}

			for(Entry<CustomStructure, ArrayList<ChunkCoordinate>> loadedStructure : loadedStructures.entrySet())
			{
				if(loadedStructure == null)
				{
					throw new RuntimeException("This shouldn't happen, please ask for help on the OTG Discord and/or file an issue on the OTG github.");
				}

				for(ChunkCoordinate chunkCoord : loadedStructure.getValue())
				{
					addToWorldInfoChunks(loadedStructure.getKey(), chunkCoord, false);
				}
			}
		}

		BTELog.info("Loading done");
	}
}
