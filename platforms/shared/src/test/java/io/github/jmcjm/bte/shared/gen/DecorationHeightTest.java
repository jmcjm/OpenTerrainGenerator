package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.gen.resource.OreResource;
import io.github.jmcjm.bte.gen.surface.FrozenSurfaceHelper;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ILayerSource;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.BlackholeTickAccess;
import net.minecraft.world.ticks.ScheduledTick;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Resources, snow and ice find the top of the objects placed before them, in chunks with Minecraft's own heightmaps and ticks. */
class DecorationHeightTest {

    private static final int ISLAND_TOP = 100;
    // Every switch is off.
    private static final IPluginConfig PLUGIN_CONFIG = (IPluginConfig) Proxy.newProxyInstance(IPluginConfig.class.getClassLoader(),
        new Class<?>[] {IPluginConfig.class}, (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null);

    @BeforeAll
    static void bootstrap() throws ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bindTag(Blocks.CHERRY_LEAVES, BlockTags.LEAVES);
        bindTag(Blocks.AZALEA_LEAVES, BlockTags.LEAVES);
    }

    @Test
    void resourcesSeeTheBlocksOfEarlierObjects() throws Exception {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion region = region(chunks, 0.8f);
        fill(region, Blocks.STONE.defaultBlockState(), ISLAND_TOP - 9, ISLAND_TOP);

        assertEquals(ISLAND_TOP + 1, region.getHighestBlockAboveYAt(8, 8), "where Tree() and objects start");
        new OreResource(null, List.of("minecraft:coal_ore", "16", "20", "100", "90", "100", "minecraft:stone"))
                .spawnForChunkDecoration(region, new Random(1));
        assertTrue(count(chunks.get(new ChunkPos(0, 0)), Blocks.COAL_ORE.defaultBlockState()) > 0, "Ore() in the island");
    }

