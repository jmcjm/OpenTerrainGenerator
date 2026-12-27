package io.github.jmcjm.bte.customobject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.resource.CustomObjectResource;
import io.github.jmcjm.bte.customobject.resource.ICustomObjectResource;
import io.github.jmcjm.bte.customobject.resource.TreeResource;
import io.github.jmcjm.bte.interfaces.IEntityFunction;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.DecorationArea;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;

/**
 * Decorates a square of chunks with a BO3 that carries nothing but one Entity() marker,
 * so every placement shows up as one spawnEntity call at the object's origin.
 */
class BO3MinDistanceTest
{
	private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);
	private static final String PRESET = "Preset";
	private static final long SEED = 8675309L;
	// 128 x 128 chunks, both signs of the coordinates.
	private static final int RADIUS = 64;
	private static final int MIN_DISTANCE = 200;

	// One attempt per chunk at a random column.
	private static final String RANDOM_Y = "Frequency: 1\nSpawnHeight: randomY\nMinHeight: 70\nMaxHeight: 70\n";
	// Eight attempts per chunk.
	private static final String FREQUENT = "Frequency: 8\nSpawnHeight: randomY\nMinHeight: 70\nMaxHeight: 70\n";
	// A Rarity roll for every column of the chunk.
	private static final String SURFACE = "SpawnHeight: surface\nMinHeight: 0\nMaxHeight: 256\n";

	private static final List<List<String>> CUSTOM_OBJECT = List.of(List.of("CustomObject", "Hut"));
	private static final List<List<String>> TREE = List.of(List.of("Tree", "4", "Hut", "100"));
	// The same object twice in one line, in a second line and in a Tree() line of the same chunk.
	private static final List<List<String>> REPEATED = List.of(
		List.of("CustomObject", "Hut", "Hut"), List.of("CustomObject", "Hut"), List.of("Tree", "4", "Hut", "100"));

	// Taken on the commit before the setting existed, where a "MinDistance: 0" line is an unknown key:
	// fingerprint of the placements in order, and of the next draw from each chunk's random after its resources.
	private static final Fingerprint PARENT_RANDOM_Y = new Fingerprint(-1119173031359734453L, -6892112887212340442L);
	private static final Fingerprint PARENT_SURFACE = new Fingerprint(-4817730753265664000L, 3495149201132208842L);
	private static final Fingerprint PARENT_TREE = new Fingerprint(-5069908302467187506L, 8777506912214977680L);

	private record Placement(int x, int y, int z) {}

	private record Fingerprint(long placements, long nextDraws) {}

	private record Decorated(List<Placement> placed, long nextDraws)
	{
		Fingerprint fingerprint()
		{
			long hash = this.placed.size();
			for (Placement p : this.placed)
			{
				hash = hash * 1000003L + p.hashCode();
			}
			return new Fingerprint(hash, this.nextDraws);
		}

		List<Placement> sorted()
		{
			List<Placement> sorted = new ArrayList<>(this.placed);
			sorted.sort(Comparator.comparingInt(Placement::x).thenComparingInt(Placement::z).thenComparingInt(Placement::y));
			return sorted;
		}

		double smallestDistance()
		{
			double smallest = Double.MAX_VALUE;
			for (int i = 0; i < this.placed.size(); i++)
			{
				for (int j = i + 1; j < this.placed.size(); j++)
				{
					Placement a = this.placed.get(i);
					Placement b = this.placed.get(j);
					smallest = Math.min(smallest, Math.hypot(a.x() - b.x(), a.z() - b.z()));
				}
			}
			return smallest;
		}
	}

	@Test
	void placementsWithoutMinDistanceAreThoseOfTheParentCommit(@TempDir Path bteRoot) throws Exception
	{
		// Without the line and with an explicit 0.
		for (String off : new String[] {"", "MinDistance: 0\n"})
		{
			Decorated randomY = decorate(bteRoot, RANDOM_Y + off, CUSTOM_OBJECT, false);
			Decorated surface = decorate(bteRoot, SURFACE + off, CUSTOM_OBJECT, false);
			Decorated tree = decorate(bteRoot, RANDOM_Y + off, TREE, false);

			assertEquals(4 * RADIUS * RADIUS, randomY.placed().size());
			assertEquals(4 * RADIUS * RADIUS * 256, surface.placed().size());
			assertEquals(
				List.of(PARENT_RANDOM_Y, PARENT_SURFACE, PARENT_TREE),
				List.of(randomY.fingerprint(), surface.fingerprint(), tree.fingerprint()));
		}
	}

	@Test
	void sameObjectIsNeverCloserThanMinDistance(@TempDir Path bteRoot) throws Exception
	{
		String on = "MinDistance: " + MIN_DISTANCE + "\n";
		for (List<List<String>> resources : List.of(CUSTOM_OBJECT, TREE, REPEATED))
		{
			for (String body : new String[] {RANDOM_Y, FREQUENT, SURFACE})
			{
				Decorated placed = decorate(bteRoot, body + on, resources, false);
				String what = resources + " " + body;
				// 2048 blocks a side leaves room for about twenty cells of the grid.
				assertTrue(placed.placed().size() >= 10, what + " placements: " + placed.placed().size());
				assertTrue(placed.smallestDistance() >= MIN_DISTANCE, what + " smallest distance: " + placed.smallestDistance());
				// No saved state: a second pass in the opposite chunk order places the same objects.
				assertEquals(placed.sorted(), decorate(bteRoot, body + on, resources, true).sorted(), what);
			}
		}
	}

	/** Decorates every chunk of the square with the given resource lines, one region and one random per chunk. */
	private static Decorated decorate(Path bteRoot, String settings, List<List<String>> resourceLines, boolean reverse) throws Exception
	{
		Path presets = bteRoot.resolve(Constants.DIMENSION_PRESETS_FOLDER);
		Path objects = Files.createDirectories(presets.resolve(PRESET).resolve(Constants.OBJECTS_FOLDER));
		Files.writeString(objects.resolve("Hut.bo3"),
			"SettingsMode: WriteDisable\nTree: true\nRarity: 100\n" + settings + "Entity(0,0,0,minecraft:pig,1)\n");

		CustomObjectResourcesManager manager = new CustomObjectResourcesManager();
		CustomObjectManager objectManager = new CustomObjectManager(true, bteRoot, presets, manager);
		assertNotNull(objectManager.getGlobalObjects().getObjectByName("Hut", PRESET, bteRoot, objectManager, null, manager, null));
		List<ICustomObjectResource> resources = new ArrayList<>();
		for (List<String> line : resourceLines)
		{
			List<String> args = new ArrayList<>(line.subList(1, line.size()));
			resources.add(line.get(0).equals("Tree") ? new TreeResource(null, args) : new CustomObjectResource(null, args));
		}

		List<Placement> placed = new ArrayList<>();
		long nextDraws = 0;
		for (int i = 0; i < 4 * RADIUS * RADIUS; i++)
		{
			int index = reverse ? 4 * RADIUS * RADIUS - 1 - i : i;
			int chunkX = index / (2 * RADIUS) - RADIUS;
			int chunkZ = index % (2 * RADIUS) - RADIUS;
			DecorationArea area = new DecorationArea(ChunkCoordinate.fromChunkCoords(chunkX, chunkZ));
			IWorldGenRegion region = (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(),
				new Class<?>[] {IWorldGenRegion.class}, (proxy, m, args) -> switch (m.getName())
				{
					case "getDecorationArea" -> area;
					case "getWorldInfo" -> WORLD;
					case "getSeed" -> SEED;
					case "getPresetFolderName" -> PRESET;
					case "getHighestBlockAboveYAt" -> 64;
					case "spawnEntity" -> {
						IEntityFunction entity = (IEntityFunction) args[0];
						placed.add(new Placement((int) entity.getX(), (int) entity.getY(), (int) entity.getZ()));
						yield null;
					}
					default -> throw new UnsupportedOperationException(m.getName());
				});
			Random random = new Random(SEED ^ (chunkX * 341873128712L + chunkZ * 132897987541L));
			for (ICustomObjectResource resource : resources)
			{
				resource.spawnForChunkDecoration(null, region, random, bteRoot, objectManager, null, manager, null);
			}
			nextDraws = nextDraws * 1000003L + random.nextLong();
		}
		return new Decorated(placed, nextDraws);
	}
}
