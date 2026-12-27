package io.github.jmcjm.bte.customobject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.structures.bo4.Bo4PlotResult;
import io.github.jmcjm.bte.gen.BTEChunkDecorator;
import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.interfaces.IEntityFunction;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

/**
 * Chunks that somebody generates and throws away, as mods for distant terrain do, show the BO4 structures but leave
 * the structures and the saved data of the world alone.
 */
class ThrowawayChunkStructuresTest
{
	private static final String PRESET = "Preset";
	private static final long SEED = 12345L;
	private static final int RADIUS = 12;
	private static final String GOLD = "minecraft:gold_block";
	private static final IPluginConfig PLUGIN_CONFIG = (IPluginConfig) Proxy.newProxyInstance(IPluginConfig.class.getClassLoader(),
		new Class<?>[] {IPluginConfig.class}, (proxy, method, args) -> false);

	@TempDir
	Path root;

	private CustomObjectResourcesManager resources;
	private CustomObjectManager objects;
	private DimensionPreset preset;

	/** The blocks and entities of one set of chunks. */
	private static final class Blocks
	{
		private final Map<String, String> placed = new TreeMap<>();
		private final Map<ChunkCoordinate, Object> chunks = new HashMap<>();
	}

	@BeforeAll
	static void startEngine()
	{
		TestDimensionPresetLoader.initHeadless(Path.of("resources"));
	}

	@Test
	void worldKeepsItsStructuresAndSavedData() throws Exception
	{
		writePreset();

		CustomStructureCache untouched = openWorld("untouched");
		Blocks expected = new Blocks();
		decorate(untouched, expected, false);
		untouched.saveToDisk(new BTEChunkDecorator());
		assertTrue(expected.placed.containsValue(GOLD), "The preset places structures");

		CustomStructureCache world = openWorld("distant");
		Blocks distant = new Blocks();
		decorate(world.forThrowawayChunks(), distant, true);
		Blocks distantAgain = new Blocks();
		decorate(world.forThrowawayChunks(), distantAgain, true);
		assertTrue(distant.placed.containsValue(GOLD), "Throwaway chunks show structures");
		assertEquals(distant.placed, distantAgain.placed, "Throwaway chunks show the same structures every time");
		world.saveToDisk(new BTEChunkDecorator());
		openWorld("empty").saveToDisk(new BTEChunkDecorator());
		assertEquals(savedData("empty"), savedData("distant"), "Throwaway chunks are not saved");

		// Half of the world, distant chunks over all of it, then the rest.
		Blocks actual = new Blocks();
		decorate(world, actual, false, -RADIUS, 0);
		decorate(world.forThrowawayChunks(), new Blocks(), true);
		decorate(world, actual, false, 0, RADIUS);
		world.saveToDisk(new BTEChunkDecorator());

		assertEquals(expected.placed, actual.placed);
		assertEquals(savedData("untouched"), savedData("distant"));
	}

	// The search of /bte spawn asks about chunks that nobody has generated yet.
	@Test
	void aBo4WithoutAPlaceTakesNoChunksFromTheOtherStructures() throws Exception
	{
		writePreset();
		CustomStructureCache untouched = openWorld("untouched");
		Blocks expected = new Blocks();
		decorate(untouched, expected, false);

		CustomStructureCache world = openWorld("searched");
		assertEquals(0, plotEverywhere(world, "TooHigh"), "The ground is above its MaxHeight");
		Blocks actual = new Blocks();
		decorate(world, actual, false);
		assertTrue(expected.placed.containsValue(GOLD), "The preset places structures");
		assertEquals(expected.placed, actual.placed);

		assertTrue(plotEverywhere(openWorld("fits"), "Fort") > 0, "A BO4 that fits is plotted");
	}

	private int plotEverywhere(CustomStructureCache cache, String name)
	{
		BO4 bo4 = (BO4) this.objects.getGlobalObjects().getObjectByName(name, PRESET, this.root, this.objects, BTEMaterialReader.get(), this.resources, mod -> false);
		IWorldGenRegion region = region(new Blocks());
		int plotted = 0;
		for (int x = -RADIUS; x < RADIUS; x++)
		{
			for (int z = -RADIUS; z < RADIUS; z++)
			{
				if (tryPlot(cache, region, bo4, x, z).start() != null)
				{
					plotted++;
				}
			}
		}
		return plotted;
	}