    @Test
    void disableOreGenKeepsOresOfEveryRockOut(@TempDir Path bteRoot) throws Exception {
        bindTag(Blocks.DEEPSLATE_COAL_ORE, BlockTags.ORES);
        // Stands in for the ore of another mod.
        bindTag(Blocks.CALCITE, TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores")));
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        DimensionPreset defaultPreset = defaultPreset();
        Files.createDirectories(bteRoot.resolve("DimensionPresets/NoOre/Biomes"));
        Files.writeString(bteRoot.resolve("DimensionPresets/NoOre/DimensionPresetConfig.ini"),
                "SettingsMode: WriteDisable\nRegistryName: no_ore\nDisableOreGen: true\n");
        SharedWorldGenRegion region = region(chunks, 0.8f, defaultPreset, TestDimensionPresetLoader.loadPreset(bteRoot, "NoOre"));
        fill(region, Blocks.STONE.defaultBlockState(), ISLAND_TOP - 9, ISLAND_TOP);

        for (Block block : List.of(Blocks.DEEPSLATE_COAL_ORE, Blocks.CALCITE, Blocks.GRANITE)) {
            new OreResource(null, List.of(BuiltInRegistries.BLOCK.getKey(block).toString(), "16", "20", "100", "90", "100", "minecraft:stone"))
                    .spawnForChunkDecoration(region, new Random(1));
            assertEquals(block == Blocks.GRANITE, count(chunks.get(new ChunkPos(0, 0)), block.defaultBlockState()) > 0, block.toString());
        }
    }

    // The test bootstrap binds no block tags.
    private static void bindTag(Block block, TagKey<Block> tag) throws ReflectiveOperationException {
        Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bind.setAccessible(true);
        bind.invoke(block.builtInRegistryHolder(), List.of(tag));
    }

    // Only its own chunk: the next one is not decorated yet, and trees and plants do not grow on snow.
    @Test
    void snowCoversTheGroundAndTheTreesOfTheDecoratedChunk() {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion region = region(chunks, 0.0f);
        fill(region, Blocks.GRASS_BLOCK.defaultBlockState(), 64, 64);
        region.setBlock(8, 70, 8, SharedMaterialData.ofBlockState(Blocks.SPRUCE_LEAVES.defaultBlockState()));

        FrozenSurfaceHelper.freezeChunk(region, ChunkCoordinate.fromChunkCoords(0, 0));

        assertEquals(Blocks.SNOW.defaultBlockState(), chunks.get(new ChunkPos(0, 0)).getBlockState(new BlockPos(8, 71, 8)), "on the leaves");
        assertEquals(255, count(chunks.get(new ChunkPos(0, 0)), Blocks.SNOW.defaultBlockState()) - 1, "on the ground");
        assertEquals(0, count(chunks.get(new ChunkPos(1, 0)), Blocks.SNOW.defaultBlockState()), "in the next chunk");
    }

    // An object that reaches into a chunk with finished snow brings bare ground. Untouched columns keep what they have.
    @Test
    void snowCoversWhatObjectsPutIntoChunksDecoratedEarlier() {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        chunks.get(new ChunkPos(1, 0)).setPersistedStatus(ChunkStatus.FEATURES);
        fill(region(chunks, 0.0f), Blocks.GRASS_BLOCK.defaultBlockState(), 64, 64);
        SharedWorldGenRegion region = region(chunks, 0.0f);
        for (int z = 0; z < 16; z++) {
            for (int x = -4; x < 26; x++) {
                region.setBlock(x, 65, z, SharedMaterialData.ofBlockState(Blocks.STONE.defaultBlockState()));
            }
        }

        region.freezeDecoratedNeighbours(chunk -> (x, z) -> FrozenSurfaceHelper.freezeColumn(region, x, z));

        assertEquals(160, count(chunks.get(new ChunkPos(1, 0)), Blocks.SNOW.defaultBlockState()), "decorated earlier");
        assertEquals(0, count(chunks.get(new ChunkPos(-1, 0)), Blocks.SNOW.defaultBlockState()), "decorated later");
    }

    // Distant Horizons freezes such a chunk once more afterwards.
    @Test
    void deepSnowDoesNotGrowWhenItsColumnIsFrozenAgain(@TempDir Path bteRoot) throws Exception {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        DimensionPreset defaultPreset = defaultPreset();
        Files.createDirectories(bteRoot.resolve("DimensionPresets/DeepSnow/Biomes"));
        Files.writeString(bteRoot.resolve("DimensionPresets/DeepSnow/DimensionPresetConfig.ini"),
                "SettingsMode: WriteDisable\nRegistryName: deep_snow\nBetterSnowFall: true\n");
        DimensionPreset deepSnow = TestDimensionPresetLoader.loadPreset(bteRoot, "DeepSnow");
        SharedWorldGenRegion earlier = region(chunks, -0.5f, defaultPreset, deepSnow);
        fill(earlier, Blocks.GRASS_BLOCK.defaultBlockState(), 60, 64);
        ProtoChunk neighbour = chunks.get(new ChunkPos(1, 0));
        FrozenSurfaceHelper.freezeChunk(earlier, ChunkCoordinate.fromChunkCoords(1, 0));
        neighbour.setPersistedStatus(ChunkStatus.FEATURES);
        BlockState fullSnow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8);
        assertEquals(256, count(neighbour, fullSnow), "8 layers before");

        SharedWorldGenRegion region = region(chunks, -0.5f, defaultPreset, deepSnow);
        region.setBlock(20, 61, 8, SharedMaterialData.ofBlockState(Blocks.COAL_ORE.defaultBlockState()));
        region.setBlock(22, 70, 8, SharedMaterialData.ofBlockState(Blocks.CHERRY_LEAVES.defaultBlockState()));
        region.freezeDecoratedNeighbours(chunk -> (x, z) -> FrozenSurfaceHelper.freezeColumn(region, x, z));
        assertTrue(neighbour.getBlockState(new BlockPos(20, 66, 8)).isAir(), "above a late ore");
        assertTrue(neighbour.getBlockState(new BlockPos(22, 66, 8)).isAir(), "below late leaves");

        FrozenSurfaceHelper.freezeChunk(region, ChunkCoordinate.fromChunkCoords(1, 0));
        assertEquals(256, count(neighbour, fullSnow), "after the chunk froze itself");
    }

