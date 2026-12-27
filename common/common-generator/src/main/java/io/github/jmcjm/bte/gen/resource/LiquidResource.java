package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.util.Pair;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;
import java.util.Random;

/**
 * Generates a waterfall feature, called a Spring in minecraft code.
 */
public class LiquidResource extends FrequencyResourceBase
{
    private final LocalMaterialData material;
    private final int maxAltitude;
    private final int minAltitude;
    private final MaterialSet sourceBlocks;

    public LiquidResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(6, args);

        this.material = BTEMaterialReader.get().readMaterial(args.get(0));
        this.frequency = readInt(args.get(1), 1, 5000);
        this.rarity = readRarity(args.get(2));
        Pair<Integer, Integer> elevations = readElevations(args.get(3), args.get(4));
        this.minAltitude = elevations.getFirst();
        this.maxAltitude = elevations.getSecond();
        this.sourceBlocks = readMaterials(args, 5);
    }

    @Override
    public void spawn(IWorldGenRegion worldGenRegion, Random rand, int x, int z)
    {
        int y = RandomHelper.numberInRange(rand, this.minAltitude, this.maxAltitude);

        LocalMaterialData worldMaterial = worldGenRegion.getMaterial(x, y + 1, z);
        if (worldMaterial == null || !this.sourceBlocks.contains(worldMaterial)) {
            return;
        }

        worldMaterial = worldGenRegion.getMaterial(x, y - 1, z);
        if (worldMaterial == null || !this.sourceBlocks.contains(worldMaterial)) {
            return;
        }

        worldMaterial = worldGenRegion.getMaterial(x, y, z);
        if (worldMaterial == null || (!worldMaterial.isAir() && !this.sourceBlocks.contains(worldMaterial))) {
            return;
        }

        int sourceCount = 0;
        int airCount = 0;

        worldMaterial = worldGenRegion.getMaterial(x - 1, y, z);
        sourceCount =
            (worldMaterial != null && this.sourceBlocks.contains(worldMaterial)) ? sourceCount + 1 : sourceCount;
        airCount = (worldMaterial != null && worldMaterial.isAir()) ? airCount + 1 : airCount;

        worldMaterial = worldGenRegion.getMaterial(x + 1, y, z);
        sourceCount =
            (worldMaterial != null && this.sourceBlocks.contains(worldMaterial)) ? sourceCount + 1 : sourceCount;
        airCount = (worldMaterial != null && worldMaterial.isAir()) ? airCount + 1 : airCount;

        worldMaterial = worldGenRegion.getMaterial(x, y, z - 1);
        sourceCount =
            (worldMaterial != null && this.sourceBlocks.contains(worldMaterial)) ? sourceCount + 1 : sourceCount;
        airCount = (worldMaterial != null && worldMaterial.isAir()) ? airCount + 1 : airCount;

        worldMaterial = worldGenRegion.getMaterial(x, y, z + 1);
        sourceCount =
            (worldMaterial != null && this.sourceBlocks.contains(worldMaterial)) ? sourceCount + 1 : sourceCount;
        airCount = (worldMaterial != null && worldMaterial.isAir()) ? airCount + 1 : airCount;

        if ((sourceCount == 3) && (airCount == 1)) {
            worldGenRegion.setBlock(x, y, z, this.material);
        }
    }

    @Override
    public String toString()
    {
        return "Liquid("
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
