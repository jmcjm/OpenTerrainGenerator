package com.pg85.otg.shared.gen;

import com.mojang.serialization.MapCodec;
import com.pg85.otg.config.biome.BiomeConfig;
import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.ILayerSource;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.biome.SharedOTGBiomeProvider;
import com.pg85.otg.test.biome.TestBiome;
import com.pg85.otg.test.preset.TestDimensionPresetLoader;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The height structures ask for: the ground, or the water that OTG's terrain really has. */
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
        defaultPreset = TestDimensionPresetLoader.loadPreset(Path.of(System.getProperty("otg.resourcesDir")), "DefaultPreset");
    }

    // NoiseColumn throws when air is set as a fluid, and the chunk of the structure never finished.
    @Test
    void aSeaOfAirIsAsHighAsItsFloor() throws Exception {
        Generator generator = generator(defaultPreset, Blocks.AIR.defaultBlockState());
        assertSeaFloorIsTheSurface(generator);
    }

    @Test
    void lowLandLiesAboveTheWaterLevelOfItsPreset(@TempDir Path otgRoot) throws Exception {
        Path folder = Files.createDirectories(otgRoot.resolve("DimensionPresets/Low"));
        Files.createDirectories(folder.resolve("Biomes"));
        Files.writeString(folder.resolve("DimensionPresetConfig.ini"), "SettingsMode: WriteDisable\nRegistryName: low\nWaterLevelMax: 15\n");
        Generator generator = generator(TestDimensionPresetLoader.loadPreset(otgRoot, "Low"), Blocks.WATER.defaultBlockState());
        assertSeaFloorIsTheSurface(generator);
        assertEquals(63, generator.getSeaLevel(), "Minecraft counts the snow line from here, OTG 1.12 did so from Y 64 in every preset");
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

    /** A generator for the preset, with DefaultPreset's Ocean everywhere. */
    private static Generator generator(DimensionPreset preset, BlockState water) throws Exception {
        BiomeConfig ocean = defaultPreset.getBiomeConfigList().stream()
                .filter(b -> b.getIdentitySettings().getBiomeName().equals("Ocean")).findFirst().orElseThrow();
        Generator generator = new Generator(new NoiseGeneratorSettings(overworld.noiseSettings(), water,
                overworld.noiseRouter(), overworld.materialRule(), overworld.spawnTarget(), overworld.seaLevel(),
                overworld.disableMobGeneration(), Optional.empty(), overworld.useLegacyRandomSource(), overworld.debugFunctions()));
        ILayerSource oneBiome = () -> (x, z) -> 0;
        OTGChunkGenerator terrain = new OTGChunkGenerator(preset, oneBiome, new IBiome[] {new TestBiome(ocean, 0.5f)}, generator.getOtgWorldInfo());
        terrain.setSeed(1L);
        set(generator, "internalGenerator", terrain);
        set(generator, "preset", preset);
        return generator;
    }

    private static void set(Generator generator, String name, Object value) throws ReflectiveOperationException {
        Field field = SharedOTGChunkGenerator.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(generator, value);
    }

    private static final class Provider extends SharedOTGBiomeProvider {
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

    private static final class Generator extends SharedOTGChunkGenerator {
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
