package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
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
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code VillageSize} on vanilla's own village structure, pools and houses. */
class PresetVillagesTest {

    private static final long SEED = 4L;
    private static final List<ChunkPos> CHUNKS = List.of(new ChunkPos(0, 0), new ChunkPos(-40, 17), new ChunkPos(100, -100), new ChunkPos(7, 300));

    @TempDir
    static Path directory;
    private static RegistryAccess registries;
    private static StructureTemplateManager templates;
    private static NoiseGeneratorSettings overworld;

    @BeforeAll
    static void loadVanilla() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // The generated lookup of other tests has no tags, and villages are found by theirs.
        MultiPackResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        var layers = RegistryLayer.createRegistryAccess();
        List<HolderLookup.RegistryLookup<?>> statics = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLD),
                TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC)));
        RegistryAccess.Frozen world = RegistryDataLoader.load(resources, statics, RegistryDataLoader.WORLD_REGISTRIES, Runnable::run).join();
        registries = layers.replaceFrom(RegistryLayer.WORLD, world).compositeAccess();
        templates = new StructureTemplateManager(resources, LevelStorageSource.createDefault(directory.resolve("saves")).createAccess("test"),
                DataFixers.getDataFixer(), BuiltInRegistries.BLOCK);
        overworld = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        // The first preset loaded decides the folder of the test engine, where the generator looks for DefaultPreset.
        TestDimensionPresetLoader.loadPreset(Path.of(System.getProperty("otg.resourcesDir")), "DefaultPreset");
    }

    @Test
    void theDefaultIsVanillasVillage() throws Exception {
        Generator generator = generator("VillageSize: 6");
        for (ChunkPos pos : CHUNKS) {
            StructureStart vanilla = villages().value().tryGenerateStartInChunk(generator, registries, state(generator), pos, chunk(pos), templates,
                    Level.OVERWORLD, state(generator).randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED));
            assertEquals(pieces(vanilla), pieces(village(generator, pos)));
        }
    }

    @Test
    void theBiomeDecidesTheSizeAndNothingIsOutOfReach() throws Exception {
        Generator small = generator("VillageSize: 2");
        Generator normal = generator("");
        Generator large = generator("VillageSize: 12");
        for (ChunkPos pos : CHUNKS) {
            StructureStart start = village(large, pos);
            int pieces = start.getPieces().size();
            int vanilla = village(normal, pos).getPieces().size();
            assertTrue(pieces > vanilla * 3 / 2, pieces + " pieces instead of " + vanilla);
            assertTrue(village(small, pos).getPieces().size() < vanilla);
            assertEquals(pieces(village(normal, pos)).getFirst(), pieces(start).getFirst(), "the centre stays, so /locate is right");
            assertSame(structure().value(), start.getStructure(), "saved and referenced by the registry's structure");

            int reach = PresetVillages.REFERENCE_REACH;
            BoundingBox box = start.getBoundingBox();
            assertTrue(box.minX() >> 4 >= pos.x() - reach && box.maxX() >> 4 <= pos.x() + reach
                    && box.minZ() >> 4 >= pos.z() - reach && box.maxZ() >> 4 <= pos.z() + reach, box + " from " + pos);
        }
    }

    private static List<String> pieces(StructureStart start) {
        return start.getPieces().stream().map(p -> p + " " + p.getBoundingBox()).toList();
    }

    private static StructureStart village(Generator generator, ChunkPos pos) {
        ProtoChunk chunk = chunk(pos);
        generator.createStructures(registries, state(generator), new StructureManager(null, new WorldOptions(SEED, true, false), null),
                chunk, templates, Level.OVERWORLD).join();
        return chunk.getStartForStructure(structure().value());
    }

    private static Holder<Structure> structure() {
        return registries.lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.VILLAGE_PLAINS);
    }

    /** A village in every chunk. */
    private static Holder<StructureSet> villages() {
        return Holder.direct(new StructureSet(structure(), new RandomSpreadStructurePlacement(1, 0, RandomSpreadType.LINEAR, 0)));
    }

    private static ChunkGeneratorStructureState state(Generator generator) {
        RandomState random = RandomState.createForTesting(registries.lookupOrThrow(Registries.NOISE), SEED, overworld);
        return ChunkGeneratorStructureState.createForFlat(random, SEED, ChunkPos.ZERO, generator.getBiomeSource(), Stream.of(villages()));
    }

    private static ProtoChunk chunk(ChunkPos pos) {
        return new ProtoChunk(pos, UpgradeData.EMPTY, LevelHeightAccessor.create(overworld.noiseSettings().minY(), overworld.noiseSettings().height()),
                PalettedContainerFactory.create(registries), null);
    }

    /** The generator of a preset whose only biome has the given line. */
    private static Generator generator(String line) throws Exception {
        Path root = Files.createTempDirectory(directory, "bte");
        Path biomes = Files.createDirectories(root.resolve("DimensionPresets/Villages/Biomes"));
        Files.writeString(biomes.getParent().resolve("DimensionPresetConfig.ini"), "SettingsMode: WriteDisable\nRegistryName: villages\nBiomes: Flat\n");
        Files.writeString(biomes.resolve("Flat.bc"), "BiomeHeight: 0.1\nBiomeVolatility: 0.0\nVillageType: wood\n" + line + "\n");
        DimensionPreset preset = TestDimensionPresetLoader.loadPreset(root, "Villages");
        Generator generator = new Generator(registries.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS));
        ILayerSource oneBiome = () -> (x, z) -> 0;
        BTEChunkGenerator terrain = new BTEChunkGenerator(preset, oneBiome,
                new IBiome[] {new TestBiome(preset.getBiomeConfigList().getFirst(), 0.5f)}, generator.getBteWorldInfo());
        terrain.setSeed(SEED);
        set(generator, "internalGenerator", terrain);
        set(generator, "preset", preset);
        return generator;
    }

    private static void set(Generator generator, String name, Object value) throws ReflectiveOperationException {
        Field field = SharedBTEChunkGenerator.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(generator, value);
    }

    private static final class Provider extends SharedBTEBiomeProvider {
        private final Holder<Biome> biome;

        Provider(Holder<Biome> biome) {
            super("DefaultPreset", SEED);
            this.biome = biome;
        }

        @Override
        public Holder<Biome> getNoiseBiome(int x, int y, int z) {
            return biome;
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            return Stream.of(biome);
        }

        @Override
        protected MapCodec<? extends BiomeSource> codec() {
            return null;
        }
    }

    private static final class Generator extends SharedBTEChunkGenerator {
        Generator(Holder<Biome> biome) {
            super(new Provider(biome), Holder.direct(overworld), null, Optional.empty());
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
