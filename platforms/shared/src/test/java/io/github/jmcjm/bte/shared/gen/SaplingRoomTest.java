package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What stands beside a sapling where the biome's tree has a root: the tree takes it away, or does not grow. */
class SaplingRoomTest {
    private static final BTEWorldInfo WORLD = new BTEWorldInfo(-64, 319);
    private static final BlockPos ROOT = new BlockPos(1, 64, 0);
    private static SharedMaterialReader reader;

    @BeforeAll
    static void bootstrap() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        reader = new SharedMaterialReader();
        BTEMaterialReader.set(reader);
        SharedMaterials.init();
        // The test bootstrap binds no block tags.
        Method bind = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bind.setAccessible(true);
        for (Block block : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.WATER, Blocks.SEAGRASS)) {
            bind.invoke(block.builtInRegistryHolder(), List.of(BlockTags.REPLACEABLE_BY_TREES));
        }
    }

    @ParameterizedTest(name = "{0}: grows {1}")
    @CsvSource(delimiter = '|', value = {
        "minecraft:short_grass|true",
        "minecraft:tall_grass[half=lower]|true",
        "minecraft:tall_grass[half=upper]|true",
        "minecraft:pink_petals|true",
        "minecraft:snow[layers=7]|true",
        "minecraft:snow[layers=8]|false",
        "minecraft:water|false",
        "minecraft:seagrass|false",
        "minecraft:chest|false",
        "minecraft:torch|false",
        "minecraft:wheat|false",
        "minecraft:oak_fence|false",
        "minecraft:oak_planks|false",
    })
    void rootTakesPlantsAwayAndNothingElse(String present, boolean grows, @TempDir Path root) throws Exception {
        Path presets = root.resolve(Constants.DIMENSION_PRESETS_FOLDER);
        Path objects = Files.createDirectories(presets.resolve("Preset").resolve(Constants.OBJECTS_FOLDER));
        Files.writeString(objects.resolve("New.bo3"), "SettingsMode: WriteDisable\nTree: true\nDoReplaceBlocks: false\n"
            + "Block(0,0,0,minecraft:oak_log)\nBlock(1,0,0,minecraft:oak_log)\n");
        Files.writeString(objects.resolve("Old.bo2"), "[META]\nversion=2.0\ntree=true\ndoReplaceBlocks=false\n[DATA]\n"
            + "0,0,0:minecraft:oak_log\n1,0,0:minecraft:oak_log\n");
        CustomObjectResourcesManager resources = new CustomObjectResourcesManager();
        CustomObjectManager manager = new CustomObjectManager(true, root, presets, resources);

        BlockState state = ((SharedMaterialData) reader.readMaterial(present)).getState();
        Map<BlockPos, BlockState> before = new HashMap<>(Map.of(ROOT, state));
        LocalMaterialData[] halves = SharedMaterialData.ofBlockState(state).getDoublePlantHalves();
        if (halves != null) {
            boolean lower = present.contains("lower");
            before.put(lower ? ROOT.above() : ROOT.below(), ((SharedMaterialData) halves[lower ? 1 : 0]).getState());
        }
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        Map<BlockPos, BlockState> after = grows ? Map.of(BlockPos.ZERO.atY(64), log, ROOT, log) : before;

        for (String name : List.of("New", "Old")) {
            CustomObject tree = manager.getGlobalObjects().getObjectByName(name, "Preset", root, manager, reader, resources, mod -> false);
            Map<BlockPos, BlockState> blocks = new HashMap<>(before);
            assertEquals(grows, tree.spawnFromSapling(region(blocks), new Random(1), Rotation.NORTH, 0, 64, 0), name);
            assertEquals(after, blocks, name);
        }
    }

    private static IWorldGenRegion region(Map<BlockPos, BlockState> blocks) {
        return (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(), new Class<?>[] {IWorldGenRegion.class},
            (proxy, method, args) -> switch (method.getName()) {
                case "getWorldInfo" -> WORLD;
                case "getMaterial" -> SharedMaterialData.ofBlockState(
                    blocks.getOrDefault(new BlockPos((int) args[0], (int) args[1], (int) args[2]), Blocks.AIR.defaultBlockState()));
                case "setBlock", "setBlockDirect" -> {
                    BlockPos pos = new BlockPos((int) args[0], (int) args[1], (int) args[2]);
                    BlockState state = ((SharedMaterialData) args[3]).getState();
                    if (state.isAir()) {
                        blocks.remove(pos);
                    } else {
                        blocks.put(pos, state);
                    }
                    yield null;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });
    }
}
