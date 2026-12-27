package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.minecraft.PlantType;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertSame;

class DoublePlantSpawnTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static LocalMaterialData m(Block block) {
        return SharedMaterialData.ofBlockState(block.defaultBlockState());
    }

    // A column of blocks at x = z = 0; writes to the y values in "rejected" are dropped, as a mask does.
    private static IWorldGenRegion column(Map<Integer, LocalMaterialData> blocks, Set<Integer> rejected) {
        return (IWorldGenRegion) Proxy.newProxyInstance(IWorldGenRegion.class.getClassLoader(), new Class<?>[] {IWorldGenRegion.class},
            (proxy, method, args) -> {
                if (method.getName().equals("getMaterial") && args.length == 3) {
                    return blocks.getOrDefault((Integer) args[1], m(Blocks.AIR));
                }
                if (method.getName().equals("setBlock") && args.length == 4) {
                    if (!rejected.contains((Integer) args[1])) {
                        blocks.put((Integer) args[1], (LocalMaterialData) args[3]);
                    }
                    return null;
                }
                throw new UnsupportedOperationException(method.getName());
            });
    }

    private static Block at(Map<Integer, LocalMaterialData> blocks, int y) {
        return ((SharedMaterialData) blocks.getOrDefault(y, m(Blocks.AIR))).getState().getBlock();
    }

    @Test
    void doublePlantIsPlacedWholeOrNotAtAll() throws Exception {
        PlantType tallGrass = PlantType.getPlant("minecraft:tall_grass", new SharedMaterialReader());

        Map<Integer, LocalMaterialData> open = new HashMap<>();
        tallGrass.spawn(column(open, Set.of()), 0, 64, 0);
        assertSame(Blocks.TALL_GRASS, at(open, 64));
        assertSame(Blocks.TALL_GRASS, at(open, 65));

        Map<Integer, LocalMaterialData> underLeaves = new HashMap<>(Map.of(65, m(Blocks.OAK_LEAVES)));
        tallGrass.spawn(column(underLeaves, Set.of()), 0, 64, 0);
        assertSame(Blocks.AIR, at(underLeaves, 64));
        assertSame(Blocks.OAK_LEAVES, at(underLeaves, 65));

        Map<Integer, LocalMaterialData> masked = new HashMap<>();
        tallGrass.spawn(column(masked, Set.of(65)), 0, 64, 0);
        assertSame(Blocks.AIR, at(masked, 64));
    }

    @Test
    void tallSeaGrassNeedsWaterAbove() throws Exception {
        PlantType seaGrass = PlantType.getPlant("minecraft:tall_seagrass", new SharedMaterialReader());

        Map<Integer, LocalMaterialData> shallow = new HashMap<>(Map.of(64, m(Blocks.WATER)));
        seaGrass.spawn(column(shallow, Set.of()), 0, 64, 0);
        assertSame(Blocks.WATER, at(shallow, 64));
        assertSame(Blocks.AIR, at(shallow, 65));

        Map<Integer, LocalMaterialData> deep = new HashMap<>(Map.of(64, m(Blocks.WATER), 65, m(Blocks.WATER)));
        seaGrass.spawn(column(deep, Set.of()), 0, 64, 0);
        assertSame(Blocks.TALL_SEAGRASS, at(deep, 64));
        assertSame(Blocks.TALL_SEAGRASS, at(deep, 65));
    }
}
