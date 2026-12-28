package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.util.Pair;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;
import java.util.Random;

public class WellResource extends FrequencyResourceBase
{
    private final int maxAltitude;
    private final int minAltitude;
    private final LocalMaterialData slab;
    private final LocalMaterialData water;
    private final LocalMaterialData material;
    private final MaterialSet sourceBlocks;

    public WellResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(8, args);

        this.material = readMaterial(args.get(0));
        this.slab = readMaterial(args.get(1));
        this.water = readMaterial(args.get(2));
        this.frequency = readInt(args.get(3), 1, 100);
        this.rarity = readRarity(args.get(4));
        Pair<Integer, Integer> elevations = readElevations(args.get(5), args.get(6));
        this.minAltitude = elevations.getFirst();
        this.maxAltitude = elevations.getSecond();
        this.sourceBlocks = readMaterials(args, 7);
    }

    @Override
    public void spawn(IWorldGenRegion worldGenRegion, Random random, int x, int z)
    {
        int y = random.nextInt(Math.max(1, this.maxAltitude - this.minAltitude)) + this.minAltitude;

        LocalMaterialData worldMaterial;
        while (
            y > this.minAltitude &&
            (worldMaterial = worldGenRegion.getMaterial(x, y, z)) != null &&
            worldMaterial.isAir()
        ) {
            --y;
        }

        worldMaterial = worldGenRegion.getMaterial(x, y, z);
        if (worldMaterial == null || !this.sourceBlocks.contains(worldMaterial)) {
            return;
        }

        int i;
        int j;

        for (i = -2; i <= 2; ++i) {
            for (j = -2; j <= 2; ++j) {
                if (
                    (worldMaterial = worldGenRegion.getMaterial(x + i, y - 1, z + j)) == null ||
                    worldMaterial.isAir() ||
                    (worldMaterial = worldGenRegion.getMaterial(x + i, y - 2, z + j)) == null ||
                    worldMaterial.isAir()
                )
                {
                    return;
                }
            }
        }

        for (i = -1; i <= 0; ++i) {
            for (j = -2; j <= 2; ++j) {
                for (int var9 = -2; var9 <= 2; ++var9) {
                    worldGenRegion.setBlock(x + j, y + i, z + var9, this.material);
                }
            }
        }

        worldGenRegion.setBlock(x, y, z, this.water);
        worldGenRegion.setBlock(x - 1, y, z, this.water);
        worldGenRegion.setBlock(x + 1, y, z, this.water);
        worldGenRegion.setBlock(x, y, z - 1, this.water);
        worldGenRegion.setBlock(x, y, z + 1, this.water);

        for (i = -2; i <= 2; ++i) {
            for (j = -2; j <= 2; ++j) {
                if (i == -2 || i == 2 || j == -2 || j == 2) {
                    worldGenRegion.setBlock(x + i, y + 1, z + j, this.material);
                }
            }
        }

        worldGenRegion.setBlock(x + 2, y + 1, z, this.slab);
        worldGenRegion.setBlock(x - 2, y + 1, z, this.slab);
        worldGenRegion.setBlock(x, y + 1, z + 2, this.slab);
        worldGenRegion.setBlock(x, y + 1, z - 2, this.slab);

        for (i = -1; i <= 1; ++i) {
            for (j = -1; j <= 1; ++j) {
                if (i == 0 && j == 0) {
                    worldGenRegion.setBlock(x + i, y + 4, z + j, this.material);
                } else {
                    worldGenRegion.setBlock(x + i, y + 4, z + j, this.slab);
                }
            }
        }

        for (i = 1; i <= 3; ++i) {
            worldGenRegion.setBlock(x - 1, y + i, z - 1, this.material);
            worldGenRegion.setBlock(x - 1, y + i, z + 1, this.material);
            worldGenRegion.setBlock(x + 1, y + i, z - 1, this.material);
            worldGenRegion.setBlock(x + 1, y + i, z + 1, this.material);
        }
    }

    @Override
    public String toString()
    {
        String output = "Well(" + this.material + "," + this.slab + "," + this.water + ",";
        output +=
            this.frequency + "," + this.rarity + "," + this.minAltitude + "," + this.maxAltitude + this.makeMaterials(
                this.sourceBlocks) + ")";
        return output;
    }
}
