package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.DecorationArea;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyResourceFrequencyTest
{
    private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);

    // Counts calls to the named placement method over one decorated chunk.
    private static int placements(FrequencyResourceBase resource, String method)
    {
        return placementHeights(resource, method).size();
    }

    // The y of each call to the named placement method over one decorated chunk.
    private static List<Integer> placementHeights(FrequencyResourceBase resource, String method)
    {
        DecorationArea area = new DecorationArea(ChunkCoordinate.fromChunkCoords(0, 0));
        List<Integer> heights = new ArrayList<>();
        IWorldGenRegion region = (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(),
            new Class<?>[] {IWorldGenRegion.class}, (proxy, m, args) -> {
                if (m.getName().equals("getDecorationArea")) {
                    return area;
                }
                if (m.getName().equals("getWorldInfo")) {
                    return WORLD;
                }
                if (m.getName().equals(method)) {
                    heights.add((Integer) args[2]);
                    return null;
                }
                throw new UnsupportedOperationException(m.getName());
            });
        resource.spawnForChunkDecoration(region, new Random(1));
        return heights;
    }

    @Test
    void fossilAtFullRarityIsPlacedInEveryChunk() throws Exception
    {
        assertEquals(1, placements(new FossilResource(null, List.of("100")), "placeFossil"));
        assertEquals(1, placements(new FossilResource(null, List.of("100", "0", "56")), "placeFossil"));
    }

    @Test
    void fossilWithoutAltitudesIsMeasuredFromTheSurfaceAndKeepsItsForm() throws Exception
    {
        FossilResource fossil = new FossilResource(null, List.of("100"));
        assertEquals(List.of(WORLD.maxY()), placementHeights(fossil, "placeFossil"));
        assertEquals("Fossil(100.0)", fossil.toString());
    }

    @Test
    void dungeonFrequencyOfTheFourArgumentFormIsKept() throws Exception
    {
        assertEquals(8, placements(new DungeonResource(null, List.of("8", "100", "0", "128")), "placeDungeon"));
        assertEquals(1, placements(new DungeonResource(null, List.of("100", "0", "128")), "placeDungeon"));
    }
}
