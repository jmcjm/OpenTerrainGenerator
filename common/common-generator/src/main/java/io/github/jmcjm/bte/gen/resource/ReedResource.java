package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.util.Pair;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;
import java.util.Random;

public class ReedResource extends FrequencyResourceBase
{
    private final LocalMaterialData material;
    private final int maxAltitude;
    private final int minAltitude;
    private final MaterialSet sourceBlocks;

    public ReedResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(6, args);

        this.material = BTEMaterialReader.get().readMaterial(args.get(0));
        this.frequency = readInt(args.get(1), 1, 100);
        this.rarity = readRarity(args.get(2));
        Pair<Integer, Integer> elevations = readElevations(args.get(3), args.get(4));
        this.minAltitude = elevations.getFirst();
        this.maxAltitude = elevations.getSecond();
        this.sourceBlocks = readMaterials(args, 5);
    }

    @Override
    public void spawn(IWorldGenRegion worldGenRegion, Random rand, int x, int z)
    {
        int y = worldGenRegion.getHighestBlockAboveYAt(x, z);
        LocalMaterialData materialA = worldGenRegion.getMaterial(x - 1, y - 1, z);
        LocalMaterialData materialB = worldGenRegion.getMaterial(x + 1, y - 1, z);
        LocalMaterialData materialC = worldGenRegion.getMaterial(x, y - 1, z - 1);
        LocalMaterialData materialD = worldGenRegion.getMaterial(x, y - 1, z + 1);
        if (
            y > this.maxAltitude ||
            y < this.minAltitude ||
            (
                materialA != null && !materialA.isLiquid() &&
                materialB != null && !materialB.isLiquid() &&
                materialC != null && !materialC.isLiquid() &&
                materialD != null && !materialD.isLiquid()
            )
        )
        {
            return;
        }

        LocalMaterialData worldMaterial = worldGenRegion.getMaterial(x, y - 1, z);
        if (!this.sourceBlocks.contains(worldMaterial)) {
            return;
        }

        int height = 1 + rand.nextInt(2);
        for (int y1 = 0; y1 < height; y1++) {
            worldGenRegion.setBlock(x, y + y1, z, this.material);
        }
    }

    @Override
    public String toString()
    {
        return "Reed("
               + this.material
               + ","
               + this.frequency
               + ","
               + this.rarity
               + ","
               + this.minAltitude
               + ","
               + this.maxAltitude
               + makeMaterials(this.sourceBlocks)
               + ")";
    }
}
