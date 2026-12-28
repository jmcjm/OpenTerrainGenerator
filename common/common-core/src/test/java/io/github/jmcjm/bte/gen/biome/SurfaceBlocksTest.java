package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The blocks of generated chunks, from the preset files on disk. */
class SurfaceBlocksTest {

    private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);
    private static final Set<String> SANDSTONES = Set.of("minecraft:sandstone", "minecraft:red_sandstone", "minecraft:terracotta");

    @TempDir
    Path root;

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "GroundBlock: minecraft:sand                                                                                 | minecraft:sandstone",
            "GroundBlock: minecraft:red_sand                                                                             | minecraft:red_sandstone",
            "SurfaceAndGroundControl: minecraft:red_sand, minecraft:red_sand, 10.0                                       | minecraft:red_sandstone",
            "SurfaceAndGroundControl: Iceberg minecraft:red_sand, minecraft:red_sand, 10.0                               | minecraft:red_sandstone",
            "GroundBlock: minecraft:red_sand; RedSandstoneBlock: minecraft:terracotta                                    | minecraft:terracotta",
    })
    void sandstoneHasTheColourOfItsSand(String biome, String sandstone) throws IOException {
        Set<String> found = generate("", "BiomeHeight: 1.0\n" + biome.replace("; ", "\n") + "\n");
        found.retainAll(SANDSTONES);
        assertEquals(Set.of(sandstone), found);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-64 |                                                         | true",
            "-64 | ReplacedBlocks: (minecraft:deepslate,minecraft:stone)   | false",
            "  0 |                                                         | false",
    })
    void deepslateBelongsToWorldsBelowZeroAndCanBeReplaced(int minY, String biome, boolean deepslate) throws IOException {
        Set<String> found = generate("", "BiomeHeight: 1.0\n" + (biome == null ? "" : biome + "\n"), new BTEWorldInfo(minY, 319));
        assertEquals(deepslate, found.contains("minecraft:deepslate"), found.toString());
        assertTrue(found.contains("minecraft:stone"), found.toString());
    }

    @Test
    void useWorldWaterLevelTakesTheBlocksOfTheWorldToo() throws IOException {
        String world = "WaterLevelMax: 80\nWaterBlock: minecraft:lava\nIceBlock: minecraft:blue_ice\nCooledLavaBlock: minecraft:obsidian\n";
        List<String> written = List.of("WaterLevelMax: 70", "WaterLevelMin: 5", "WaterBlock: minecraft:water",
                "IceBlock: minecraft:packed_ice", "CooledLavaBlock: minecraft:magma_block");
        String biome = "BiomeHeight: -1.8\n" + String.join("\n", written) + "\nUseWorldWaterLevel: ";

        Set<String> ofTheWorld = generate(world, biome + "true\n");
        assertTrue(ofTheWorld.contains("minecraft:lava") && !ofTheWorld.contains("minecraft:water"), ofTheWorld.toString());
        // Loading a preset writes its biome files again.
        List<String> saved = Files.readAllLines(this.root.resolve("DimensionPresets/Test/Biomes/Land.bc"));
        assertEquals(written, written.stream().filter(saved::contains).toList(), "the biome file keeps its own values");

        Set<String> ofTheBiome = generate(world, biome + "false\n");
        assertTrue(ofTheBiome.contains("minecraft:water") && !ofTheBiome.contains("minecraft:lava"), ofTheBiome.toString());
    }

    // RavineMinLength: 1, as in Flatlands of OTG 1.12.2, ended in an exception. The hashes of 4 and more are those of existing worlds.
    @ParameterizedTest
    @CsvSource({"1, 3, 45558257", "4, 7, 121868092", "84, 112, -1832946789"})
    void ravinesOfEveryLengthAreCarved(int min, int max, int expected) throws IOException {
        BTEChunkGenerator generator = generator("RavineRarity: 100\nRavineMinLength: " + min + "\nRavineMaxLength: " + max + "\n", "BiomeHeight: 1.0\n", WORLD);
        Chunk chunk = new Chunk(ChunkCoordinate.fromChunkCoords(0, 0));
        generator.populateNoise(WORLD, chunk, chunk.coordinate, ObjectLists.emptyList(), new Random(1L));
        generator.carve(chunk, 1L, new BitSet(), false, true);
        List<Integer> carved = chunk.blocks.entrySet().stream()
                .filter(block -> block.getValue().isMaterial(LocalMaterials.CAVE_AIR)).map(Map.Entry::getKey).sorted().toList();
        assertEquals(expected, carved.hashCode(), carved.size() + " blocks");
    }

    /** The kinds of block in a few chunks of a world with one biome. */
    private Set<String> generate(String presetLines, String biomeLines) throws IOException {
        return generate(presetLines, biomeLines, WORLD);
    }

    private Set<String> generate(String presetLines, String biomeLines, BTEWorldInfo world) throws IOException {
        BTEChunkGenerator generator = generator(presetLines, biomeLines, world);
        Set<String> found = new TreeSet<>();
        for (int chunkX = 0; chunkX < 4; chunkX++) {
            Chunk chunk = new Chunk(ChunkCoordinate.fromChunkCoords(chunkX * 8, 0));
            generator.populateNoise(world, chunk, chunk.coordinate, ObjectLists.emptyList(), new Random(chunkX));
            chunk.blocks.values().forEach(block -> found.add(block.getRegistryName()));
        }
        return found;
    }

    private BTEChunkGenerator generator(String presetLines, String biomeLines, BTEWorldInfo world) throws IOException {
        Path presetDir = this.root.resolve("DimensionPresets/Test");
        Files.createDirectories(presetDir.resolve("Biomes"));
        Files.writeString(presetDir.resolve("Biomes/Land.bc"), "ConfigVersion: 3\nBiomeVolatility: 0.1\n" + biomeLines);
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"),
                "ConfigVersion: 3\nSettingsMode: WriteAll\nBiomeMode: Normal\nDefaultOceanBiome: Land\nBiomeGroup(Land, 0, 100, Land)\n" + presetLines);
        PresetLayers layers = PresetLayers.load(presetDir, 1L);
        int land = layers.names().entrySet().stream().filter(e -> e.getValue().equals("Land")).findFirst().orElseThrow().getKey();
        BTEChunkGenerator generator = new BTEChunkGenerator(layers.preset(), () -> (x, z) -> land, layers.biomes(), world);
        generator.setSeed(1L);
        return generator;
    }

    private static final class Chunk extends ChunkBuffer {
        private final ChunkCoordinate coordinate;
        private final Map<Integer, LocalMaterialData> blocks = new HashMap<>();

        private Chunk(ChunkCoordinate coordinate) {
            this.coordinate = coordinate;
        }

        @Override
        public ChunkCoordinate getChunkCoordinate() {
            return this.coordinate;
        }

        @Override
        public void setBlock(int x, int y, int z, LocalMaterialData material) {
            this.blocks.put((y + 64) * 256 + x * 16 + z, material);
        }

        @Override
        public LocalMaterialData getBlock(int x, int y, int z) {
            return this.blocks.getOrDefault((y + 64) * 256 + x * 16 + z, LocalMaterials.AIR);
        }
    }
}
