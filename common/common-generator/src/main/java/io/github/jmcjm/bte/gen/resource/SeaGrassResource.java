package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

import java.util.List;
import java.util.Random;

public class SeaGrassResource extends FrequencyResourceBase
{
    private final double tallChance;

    public SeaGrassResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        this.frequency = readInt(args.get(0), 1, 500);
        this.rarity = readRarity(args.get(1));
        this.tallChance = readDouble(args.get(2), 0.0, 1.0);
    }

    @Override
    public void spawn(IWorldGenRegion world, Random random, int x, int z)
    {
        // Find lowest point
        int y = world.getBlockAboveSolidHeight(x, z);

        // TODO: sourceblocks
        LocalMaterialData below = world.getMaterial(x, y - 1, z);
        if (below == null || !below.isSolid()) {
            return;
        }

        LocalMaterialData material = world.getMaterial(x, y, z);

        if (material == null) {
            return;
        }

        if (material.isLiquid()) {
            // If the tall chance check succeeds and the above material is also water, place tall seagrass
            if (random.nextDouble() <= this.tallChance && world.getMaterial(x, y + 1, z).isLiquid()) {
                world.setBlock(x, y, z, LocalMaterials.TALL_SEAGRASS_LOWER);
                world.setBlock(x, y + 1, z, LocalMaterials.TALL_SEAGRASS_UPPER);
            } else {
                world.setBlock(x, y, z, LocalMaterials.SEAGRASS);
            }
        }
    }

    @Override
    public String toString()
    {
        return "SeaGrass(" + this.frequency + "," + this.rarity + "," + this.tallChance + ")";
    }
}
