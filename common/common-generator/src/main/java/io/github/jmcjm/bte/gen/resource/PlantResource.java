package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.util.Pair;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;
import io.github.jmcjm.bte.util.minecraft.PlantType;

import java.util.List;
import java.util.Random;

public class PlantResource extends FrequencyResourceBase
{
    private final int maxAltitude;
    private final int minAltitude;
    private final PlantType plant;
    private final MaterialSet sourceBlocks;

    public PlantResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(6, args);

        this.plant = PlantType.getPlant(args.get(0), BTEMaterialReader.get());
        this.frequency = readFrequency(args.get(1));
        this.rarity = readRarity(args.get(2));
        Pair<Integer, Integer> elevations = readElevations(args.get(3), args.get(4));
        this.minAltitude = elevations.getFirst();
        this.maxAltitude = elevations.getSecond();
        this.sourceBlocks = readMaterials(args, 5);
    }

    @Override
    public void spawn(IWorldGenRegion worldGenregion, Random rand, int x, int z)
    {
        int y = RandomHelper.numberInRange(rand, this.minAltitude, this.maxAltitude);

        LocalMaterialData worldMaterial;
        LocalMaterialData worldMaterialBelow;

        int localX;
        int localY;
        int localZ;
        for (int i = 0; i < 64; i++) {
            localX = x + rand.nextInt(8) - rand.nextInt(8);
            localY = y + rand.nextInt(4) - rand.nextInt(4);
            localZ = z + rand.nextInt(8) - rand.nextInt(8);
            worldMaterial = worldGenregion.getMaterial(localX, localY, localZ);
            worldMaterialBelow = worldGenregion.getMaterial(localX, localY - 1, localZ);
            if (
                (worldMaterial == null || !worldMaterial.isAir()) ||
                (worldMaterialBelow == null || !this.sourceBlocks.contains(worldMaterialBelow))
            )
            {
                continue;
            }

            this.plant.spawn(worldGenregion, localX, localY, localZ);
        }
    }

    @Override
    public String toString()
    {
        return "Plant("
               + this.plant.getName()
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
