package io.github.jmcjm.bte.gen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.resource.ICustomObjectResource;
import io.github.jmcjm.bte.customobject.resource.ICustomStructureResource;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.util.BO3Enums.SpawnHeightEnum;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeMap;
import io.github.jmcjm.bte.gen.resource.IBasicResource;
import io.github.jmcjm.bte.gen.surface.FrozenSurfaceHelper;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IChunkDecorator;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.logging.LogLevel;

import it.unimi.dsi.fastutil.ints.IntList;

import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Takes care of resource decoration. Spawns all BTE resources. Some of the decoration steps (like vanilla 
 * structures and mob spawning) use mc logic and are spawned by mc itself. For those decoration steps, BTE 
 * only fills in the required configurations when registering the biomes in the platform-specific layer (see BTEBiome/ForgeBiome).
 */
public class BTEChunkDecorator implements IChunkDecorator
{
	// Locking objects / checks to prevent decorate running on multiple threads,
	// or when the world is waiting for an opportunity to save.
	private final Object lockingObject = new Object();
	private final AtomicInteger decorating = new AtomicInteger(0);
	private volatile boolean saving;
	private volatile boolean saveRequired;

	// Per-region locks for BO4 - chunks in different regions can be processed in parallel
	// Region size: 32x32 chunks (512x512 blocks)
	private static final int REGION_SIZE_BITS = 5;
	private final ConcurrentHashMap<Long, Object> regionLocks = new ConcurrentHashMap<>();

	private final AtomicLong totalBo4TimeMs = new AtomicLong(0);
	private final AtomicLong totalResourceTimeMs = new AtomicLong(0);
	private final AtomicLong totalCustomObjectTimeMs = new AtomicLong(0);
	private final AtomicLong totalCustomStructureTimeMs = new AtomicLong(0);
	private final AtomicLong totalBasicResourceTimeMs = new AtomicLong(0);
	private final AtomicInteger chunksDecorated = new AtomicInteger(0);
	private final ConcurrentHashMap<String, AtomicLong> resourceTypeTimings = new ConcurrentHashMap<>();
	private static final int LOG_INTERVAL = 100;

	public BTEChunkDecorator()
	{
	}

	private Object getRegionLock(ChunkCoordinate coord) {
		long regionX = coord.getChunkX() >> REGION_SIZE_BITS;
		long regionZ = coord.getChunkZ() >> REGION_SIZE_BITS;
		long regionKey = (regionX << 32) | (regionZ & 0xFFFFFFFFL);
		return regionLocks.computeIfAbsent(regionKey, k -> new Object());
	}

	private void trackResourceType(String resourceType, long timeMs) {
		resourceTypeTimings.computeIfAbsent(resourceType, k -> new AtomicLong(0)).addAndGet(timeMs);
	}

	/** Deterministic per-chunk Random; each chunk gets its own instance, so no state is shared between threads. */
	private Random createChunkRandom(long worldSeed, ChunkCoordinate chunkCoord) {
		Random seedRandom = new Random(worldSeed);
		long l1 = seedRandom.nextLong() / 2L * 2L + 1L;
		long l2 = seedRandom.nextLong() / 2L * 2L + 1L;
		long chunkSeed = (long) chunkCoord.getChunkX() * l1 + (long) chunkCoord.getChunkZ() * l2 ^ worldSeed;
		return new Random(chunkSeed);
	}
	
	@Override
	public boolean getIsSaveRequired()
	{
		return this.saveRequired;
	}

	@Override
	public boolean isDecorating()
	{
		return this.decorating.get() != 0;
	}

	@Override
	public void beginSave()
	{
		this.saving = true;
	}

	@Override
	public void endSave()
	{
		this.saveRequired = false;
		this.saving = false;
	}

	@Override
	public Object getLockingObject()
	{
		return this.lockingObject;
	}

