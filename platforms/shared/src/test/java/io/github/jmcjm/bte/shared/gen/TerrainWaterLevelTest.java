package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeResolver;
import io.github.jmcjm.bte.gen.biome.layers.util.CachingLayerContext;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ILayerSource;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The height that structures and cave biomes ask for: the ground, or the water that BTE's terrain really has. */
class TerrainWaterLevelTest {

    private static HolderLookup.Provider lookup;
    private static NoiseGeneratorSettings overworld;
    private static DimensionPreset defaultPreset;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        lookup = VanillaRegistries.createWorldLookup();
        overworld = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        // The first preset loaded decides the folder of the test engine, where the generator looks for DefaultPreset.
        defaultPreset = TestDimensionPresetLoader.loadPreset(Path.of(System.getProperty("bte.resourcesDir")), "DefaultPreset");
    }

    // NoiseColumn throws when air is set as a fluid, and the chunk of the structure never finished.
    @Test
    void aSeaOfAirIsAsHighAsItsFloor() throws Exception {
        Generator generator = generator(defaultPreset, Blocks.AIR.defaultBlockState());
        assertSeaFloorIsTheSurface(generator);
    }

    @Test
    void lowLandLiesAboveTheWaterLevelOfItsPreset(@TempDir Path bteRoot) throws Exception {
        Path folder = Files.createDirectories(bteRoot.resolve("DimensionPresets/Low"));
        Files.createDirectories(folder.resolve("Biomes"));
        Files.writeString(folder.resolve("DimensionPresetConfig.ini"), "SettingsMode: WriteDisable\nRegistryName: low\nWaterLevelMax: 15\n");
        Generator generator = generator(TestDimensionPresetLoader.loadPreset(bteRoot, "Low"), Blocks.WATER.defaultBlockState());
        assertSeaFloorIsTheSurface(generator);
        assertEquals(63, generator.getSeaLevel(), "Minecraft counts the snow line from here, OTG 1.12 did so from Y 64 in every preset");
    }

    // Moss and azaleas of lush caves grew on open land. Minecraft blurs biome borders, so a biome colours blocks from 2
    // before the corner of its quart to 5 behind it.
    @Test
    void caveBiomesStayBelowTheGroundOfHillsAndOfTheSea(@TempDir Path bteRoot) throws Exception {
        Path folder = Files.createDirectories(bteRoot.resolve("DimensionPresets/Caves"));
        Files.createDirectories(folder.resolve("Biomes"));
        Files.writeString(folder.resolve("DimensionPresetConfig.ini"), "SettingsMode: WriteDisable\nRegistryName: caves\n");
        Files.writeString(folder.resolve("Biomes/Hills.bc"), "SettingsMode: WriteDisable\nBiomeHeight: 0.0\nBiomeVolatility: 0.8\n");
        Files.writeString(folder.resolve("Biomes/Cave.bc"), "SettingsMode: WriteDisable\nIsUndergroundBiome: true\nUndergroundBiomeRarity: 100\n");
        DimensionPreset preset = TestDimensionPresetLoader.loadPreset(bteRoot, "Caves");
        IBiome[] biomes = {new TestBiome(biome(preset, "Hills"), 0.5f), new TestBiome(biome(preset, "Cave"), 0.5f)};
        Generator generator = generator(preset, Blocks.WATER.defaultBlockState(), biomes);
        Method install = SharedBTEChunkGenerator.class.getDeclaredMethod("installSurfaceHeightEstimators");
        install.setAccessible(true);
        install.invoke(generator);
        Provider provider = (Provider) generator.getBiomeSource();
        Holder<Biome> cave = Holder.Reference.createStandAlone(new HolderOwner<>() {}, Biomes.LUSH_CAVES);
        provider.getKeyLookup().put(0, Holder.Reference.createStandAlone(new HolderOwner<>() {}, Biomes.PLAINS));
        provider.getKeyLookup().put(1, cave);
        set(SharedBTEBiomeProvider.class, provider, "layer", ThreadLocal.withInitial(
                () -> new CachingLayerContext(1024, 1L, 0L).createSampler((x, z) -> 0)));
        set(SharedBTEBiomeProvider.class, provider, "undergroundResolver", new UndergroundBiomeResolver(biomes, 1L, null));

        int columns = 0;
        int seaColumns = 0;
        int blocks = 0;
        int open = 0;
        for (int x = 0; x < 512; x += 4) {
            for (int z = 0; z < 512; z += 4) {
                int top = 200;
                while (top > 0 && provider.getNoiseBiome(x >> 2, top >> 2, z >> 2) != cave) {
                    top -= 4;
                }
                if (top <= 0) {
                    continue;
                }
                columns++;
                seaColumns += generator.estimateSolidSurfaceHeight(x, z) < 55 ? 1 : 0;
                for (int blockX = x - 2; blockX <= x + 5; blockX++) {
                    for (int blockZ = z - 2; blockZ <= z + 5; blockZ++) {
                        int ground = generator.estimateSolidSurfaceHeight(blockX, blockZ) - 1;
                        blocks++;
                        open += top + 5 >= ground ? 1 : 0;
                    }
                }
            }
        }
        assertTrue(columns > 1000 && seaColumns > 100, columns + " columns with caves, " + seaColumns + " of them under the sea");
        // The ground is only known at the corners of quarts; under an overhang it can dip between them.
        assertTrue(open < blocks / 1000, open + " of " + blocks + " blocks of open ground lie in a cave biome");
    }

    private static void assertSeaFloorIsTheSurface(Generator generator) {
        int floor = height(generator, Heightmap.Types.OCEAN_FLOOR_WG);
        assertTrue(floor > overworld.noiseSettings().minY() && floor < 63, "the sea floor, but was " + floor);
        assertEquals(floor, height(generator, Heightmap.Types.WORLD_SURFACE_WG));
    }

    private static int height(Generator generator, Heightmap.Types type) {
        LevelHeightAccessor level = LevelHeightAccessor.create(overworld.noiseSettings().minY(), overworld.noiseSettings().height());
        return generator.getFirstFreeHeight(0, 0, type, level,
                RandomState.createForTesting(lookup.lookupOrThrow(Registries.NOISE), 1L, generator.settings.value()));
    }

    private static BiomeConfig biome(DimensionPreset preset, String name) {
        return preset.getBiomeConfigList().stream()
                .filter(b -> b.getIdentitySettings().getBiomeName().equals(name)).findFirst().orElseThrow();
    }

    /** A generator for the preset, with DefaultPreset's Ocean everywhere. */
    private static Generator generator(DimensionPreset preset, BlockState water) throws Exception {
        return generator(preset, water, new IBiome[] {new TestBiome(biome(defaultPreset, "Ocean"), 0.5f)});
    }

    /** A generator for the preset, with the first biome everywhere. */
    private static Generator generator(DimensionPreset preset, BlockState water, IBiome[] biomes) throws Exception {
        Generator generator = new Generator(new NoiseGeneratorSettings(overworld.noiseSettings(), water,
                overworld.noiseRouter(), overworld.materialRule(), overworld.spawnTarget(), overworld.seaLevel(),
                overworld.disableMobGeneration(), Optional.empty(), overworld.useLegacyRandomSource(), overworld.debugFunctions()));
        ILayerSource oneBiome = () -> (x, z) -> 0;
        BTEChunkGenerator terrain = new BTEChunkGenerator(preset, oneBiome, biomes, generator.getBteWorldInfo());
        terrain.setSeed(1L);
        set(SharedBTEChunkGenerator.class, generator, "internalGenerator", terrain);
        set(SharedBTEChunkGenerator.class, generator, "preset", preset);
        return generator;
    }

    private static void set(Class<?> owner, Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static final class Provider extends SharedBTEBiomeProvider {
        Provider() {
            super("DefaultPreset", 1L);
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            return Stream.empty();
        }

        @Override
        protected MapCodec<? extends BiomeSource> codec() {
            return null;
        }
    }

    private static final class Generator extends SharedBTEChunkGenerator {
        Generator(NoiseGeneratorSettings settings) {
            super(new Provider(), Holder.direct(settings), null, Optional.empty());
        }

        @Override
        protected MapCodec<? extends ChunkGenerator> codec() {
            return null;
        }

        @Override
        protected SharedWorldGenRegion createWorldGenRegion(String presetFolderName, WorldGenLevel level, ChunkAccess chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected ChunkBuffer createChunkBuffer(ChunkAccess chunk) {
            throw new UnsupportedOperationException();
        }

        @Override
        protected BiomeGenerationSettings getBiomeGenerationSettings(IBiome biome) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Boolean checkHasVanillaStructureWithoutLoading(ServerLevel level, ChunkCoordinate chunkCoord) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int getHighestBlockYInUnloadedChunk(ServerLevel level, int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
            throw new UnsupportedOperationException();
        }

        @Override
        public LocalMaterialData getMaterialInUnloadedChunk(ServerLevel level, int x, int y, int z) {
            throw new UnsupportedOperationException();
        }
    }
}