	private Bo4PlotResult tryPlot(CustomStructureCache cache, IWorldGenRegion region, BO4 bo4, int chunkX, int chunkZ)
	{
		return cache.tryPlotBo4Structure(region, bo4, new ArrayList<>(), ChunkCoordinate.fromChunkCoords(chunkX, chunkZ), this.root, this.objects,
			BTEMaterialReader.get(), this.resources, mod -> false, false);
	}

	// A chunk that generates at the same time holds the plotter; the search has to ask again, not go on.
	@Test
	void anAttemptWhileAnotherThreadPlotsIsBusyAndNotWithoutAPlace() throws Exception
	{
		writePreset();
		CustomStructureCache world = openWorld("busy");
		BO4 fort = (BO4) this.objects.getGlobalObjects().getObjectByName("Fort", PRESET, this.root, this.objects, BTEMaterialReader.get(), this.resources, mod -> false);
		IWorldGenRegion region = region(new Blocks());
		CountDownLatch plotting = new CountDownLatch(1);
		CountDownLatch proceed = new CountDownLatch(1);
		IWorldGenRegion slowRegion = (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(),
			new Class<?>[] {IWorldGenRegion.class}, (proxy, method, args) -> {
				if (method.getName().equals("getHighestBlockYAtWithoutLoading"))
				{
					plotting.countDown();
					proceed.await();
				}
				return method.invoke(region, args);
			});
		CompletableFuture<Void> generation = CompletableFuture.runAsync(() -> world.plotBo4Structures(slowRegion, new Random(SEED),
			ChunkCoordinate.fromChunkCoords(0, 0), this.root, this.objects, BTEMaterialReader.get(), this.resources, mod -> false));
		try
		{
			assertTrue(plotting.await(30, TimeUnit.SECONDS), "The other thread plots");
			assertTrue(tryPlot(world, region, fort, 40, 40).isBusy());
		} finally {
			proceed.countDown();
		}
		generation.get(30, TimeUnit.SECONDS);

		Bo4PlotResult again = tryPlot(world, region, fort, 40, 40);
		assertFalse(again.isBusy());
		assertNotNull(again.start(), "The same chunk has a place");
	}

	private void writePreset() throws IOException
	{
		Path presetDir = this.root.resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(PRESET);
		Files.createDirectories(presetDir.resolve("Biomes"));
		Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"),
			"ConfigVersion: 3\nSettingsMode: WriteDisable\nCustomStructureType: BO4\nBiomeGroup(Land, 0, 100, Land)\n");
		Files.writeString(presetDir.resolve("Biomes").resolve("Land.bc"),
			"ConfigVersion: 3\nBiomeSize: 0\nBiomeRarity: 100\nCustomStructure(Fort,100)\n");

		// Two chunks with a slope around them, a block that is chosen at random and an entity.
		Path objectsDir = Files.createDirectories(presetDir.resolve(Constants.OBJECTS_FOLDER));
		StringBuilder blocks = new StringBuilder();
		for (int x = -8; x < 8; x++)
		{
			for (int z = -7; z < 9; z++)
			{
				blocks.append("Block(").append(x).append(",0,").append(z).append(",GOLD_BLOCK)\n");
				blocks.append("RandomBlock(").append(x).append(",1,").append(z).append(",STONE,30,DIRT,30)\n");
			}
		}
		String settings = "SettingsMode: WriteDisable\nFrequency: 4\nSpawnHeight: highestSolidBlock\nCanSpawnOnWater: true\n"
			+ "MinHeight: 0\nMaxHeight: 200\nSmoothRadius: 10\nHeightOffset: 4\nEntity(0,2,0,minecraft:pig,1)\n";
		Files.writeString(objectsDir.resolve("Fort.BO4"), settings + "Branch(16,0,0,true,FortWing,NORTH,100,0)\n" + blocks);
		Files.writeString(objectsDir.resolve("FortWing.BO4"), settings + blocks);
		Files.writeString(objectsDir.resolve("TooHigh.BO4"), settings.replace("MaxHeight: 200", "MaxHeight: 10") + blocks);