	public void decorate(ChunkCoordinate chunkCoord, IWorldGenRegion worldGenRegion, BiomeSettings biomeConfig, CustomStructureCache structureCache, UndergroundBiomeMap undergroundMap)
	{
		boolean loggedWait = false;
		while (this.saving) {
			if (!loggedWait) {
				BTELog.warn("Decorate waiting on SaveToDisk. Although other mods could be causing this and there may not be any problem, this can potentially cause an endless loop!");
				loggedWait = true;
			}
			Thread.yield();
		}

		this.decorating.incrementAndGet();
		if (!structureCache.isForThrowawayChunks()) {
			this.saveRequired = true;
		}

		try {
			Path bteRootFolder = BTE.getEngine().getBTERootFolder();
			CustomObjectManager customObjectManager = BTE.getEngine().getCustomObjectManager();
			IMaterialReader materialReader = BTEMaterialReader.get();
			CustomObjectResourcesManager customObjectResourcesManager = BTE.getEngine().getCustomObjectResourcesManager();
			IModLoadedChecker modLoadedChecker = BTE.getEngine().getModLoadedChecker();

			Random rand = createChunkRandom(worldGenRegion.getSeed(), chunkCoord);

			doDecorate(chunkCoord, worldGenRegion, biomeConfig, materialReader, bteRootFolder, structureCache, customObjectManager, customObjectResourcesManager, modLoadedChecker, rand, undergroundMap);
		} finally {
			this.decorating.decrementAndGet();

			int count = chunksDecorated.incrementAndGet();
			if (count % LOG_INTERVAL == 0) {
				long bo4Ms = totalBo4TimeMs.get();
				long resMs = totalResourceTimeMs.get();
				long customObjMs = totalCustomObjectTimeMs.get();
				long customStructMs = totalCustomStructureTimeMs.get();
				long basicResMs = totalBasicResourceTimeMs.get();
				long totalMs = bo4Ms + resMs;
				if (totalMs > 0) {
					BTELog.info(LogCategory.PERFORMANCE,
						String.format("Decoration stats (%d chunks): BO4=%.1f%% (%dms), Resources=%.1f%% (%dms), Avg=%.2fms/chunk",
							count,
							100.0 * bo4Ms / totalMs, bo4Ms,
							100.0 * resMs / totalMs, resMs,
							(double) totalMs / count));

					if (resMs > 0) {
						BTELog.info(LogCategory.PERFORMANCE,
							String.format("  Resource breakdown: CustomObject=%.1f%% (%dms), CustomStruct=%.1f%% (%dms), Basic=%.1f%% (%dms)",
								100.0 * customObjMs / resMs, customObjMs,
								100.0 * customStructMs / resMs, customStructMs,
								100.0 * basicResMs / resMs, basicResMs));
					}

					StringBuilder topResources = new StringBuilder("  Top resources: ");
					resourceTypeTimings.entrySet().stream()
						.sorted((a, b) -> Long.compare(b.getValue().get(), a.getValue().get()))
						.limit(5)
						.forEach(e -> topResources.append(String.format("%s=%dms, ", e.getKey(), e.getValue().get())));
					BTELog.info(LogCategory.PERFORMANCE, topResources.toString());
				}
			}
		}
	}

	// TODO: Fire decoration events.
	private void doDecorate(ChunkCoordinate chunkCoord, IWorldGenRegion worldGenRegion, BiomeSettings biomeConfig, IMaterialReader materialReader, Path bteRootFolder, CustomStructureCache structureCache, CustomObjectManager customObjectManager, CustomObjectResourcesManager customObjectResourcesManager, IModLoadedChecker modLoadedChecker, Random rand, UndergroundBiomeMap undergroundMap)
	{
		if (biomeConfig == null)
		{
			BTELog.error(LogCategory.DECORATION,
				"Unknown biome at {},{} (chunk {}). Could not decorate chunk.",
				chunkCoord.getChunkX(),
				chunkCoord.getChunkZ(),
				chunkCoord
			);
			return;
		}

		// Use BO4 logic for BO4 worlds
		if(worldGenRegion.getConfig().getResourceSettings().getCustomStructureType() == CustomStructureType.BO4)
		{
			long bo4Start = System.currentTimeMillis();
			// Per-region lock: BO4 structures might overlap within a region, while different regions decorate in parallel.
			synchronized(getRegionLock(chunkCoord))
			{
				plotAndSpawnBO4s(structureCache, worldGenRegion, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX(), chunkCoord.getChunkZ()), chunkCoord, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker, rand);
			}
			totalBo4TimeMs.addAndGet(System.currentTimeMillis() - bo4Start);
		}

		if(
			worldGenRegion.getSpawnChunk().equals(chunkCoord) &&
			worldGenRegion.getConfig().getResourceSettings().getBO3AtSpawn() != null &&
			!worldGenRegion.getConfig().getResourceSettings().getBO3AtSpawn().trim().isEmpty()
		)
		{
			handleBO3AtSpawn(worldGenRegion, chunkCoord, worldGenRegion.getConfig().getResourceSettings().getBO3AtSpawn(), worldGenRegion.getPresetFolderName(), bteRootFolder, structureCache, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker, rand);
		}