    // Temperature at the ground, blocks in a column from Y 64 up, and the layers of snow above each of them.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-0.5  | grass_block                               | 8",
            "-0.01 | grass_block                               | 5",
            " 0.1  | grass_block                               | 2",
            "-0.5  | grass_block, air, cherry_leaves           | 5, -, 3",
            "-0.5  | grass_block, air, cherry_leaves, azalea_leaves, air, cherry_leaves | 2, -, -, 3, -, 3",
            "-0.01 | grass_block, air, cherry_leaves           | 2, -, 3",
            " 0.1  | grass_block, air, cherry_leaves           | -, -, 2",
            "-0.5  | grass_block, air, spruce_planks           | -, -, 8",
            "-0.5  | grass_block, short_grass, cherry_leaves   | -, -, 3",
    })
    void betterSnowFallFollowsTheTemperatureAndFallsThroughLeaves(float temperature, String column, String layers, @TempDir Path bteRoot) throws Exception {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        DimensionPreset defaultPreset = defaultPreset();
        Files.createDirectories(bteRoot.resolve("DimensionPresets/DeepSnow/Biomes"));
        Files.writeString(bteRoot.resolve("DimensionPresets/DeepSnow/DimensionPresetConfig.ini"),
                "SettingsMode: WriteDisable\nRegistryName: deep_snow\nBetterSnowFall: true\n");
        SharedWorldGenRegion region = region(chunks, temperature, defaultPreset, TestDimensionPresetLoader.loadPreset(bteRoot, "DeepSnow"));
        String[] blocks = column.split(", ");
        for (int i = 0; i < blocks.length; i++) {
            region.setBlock(8, 64 + i, 8, SharedMaterialData.ofBlockState(
                    BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(blocks[i])).defaultBlockState()));
        }

        FrozenSurfaceHelper.freezeChunk(region, ChunkCoordinate.fromChunkCoords(0, 0));

        List<String> found = new ArrayList<>();
        for (int i = 0; i < blocks.length; i++) {
            BlockState above = chunks.get(new ChunkPos(0, 0)).getBlockState(new BlockPos(8, 65 + i, 8));
            found.add(above.is(Blocks.SNOW) ? above.getValue(SnowLayerBlock.LAYERS).toString() : "-");
        }
        assertEquals(layers, String.join(", ", found));
    }

    // The chunk that writes the water finds rock around it; the next one cuts through that rock.
    @Test
    void waterFlowsWhenTheNextChunkOpensIt() {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion first = region(chunks, 0.8f);
        fill(first, Blocks.STONE.defaultBlockState(), 60, 70);
        first.finishShapes();
        first.deferShapes();
        first.setBlock(17, 65, 8, SharedMaterialData.ofBlockState(Blocks.WATER.defaultBlockState()));
        first.finishShapes();
        ProtoChunk chunk = chunks.get(new ChunkPos(1, 0));
        assertEquals(0, chunk.getFluidTicks().count(), "between rock");

        SharedWorldGenRegion second = region(chunks, 0.8f);
        second.setBlock(18, 65, 8, SharedMaterialData.ofBlockState(Blocks.AIR.defaultBlockState()));
        second.finishShapes();

        assertEquals(1, chunk.getFluidTicks().count(), "beside the opening");
    }

    // A room with a plug of sand and a hole full of water in its ceiling, as in the dungeons of OTG 1.12.
    @Test
    void sandAndWaterOfABo4StayWhereItPutThem(@TempDir Path bteRoot) throws Exception {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion region = region(chunks, 0.8f);
        fill(region, Blocks.STONE.defaultBlockState(), 60, 70);
        Path presets = bteRoot.resolve("DimensionPresets");
        Files.createDirectories(presets.resolve("Dungeon/Objects"));
        Files.writeString(presets.resolve("Dungeon/Objects/Room.bo4"), """
                SettingsMode: WriteDisable
                RemoveAir: false
                Block(0,0,0,minecraft:air)
                Block(0,1,0,minecraft:sand)
                Block(0,2,0,minecraft:water)
                Block(1,0,0,minecraft:air)
                Block(1,1,0,minecraft:water)
                Block(1,2,0,minecraft:iron_bars)
                """);
        CustomObjectResourcesManager resources = new CustomObjectResourcesManager();
        CustomObjectManager objects = new CustomObjectManager(true, bteRoot, presets, resources);
        BO4 room = (BO4) objects.getGlobalObjects().getObjectByName("Room", "Dungeon", bteRoot, objects, BTEMaterialReader.get(), resources, mod -> false);

        room.trySpawnAt("Dungeon", bteRoot, objects, BTEMaterialReader.get(), resources, mod -> false, region, new Random(1), Rotation.NORTH,
                ChunkCoordinate.fromChunkCoords(0, 0), 0, 64, 0, null, null, false, null, null, null, false, -1, false, false, false);
        region.finishShapes();

        ProtoChunk chunk = chunks.get(new ChunkPos(0, 0));
        assertEquals(1, count(chunk, Blocks.SAND.defaultBlockState()), "the plug");
        assertEquals(2, count(chunk, Blocks.WATER.defaultBlockState()));
        assertEquals(0, chunk.getBlockTicks().count(), "sand that falls");
        assertEquals(0, chunk.getFluidTicks().count(), "water that runs into the room");
    }

    // Presets converted from 1.12 write a top for every vine. Column 31 is the last one the region may write to.
    @ParameterizedTest
    @CsvSource({"8, false", "31, false", "8, true", "31, true"})
    void vineWithoutAWallHasATopOnlyBelowASolidBlock(int x, boolean top) {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion region = region(chunks, 0.8f);
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true);
        region.setBlock(x, 70, 8, SharedMaterialData.ofBlockState(vine.setValue(VineBlock.UP, true)));
        if (top) {
            region.setBlock(x, 71, 8, material(Blocks.STONE));
        }

        region.finishShapes();

        BlockPos pos = new BlockPos(x, 70, 8);
        assertEquals(vine.setValue(VineBlock.UP, top), chunks.get(ChunkPos.containing(pos)).getBlockState(pos));
    }

    @Test
    void vineLosesItsTopWhenALaterChunkRemovesTheBlockAbove() {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.EAST, true);
        SharedWorldGenRegion first = region(chunks, 0.8f);
        first.setBlock(8, 70, 8, SharedMaterialData.ofBlockState(vine.setValue(VineBlock.UP, true)));
        first.setBlock(8, 71, 8, material(Blocks.STONE));
        first.finishShapes();

        SharedWorldGenRegion second = region(chunks, 0.8f);
        second.setBlock(8, 71, 8, material(Blocks.AIR));
        second.finishShapes();

        BlockPos pos = new BlockPos(8, 70, 8);
        assertEquals(vine, chunks.get(ChunkPos.containing(pos)).getBlockState(pos));
    }

    // Inside a chunk the later chunk connects the wall. At a border the game does it: column 15 is in reach of a chunk
    // that comes later still, and the block beside column 31 cannot be read here.
    @ParameterizedTest
    @CsvSource({"8, low, 0", "15, low, 1", "31, none, 1"})
    void wallConnectsToWhatALaterChunkPutsBesideIt(int x, String east, int marks) {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion first = region(chunks, 0.8f);
        first.setBlock(x, 70, 8, material(Blocks.COBBLESTONE_WALL));
        first.finishShapes();

        if (x < 31) {
            SharedWorldGenRegion second = region(chunks, 0.8f);
            second.setBlock(x + 1, 70, 8, material(Blocks.STONE));
            second.finishShapes();
        }

        BlockPos pos = new BlockPos(x, 70, 8);
        ProtoChunk chunk = chunks.get(ChunkPos.containing(pos));
        assertEquals(east, chunk.getBlockState(pos).getValue(WallBlock.EAST).getSerializedName());
        assertEquals(marks, Arrays.stream(chunk.getPostProcessing()).filter(Objects::nonNull).mapToInt(List::size).sum(), "marks for the game");
    }

    // What stood in the ruined cities of OTG 1.12 until somebody touched it. The gravel lies where a cave had marked the terrain.
    @Test
    void nothingOfAnObjectMovesOnceTheChunkTicks() {
        Map<ChunkPos, ProtoChunk> chunks = voidChunksAfterTerrain();
        SharedWorldGenRegion region = region(chunks, 0.8f);
        ProtoChunk chunk = chunks.get(new ChunkPos(0, 0));
        BlockPos gravel = new BlockPos(8, 70, 8);
        BlockPos leaves = new BlockPos(4, 70, 4);
        chunk.markPosForPostProcessing(gravel);
        Map.of(gravel, Blocks.GRAVEL, gravel.east(), Blocks.OBSERVER, gravel.east(2), Blocks.TNT, gravel.above(3), Blocks.CACTUS,
                leaves, Blocks.JUNGLE_LEAVES).forEach((pos, block) -> region.setBlock(pos.getX(), pos.getY(), pos.getZ(), material(block)));

        region.finishShapes();
        // A tree updates the shapes of what stands beside its crown.
        BlockState state = chunk.getBlockState(gravel);
        boolean grown = GenerationTicks.withoutBlockTicks(List.of(chunk), () -> {
            chunk.getBlockTicks().schedule(new ScheduledTick<>(state.getBlock(), gravel, 0, 0));
            return true;
        });

        assertTrue(grown);
        assertEquals(0, chunk.getBlockTicks().count());
        assertEquals(0, Arrays.stream(chunk.getPostProcessing()).filter(Objects::nonNull).mapToInt(List::size).sum(), "marks for post-processing");
        // The game computes the same distance when something touches them, and does not let them decay.
        assertEquals(LeavesBlock.DECAY_DISTANCE, chunk.getBlockState(leaves).getValue(LeavesBlock.DISTANCE));
        assertTrue(chunk.getBlockState(leaves).getValue(LeavesBlock.PERSISTENT));
    }

    private static LocalMaterialData material(Block block) {
        BlockState state = block.defaultBlockState();
        return SharedMaterialData.ofBlockState(state.hasProperty(LeavesBlock.DISTANCE) ? state.setValue(LeavesBlock.DISTANCE, 1) : state);
    }

    private static void fill(SharedWorldGenRegion region, BlockState state, int fromY, int toY) {
        for (int x = -16; x < 32; x++) {
            for (int z = -16; z < 32; z++) {
                for (int y = fromY; y <= toY; y++) {
                    region.setBlock(x, y, z, SharedMaterialData.ofBlockState(state));
                }
            }
        }
    }

    /** The region that decorates chunk 0, 0, in one biome of the given temperature. */
    private static SharedWorldGenRegion region(Map<ChunkPos, ProtoChunk> chunks, float temperature) {
        DimensionPreset preset = defaultPreset();
        return region(chunks, temperature, preset, preset);
    }

    // The first preset loaded decides the folder of the test engine, where the generator looks for DefaultPreset.
    private static DimensionPreset defaultPreset() {
        return TestDimensionPresetLoader.loadPreset(Path.of(System.getProperty("bte.resourcesDir")), "DefaultPreset");
    }

    private static SharedWorldGenRegion region(Map<ChunkPos, ProtoChunk> chunks, float temperature, DimensionPreset biomes, DimensionPreset preset) {
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
        ILayerSource oneBiome = () -> (x, z) -> 0;
        BTEWorldInfo info = new BTEWorldInfo(0, 255);
        BTEChunkGenerator generator = new BTEChunkGenerator(preset, oneBiome,
                new IBiome[] {new TestBiome(biomes.getBiomeConfigList().getFirst(), temperature)}, info);
        SharedWorldGenRegion region = new SharedWorldGenRegion("test", PLUGIN_CONFIG, preset.getConfig(), info, level(chunks),
                chunks.get(new ChunkPos(0, 0)), null, generator) {
            @Override
            protected BTEChunkGenerator getInternalGenerator() {
                return generator;
            }

            @Override
            protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
                throw new AssertionError("outside the decorated area");
            }

            @Override
            protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid,
                                                          boolean ignoreLiquid, boolean ignoreSnow) {
                throw new AssertionError("outside the decorated area");
            }
        };
        region.deferShapes();
        return region;
    }

    private static Map<ChunkPos, ProtoChunk> voidChunksAfterTerrain() {
        LevelHeightAccessor bounds = LevelHeightAccessor.create(0, 256);
        MappedRegistry<Biome> biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        biomes.register(Biomes.PLAINS, VanillaRegistries.createWorldLookup().lookupOrThrow(Registries.BIOME)
                .getOrThrow(Biomes.PLAINS).value(), RegistrationInfo.BUILT_IN);
        PalettedContainerFactory containers = PalettedContainerFactory.create(biomes.freeze());
        Map<ChunkPos, ProtoChunk> chunks = new HashMap<>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                ProtoChunk chunk = new ProtoChunk(new ChunkPos(x, z), UpgradeData.EMPTY, bounds, containers, null);
                Heightmap.primeHeightmaps(chunk, ChunkStatus.BIOMES.heightmapsAfter());
                chunk.setPersistedStatus(ChunkStatus.TERRAIN);
                chunks.put(chunk.getPos(), chunk);
            }
        }
        return chunks;
    }

    // WorldGenRegion needs a server; this passes the same calls on to the chunks.
    private static WorldGenLevel level(Map<ChunkPos, ProtoChunk> chunks) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getBlockState" -> chunks.get(ChunkPos.containing((BlockPos) args[0])).getBlockState((BlockPos) args[0]);
                case "getFluidState" -> chunks.get(ChunkPos.containing((BlockPos) args[0])).getFluidState((BlockPos) args[0]);
                case "setBlock" -> {
                    chunks.get(ChunkPos.containing((BlockPos) args[0])).setBlockState((BlockPos) args[0], (BlockState) args[1], 0);
                    yield true;
                }
                case "getHeight" -> chunks.get(new ChunkPos((int) args[1] >> 4, (int) args[2] >> 4))
                        .getHeight((Heightmap.Types) args[0], (int) args[1], (int) args[2]) + 1;
                case "getChunk" -> chunks.get(args[0] instanceof BlockPos pos ? ChunkPos.containing(pos) : new ChunkPos((int) args[0], (int) args[1]));
                case "scheduleTick" -> {
                    BlockPos pos = (BlockPos) args[0];
                    ProtoChunk chunk = chunks.get(ChunkPos.containing(pos));
                    if (args[1] instanceof Block block) {
                        chunk.getBlockTicks().schedule(new ScheduledTick<>(block, pos.immutable(), 0, 0));
                    } else {
                        chunk.getFluidTicks().schedule(new ScheduledTick<>((Fluid) args[1], pos.immutable(), 0, 0));
                    }
                    yield null;
                }
                case "getRandom" -> null;
                case "isClientSide" -> false;
                case "ensureCanWrite" -> chunks.containsKey(ChunkPos.containing((BlockPos) args[0]));
                case "getBlockTicks" -> BlackholeTickAccess.emptyLevelList();
                // Only asked for the delay of water, which does not depend on the level.
                case "environmentAttributes", "dimensionType" -> null;
                default -> throw new UnsupportedOperationException(method.toString());
            });
    }

    private static int count(ProtoChunk chunk, BlockState state) {
        int[] count = {0};
        for (var section : chunk.getSections()) {
            section.getStates().count((found, amount) -> count[0] += found == state ? amount : 0);
        }
        return count[0];
    }
}