		this.resources = new CustomObjectResourcesManager();
		this.objects = new CustomObjectManager(true, this.root, this.root.resolve(Constants.DIMENSION_PRESETS_FOLDER), this.resources);
		this.preset = LocalDimensionPresetLoader.loadPreset(presetDir);
	}

	private CustomStructureCache openWorld(String name) throws IOException
	{
		// The objects count how often they were plotted, so each world starts with freshly loaded ones.
		this.objects.getGlobalObjects().unloadCustomObjectFiles();
		return new CustomStructureCache(PRESET, Files.createDirectories(this.root.resolve(name)), SEED, true, this.root,
			this.objects, BTEMaterialReader.get(), this.resources, mod -> false);
	}

	private Map<String, String> savedData(String world) throws IOException
	{
		Map<String, String> files = new TreeMap<>();
		Path dir = this.root.resolve(world);
		try (Stream<Path> paths = Files.walk(dir))
		{
			for (Path file : paths.filter(Files::isRegularFile).filter(f -> f.toString().endsWith(Constants.StructureDataFileExtension)).toList())
			{
				files.put(dir.relativize(file).toString(), Arrays.toString(Files.readAllBytes(file)));
			}
		}
		return files;
	}

	private void decorate(CustomStructureCache cache, Blocks blocks, boolean reverse)
	{
		decorate(cache, blocks, reverse, -RADIUS, RADIUS);
	}

	/** The BO4 step of the decoration, for each chunk of the area. */
	private void decorate(CustomStructureCache cache, Blocks blocks, boolean reverse, int fromX, int toX)
	{
		int width = 2 * RADIUS;
		int count = (toX - fromX) * width;
		for (int i = 0; i < count; i++)
		{
			int index = reverse ? count - 1 - i : i;
			int chunkX = fromX + index / width;
			int chunkZ = index % width - RADIUS;
			IWorldGenRegion region = region(blocks);
			Random random = new Random(SEED ^ (chunkX * 341873128712L + chunkZ * 132897987541L));
			List<ChunkCoordinate> area = List.of(
				ChunkCoordinate.fromChunkCoords(chunkX, chunkZ), ChunkCoordinate.fromChunkCoords(chunkX + 1, chunkZ),
				ChunkCoordinate.fromChunkCoords(chunkX, chunkZ + 1), ChunkCoordinate.fromChunkCoords(chunkX + 1, chunkZ + 1));
			for (ChunkCoordinate chunk : area)
			{
				cache.plotBo4Structures(region, random, chunk, this.root, this.objects, BTEMaterialReader.get(), this.resources, mod -> false);
			}
			for (ChunkCoordinate chunk : area)
			{
				cache.spawnBo4Chunk(region, chunk, this.root, this.objects, BTEMaterialReader.get(), this.resources, mod -> false);
			}
		}
	}

	private IWorldGenRegion region(Blocks blocks)
	{
		BiomeConfig land = this.preset.getBiomeConfigList().get(0);
		BTEWorldInfo worldInfo = new BTEWorldInfo(-64, 319);
		ICachedBiomeProvider biomes = (ICachedBiomeProvider) Proxy.newProxyInstance(ICachedBiomeProvider.class.getClassLoader(),
			new Class<?>[] {ICachedBiomeProvider.class}, (proxy, method, args) -> {
				if (method.getName().equals("getBiomeConfig"))
				{
					return land;
				}
				throw new UnsupportedOperationException(method.getName());
			});
		return (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(),
			new Class<?>[] {IWorldGenRegion.class}, (proxy, method, args) -> switch (method.getName())
			{
				case "getSeed" -> SEED;
				case "getWorldInfo" -> worldInfo;
				case "getPresetFolderName" -> PRESET;
				case "getPluginConfig" -> PLUGIN_CONFIG;
				case "getConfig" -> this.preset.getConfig();
				case "getSpawnChunk" -> ChunkCoordinate.fromChunkCoords(0, 0);
				case "getCachedBiomeProvider" -> biomes;
				case "getBiomeConfigForDecoration" -> land;
				case "chunkHasDefaultStructure" -> false;
				case "getChunkIdentity" -> blocks.chunks.computeIfAbsent((ChunkCoordinate) args[0], chunk -> new Object());
				// A slope, so that the smoothing areas differ from place to place.
				case "getHighestBlockYAtWithoutLoading", "getHighestBlockYAt" -> 64 + Math.floorMod((int) args[0], 97) / 8;
				case "getMaterial", "getMaterialWithoutLoading" -> LocalMaterials.STONE;
				case "setBlock", "setBlockDirect" -> {
					blocks.placed.put(args[0] + " " + args[1] + " " + args[2], String.valueOf(args[3]));
					yield null;
				}
				case "spawnEntity" -> {
					IEntityFunction entity = (IEntityFunction) args[0];
					blocks.placed.merge("entity " + entity.getX() + " " + entity.getY() + " " + entity.getZ(), "1", (a, b) -> a + b);
					yield null;
				}
				default -> throw new UnsupportedOperationException(method.getName());
			});
	}
}
