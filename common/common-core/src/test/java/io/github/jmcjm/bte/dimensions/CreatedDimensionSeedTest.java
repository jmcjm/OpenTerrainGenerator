package io.github.jmcjm.bte.dimensions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;

/**
 * The files that a world keeps for {@code /bte dimension create}: Minecraft builds the dimension from the datapack file
 * after a restart, and the seed shown to players comes from the storage. Both must name the seed it generates from.
 */
class CreatedDimensionSeedTest {

    private static final long WORLD_SEED = 1234;

    @BeforeAll
    static void initHeadless() {
        // Same root as the other tests of this JVM: only the first initHeadless call takes effect.
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @Test
    void oldDimensionsKeepTheWorldSeedAndNewOnesTheirOwn(@TempDir Path world) throws Exception {
        // A world of a version whose stored seed was never applied
        Files.writeString(world.resolve("otg_world_data.json"), """
                {"version": 2, "dimensions": {"old": {"name": "old", "preset": "Old", "seed": 99, "created": 5}},
                 "gameRules": {}, "worldPreset": null, "portals": {}}""");

        BTEWorldStorage storage = new BTEWorldStorage(world);
        storage.load(WORLD_SEED);
        storage.addDimension(DimensionInfo.create("New", 42));

        BTEWorldStorage restarted = new BTEWorldStorage(world);
        restarted.load(WORLD_SEED);
        assertSeed(world, restarted, "old", WORLD_SEED);
        assertSeed(world, restarted, "new", 42);
    }

    @Test
    void repairKeepsTheSeedAfterAnOlderVersionRewroteTheFile(@TempDir Path world) throws Exception {
        BTEWorldStorage storage = new BTEWorldStorage(world);
        storage.load(WORLD_SEED);
        storage.addDimension(DimensionInfo.create("New", 42));
        Path dimensions = Files.createDirectories(world.resolve("datapacks/bte/data/bte/dimension"));
        for (String broken : new String[] { "a", "z" }) {
            Files.writeString(dimensions.resolve(broken + ".json"), "{");
        }
        Files.writeString(dimensions.resolve("new.json"), """
                {"type": "bte:new", "generator": {"type": "bte:bte", "settings": "minecraft:overworld",
                 "biome_source": {"type": "bte:bte", "preset_name": "New", "seed": 42}}}""");

        new DimensionDatapack(world.resolve("datapacks")).repairDimensionFiles(BTEWorldStorage.readSeeds(world), preset -> "bte:type");

        JsonNode generator = new ObjectMapper().readTree(dimensions.resolve("new.json").toFile()).get("generator");
        assertEquals("New", generator.path("preset_name").asText());
        assertEquals(42, generator.path("dimension_seed").asLong());
    }

    @Test
    void minecraftDoesNotReadADimensionWhosePresetIsMissing(@TempDir Path world) throws Exception {
        DimensionDatapack datapack = new DimensionDatapack(world.resolve("datapacks"));
        datapack.createDimensionFiles(DimensionInfo.create("New", 42), "bte:new");
        Path file = world.resolve("datapacks/bte/data/bte/dimension/new.json");
        String content = Files.readString(file);

        datapack.repairDimensionFiles(Map.of(), preset -> null);
        assertFalse(Files.exists(file));

        datapack.repairDimensionFiles(Map.of(), preset -> "bte:new");
        assertEquals(content, Files.readString(file));
    }

    private static void assertSeed(Path world, BTEWorldStorage storage, String name, long seed) throws Exception {
        DimensionInfo info = storage.getDimension(name).orElseThrow();
        assertEquals(seed, info.getSeed());

        new DimensionDatapack(world.resolve("datapacks")).createDimensionFiles(info, "bte:type");
        JsonNode generator = new ObjectMapper()
                .readTree(world.resolve("datapacks/bte/data/bte/dimension/" + name + ".json").toFile()).get("generator");
        assertEquals(info.getPreset(), generator.path("preset_name").asText(), "read from the generator object itself");
        assertEquals(seed, generator.path("dimension_seed").asLong());
    }
}
