package com.pg85.otg.gen.biome;

import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.test.preset.TestDimensionPresetLoader;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.gen.OTGWorldInfo;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.materials.LocalMaterials;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The blocks of generated chunks, from the preset files on disk. */
class SurfaceBlocksTest {

    private static final OTGWorldInfo WORLD = new OTGWorldInfo(-64, 319);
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

    /** The kinds of block in a few chunks of a world with one biome. */
    private Set<String> generate(String presetLines, String biomeLines) throws IOException {
        Path presetDir = this.root.resolve("DimensionPresets/Test");
        Files.createDirectories(presetDir.resolve("Biomes"));
        Files.writeString(presetDir.resolve("Biomes/Land.bc"), "ConfigVersion: 3\nBiomeVolatility: 0.1\n" + biomeLines);
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"),
                "ConfigVersion: 3\nSettingsMode: WriteAll\nBiomeMode: Normal\nDefaultOceanBiome: Land\nBiomeGroup(Land, 0, 100, Land)\n" + presetLines);
        PresetLayers layers = PresetLayers.load(presetDir, 1L);
        int land = layers.names().entrySet().stream().filter(e -> e.getValue().equals("Land")).findFirst().orElseThrow().getKey();
        OTGChunkGenerator generator = new OTGChunkGenerator(layers.preset(), () -> (x, z) -> land, layers.biomes(), WORLD);
        generator.setSeed(1L);
        Set<String> found = new TreeSet<>();
        for (int chunkX = 0; chunkX < 4; chunkX++) {
            Chunk chunk = new Chunk(ChunkCoordinate.fromChunkCoords(chunkX * 8, 0));
            generator.populateNoise(WORLD, chunk, chunk.coordinate, ObjectLists.emptyList(), new Random(chunkX));
            chunk.blocks.values().forEach(block -> found.add(block.getRegistryName()));
        }
        return found;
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