		long resourcesStart = System.currentTimeMillis();
		processResourceQueue(biomeConfig, worldGenRegion, structureCache, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker, rand);

		// Underground biome resource passes — each masked to its own 3D region
		if (undergroundMap != null && !undergroundMap.isEmpty())
		{
			IntList present = undergroundMap.getPresentBiomeIds();
			for (int i = 0; i < present.size(); i++)
			{
				int ugId = present.getInt(i);
				BiomeSettings ugConfig = undergroundMap.getBiome(ugId).getBiomeSettings();
				worldGenRegion.beginUndergroundBiomeMask(undergroundMap, ugId);
				try
				{
					processResourceQueue(ugConfig, worldGenRegion, structureCache, bteRootFolder,
							customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker, rand);
				}
				finally
				{
					worldGenRegion.endUndergroundBiomeMask();
				}
			}
		}

		// Time the whole resource pass (surface + underground) so the per-resource-type
		// counters stay coherent with totalResourceTimeMs in the periodic perf breakdown.
		long resourcesTime = System.currentTimeMillis() - resourcesStart;
		totalResourceTimeMs.addAndGet(resourcesTime);
		if (BTELog.isEnabled(LogLevel.WARN, LogCategory.PERFORMANCE) && resourcesTime > 50)
		{
			BTELog.warn(LogCategory.PERFORMANCE, "Processing resources in biome {} took {}ms", biomeConfig.getIdentitySettings().getBiomeName(), resourcesTime);
		}
	}

	private void processResourceQueue(BiomeSettings biomeConfig, IWorldGenRegion worldGenRegion,
			CustomStructureCache structureCache, Path bteRootFolder, CustomObjectManager customObjectManager,
			IMaterialReader materialReader, CustomObjectResourcesManager customObjectResourcesManager,
			IModLoadedChecker modLoadedChecker, Random rand)
	{
		var resourceQueue = ((BiomeConfig)biomeConfig).getResourceQueue();
		for (ConfigFunction<BiomeSettings> res : resourceQueue)
		{
			long startTime = System.currentTimeMillis();
			String resourceType = res.getClass().getSimpleName();

			if (res instanceof ICustomObjectResource)
			{
				((ICustomObjectResource)res).processForChunkDecoration(structureCache, worldGenRegion, rand, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
				long elapsed = System.currentTimeMillis() - startTime;
				totalCustomObjectTimeMs.addAndGet(elapsed);
				trackResourceType(resourceType, elapsed);
				if (BTELog.isEnabled(LogLevel.WARN, LogCategory.PERFORMANCE) && elapsed > 50)
				{
					BTELog.warn(LogCategory.PERFORMANCE, "Processing resource {} in biome {} took {}ms", res, biomeConfig.getIdentitySettings().getBiomeName(), elapsed);
				}
			}
			else if (res instanceof ICustomStructureResource)
			{
				((ICustomStructureResource)res).processForChunkDecoration(structureCache, worldGenRegion, rand, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
				long elapsed = System.currentTimeMillis() - startTime;
				totalCustomStructureTimeMs.addAndGet(elapsed);
				trackResourceType(resourceType, elapsed);
				if (BTELog.isEnabled(LogLevel.WARN, LogCategory.PERFORMANCE) && elapsed > 50)
				{
					BTELog.warn(LogCategory.PERFORMANCE, "Processing resource {} in biome {} took {}ms", res, biomeConfig.getIdentitySettings().getBiomeName(), elapsed);
				}
			}
			else if (res instanceof IBasicResource)
			{
				((IBasicResource)res).processForChunkDecoration(worldGenRegion, rand);
				long elapsed = System.currentTimeMillis() - startTime;
				totalBasicResourceTimeMs.addAndGet(elapsed);
				trackResourceType(resourceType, elapsed);
				if (BTELog.isEnabled(LogLevel.WARN, LogCategory.PERFORMANCE) && elapsed > 50)
				{
					BTELog.warn(LogCategory.PERFORMANCE, "Processing resource {} in biome {} took {}ms", res, biomeConfig.getIdentitySettings().getBiomeName(), elapsed);
				}
			}
			else if(res instanceof ErroredFunction)
			{
				if (BTELog.isEnabled(LogLevel.ERROR, LogCategory.DECORATION))
				{
					if(!((ErroredFunction<BiomeSettings>)res).isLogged)
					{
						((ErroredFunction<BiomeSettings>)res).isLogged = true;
						BTELog.error(LogCategory.DECORATION, "Errored setting ignored for biome {} : {}", biomeConfig.getIdentitySettings().getBiomeName(), toString());
					}
				}
			}
		}
	}

	public void doSnowAndIce(IWorldGenRegion worldGenRegion, ChunkCoordinate chunkCoord)
	{
		FrozenSurfaceHelper.freezeChunk(worldGenRegion, chunkCoord);
	}

	private void plotAndSpawnBO4s(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, ChunkCoordinate chunkCoord, ChunkCoordinate chunkBeingDecorated, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager customObjectResourcesManager, IModLoadedChecker modLoadedChecker, Random rand)
	{
		// Plot and spawn BO4's for all chunks that may have blocks spawned on them while decorating this chunk,
		// so we can be sure those chunks have had a chance to plot+spawn bo4's before other resources.

		structureCache.plotBo4Structures(worldGenRegion, rand, chunkCoord, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		structureCache.plotBo4Structures(worldGenRegion, rand, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX() + 1, chunkCoord.getChunkZ()), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		structureCache.plotBo4Structures(worldGenRegion, rand, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX() , chunkCoord.getChunkZ() + 1), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		structureCache.plotBo4Structures(worldGenRegion, rand, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX() + 1, chunkCoord.getChunkZ() + 1), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);

		spawnBO4(structureCache, worldGenRegion, chunkCoord, bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		spawnBO4(structureCache, worldGenRegion, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX() + 1, chunkCoord.getChunkZ()), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		spawnBO4(structureCache, worldGenRegion, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX(), chunkCoord.getChunkZ() + 1), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
		spawnBO4(structureCache, worldGenRegion, ChunkCoordinate.fromChunkCoords(chunkCoord.getChunkX() + 1, chunkCoord.getChunkZ() + 1), bteRootFolder, customObjectManager, materialReader, customObjectResourcesManager, modLoadedChecker);
	}

	private void spawnBO4(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, ChunkCoordinate chunkCoord, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		structureCache.spawnBo4Chunk(worldGenRegion, chunkCoord, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
	}
	
	private void handleBO3AtSpawn(IWorldGenRegion worldGenRegion, ChunkCoordinate targetChunk, String bo3AtSpawn, String presetFolderName, Path bteRootFolder, CustomStructureCache structureCache, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager customObjectResourcesManager, IModLoadedChecker modLoadedChecker, Random rand)
	{
		// If a BO3AtSpawn has been defined, spawn it.
		CustomObject customObject = customObjectManager.getGlobalObjects().getObjectByName(
			bo3AtSpawn,
			presetFolderName,
			bteRootFolder,
			customObjectManager,
			materialReader,
			customObjectResourcesManager,
			modLoadedChecker
		);
		if(customObject != null)
		{
			if(customObject instanceof BO3 bo3)
			{
				int y = 1;
				SpawnHeightEnum spawnHeight = bo3.getConfig().getSpawnHeight();
				if(spawnHeight == SpawnHeightEnum.highestBlock || spawnHeight == SpawnHeightEnum.surface)
				{
					y = worldGenRegion.getHighestBlockAboveYAt(targetChunk.getBlockX() + 15, targetChunk.getBlockZ() + 15) - 1;
				}
				else if(spawnHeight == SpawnHeightEnum.highestSolidBlock || spawnHeight == SpawnHeightEnum.solidSurface)
				{
					y = worldGenRegion.getBlockAboveSolidHeight(targetChunk.getBlockX() + 15, targetChunk.getBlockZ() + 15) - 1;
				}
				else if(spawnHeight == SpawnHeightEnum.randomY)
				{
					y = (int) (bo3.getConfig().minHeight + (rand.nextDouble() * (bo3.getConfig().maxHeight - bo3.getConfig().minHeight)));
				}

				y += bo3.getConfig().getSpawnHeightOffset();
				// This may spawn the structure across chunk borders.
				bo3.spawnForced(
					structureCache,
					worldGenRegion,
					rand,
					Rotation.NORTH,
					targetChunk.getBlockX() + 16 + bo3.getXOffset(Rotation.NORTH),
					y,
					targetChunk.getBlockZ() + 16 + bo3.getZOffset(Rotation.NORTH),
					true
				);
			}
		}
	}
}
