package io.github.jmcjm.bte.client.preview.biome;

import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.config.PluginConfig;
import io.github.jmcjm.bte.config.io.SimpleSettingsMap;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.test.engine.TestBTEEngine;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The preview of a biome with unsaved changes against the chunks of a preset that has these changes on disk. */
class BiomePreviewTest {

    private static final long SEED = 12345L;
    private static final int SIZE = 64;
    private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);
    private static final List<String> SAVED = List.of("ConfigVersion: 3", "BiomeHeight: 2.0");
    // Names every block that the ground uses: a default keeps the material reader of the test that asked for it first.
    private static final List<String> EDITED = List.of("ConfigVersion: 3", "BiomeHeight: 0.0", "BiomeVolatility: 1.0",
            "StoneBlock: minecraft:end_stone", "SurfaceBlock: minecraft:moss_block", "GroundBlock: minecraft:clay",
            "UnderWaterSurfaceBlock: minecraft:gravel", "SandstoneBlock: minecraft:sandstone", "RedSandstoneBlock: minecraft:red_sandstone",
            "SurfaceAndGroundControl: minecraft:podzol, minecraft:dirt, minecraft:dirt, -0.5, minecraft:red_sand, minecraft:sandstone, minecraft:sandstone, 0.5",
            "UseWorldWaterLevel: false", "WaterLevelMax: 113", "WaterBlock: minecraft:lava",
            "ReplacedBlocks: (minecraft:clay,minecraft:mud)",
            "CustomHeightControl: 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 60, 0");

    private static RegistryAccess registries;
    private Object engineBefore;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        TestDimensionPresetLoader.initHeadless(Path.of(System.getProperty("bte.resourcesDir")));
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
        HolderLookup.Provider vanilla = VanillaRegistries.createWorldLookup();
        Stream<ResourceKey<? extends Registry<?>>> filled = Stream.of(Registries.BIOME, Registries.PLACED_FEATURE,
                Registries.CARVER, Registries.NOISE, Registries.NOISE_SETTINGS, Registries.DIMENSION_TYPE);
        registries = new RegistryAccess.ImmutableRegistryAccess(Stream.concat(
                filled.map(key -> registry(vanilla, key)),
                Stream.of(new MappedRegistry<>(Registries.MATERIAL_RULE, Lifecycle.stable()).freeze())).toList());
    }

    /** Previews read objects from the folder of the engine, which the other tests share. */
    @BeforeEach
    void ownEngine(@TempDir Path root) throws Exception {
        BTEEngine engine = new TestBTEEngine(root);
        set(BTEEngine.class, engine, "pluginConfig", new PluginConfig(new SimpleSettingsMap("BTE.ini", root.resolve("BTE.ini")), root.resolve("BTE.ini")));
        this.engineBefore = set(BTE.class, null, "Engine", engine);
    }

    @AfterEach
    void restoreEngine() throws Exception {
        set(BTE.class, null, "Engine", this.engineBefore);
    }

    private static Object set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object before = field.get(target);
        field.set(target, value);
        return before;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Registry<?> registry(HolderLookup.Provider vanilla, ResourceKey<? extends Registry<?>> key) {
        MappedRegistry registry = new MappedRegistry(key, Lifecycle.stable());
        HolderLookup<?> lookup = vanilla.lookupOrThrow((ResourceKey) key);
        lookup.listElements().forEach(element -> {
            Holder.Reference holder = element;
            // The noise settings that BTE registers for a preset; without modern caves only their height counts.
            ResourceKey<?> name = holder.key().equals(NoiseGeneratorSettings.OVERWORLD)
                    ? ResourceKey.create(Registries.NOISE_SETTINGS, Identifier.parse("bte:test")) : holder.key();
            registry.register(name, holder.value(), RegistrationInfo.BUILT_IN);
        });
        return registry.freeze();
    }

    @Test
    void showsTheBlocksOfTheWorld(@TempDir Path root) throws Exception {
        DimensionPreset saved = preset(root.resolve("saved/Test"), SAVED);
        BiomePreview preview = new BiomePreview(registries, saved, "Land", root.resolve("saved/Test/Biomes/Land.bc"), EDITED);
        BiomePreview.Result result = preview.generate(new BiomePreview.Request(SEED, SIZE, false), text -> {}, () -> false);
        assertNotNull(result.place());

        IBiome[] biomes = {new TestBiome(preset(root.resolve("edited/Test"), EDITED).getBiomeConfigList().getFirst(), 0.5f)};
        BTEChunkGenerator world = new BTEChunkGenerator(preset(root.resolve("edited/Test"), EDITED), () -> (x, z) -> 0, biomes, WORLD);
        world.setSeed(BiomeManager.obfuscateSeed(SEED));
        Set<Block> compared = new HashSet<>();
        int lowest = result.world().getMinY();
        while (result.world().getBlockState(new BlockPos(0, lowest, 0)).isAir()) {
            lowest++;
        }
        for (int chunkX = 0; chunkX < SIZE / 16; chunkX++) {
            for (int chunkZ = 0; chunkZ < SIZE / 16; chunkZ++) {
                Chunk chunk = new Chunk(ChunkCoordinate.fromChunkCoords(result.place().x() + chunkX, result.place().z() + chunkZ));
                // As SharedBTEChunkGenerator.getRandomFromChunkCoord seeds a chunk.
                long chunkSeed = BiomeManager.obfuscateSeed(SEED) + chunk.coordinate.getChunkX() * 341873128712L + chunk.coordinate.getChunkZ() * 132897987541L;
                world.populateNoise(WORLD, chunk, chunk.coordinate, ObjectLists.emptyList(), new Random(chunkSeed));
                for (int i = 0; i < 256; i++) {
                    for (int y = lowest; y <= WORLD.maxY(); y++) {
                        BlockState expected = ((SharedMaterialData) chunk.getBlock(i >> 4, y, i & 15)).getState();
                        BlockPos pos = new BlockPos(chunkX * 16 + (i >> 4), y, chunkZ * 16 + (i & 15));
                        assertEquals(expected, result.world().getBlockState(pos), "at " + pos.toShortString());
                        compared.add(expected.getBlock());
                    }
                }
            }
        }
        assertTrue(compared.containsAll(Set.of(Blocks.END_STONE, Blocks.LAVA, Blocks.RED_SAND, Blocks.SANDSTONE, Blocks.PODZOL)), compared.toString());
    }

    /** Decoration needs mixins, which do not run here, so this asks for the object as the decoration of a chunk does. */
    @Test
    void readsObjectsFromDiskAgain() throws Exception {
        Path folder = BTE.getEngine().getPresetsDirectory().resolve("Test");
        BiomePreview preview = new BiomePreview(registries, preset(folder, SAVED), "Land", folder.resolve("Biomes/Land.bc"), EDITED);
        writeMarker(folder, 5);
        assertEquals(5, markerFrequency());

        writeMarker(folder, 6);
        preview.generate(new BiomePreview.Request(SEED, 16, false), text -> {}, () -> false);
        assertEquals(6, markerFrequency());

        writeMarker(folder, 7);
        PresetReloader.reload();
        assertEquals(7, markerFrequency());
    }

    private static void writeMarker(Path preset, int frequency) throws Exception {
        Files.write(Files.createDirectories(preset.resolve("Objects")).resolve("Marker.bo3"),
                List.of("Frequency: " + frequency, "Block(0,1,0,minecraft:stone)"));
    }

    private static int markerFrequency() {
        BTEEngine engine = BTE.getEngine();
        CustomObjectManager objects = engine.getCustomObjectManager();
        return ((BO3) objects.getGlobalObjects().getObjectByName("Marker", "Test", engine.getBTERootFolder(), objects,
                BTEMaterialReader.get(), engine.getCustomObjectResourcesManager(), mod -> false)).getConfig().getFrequency();
    }

    private static DimensionPreset preset(Path folder, List<String> biome) throws Exception {
        Files.createDirectories(folder.resolve("Biomes"));
        Files.write(folder.resolve("Biomes/Land.bc"), biome);
        Files.write(folder.resolve("DimensionPresetConfig.ini"), List.of("ConfigVersion: 3", "RegistryName: test",
                "DimensionType: OVERWORLD", "DefaultOceanBiome: Land", "BiomeGroup(Land, 0, 100, Land)", "RiversEnabled: false", "BedrockBlock: minecraft:bedrock",
                "UseModernCaves: false", "CavesEnabled: false", "RavinesEnabled: false", "OreVeinsEnabled: false"));
        return LocalDimensionPresetLoader.loadPreset(folder);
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

        // SurfaceAndGroundControl asks with world coordinates, the noise fill with those of the chunk.
        @Override
        public void setBlock(int x, int y, int z, LocalMaterialData material) {
            this.blocks.put((y + 64) * 256 + (x & 15) * 16 + (z & 15), material);
        }

        @Override
        public LocalMaterialData getBlock(int x, int y, int z) {
            return this.blocks.getOrDefault((y + 64) * 256 + (x & 15) * 16 + (z & 15), LocalMaterials.AIR);
        }
    }
}
