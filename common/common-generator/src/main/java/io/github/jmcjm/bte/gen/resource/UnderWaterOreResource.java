package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;
import java.util.Random;

/**
 * Generates a disk-alike structure for sand, gravel, and clay.
 * TODO: This needs to be renamed to DiskGen()
 */
public class UnderWaterOreResource extends FrequencyResourceBase
{
    private final LocalMaterialData material;
    private final int size;
    private final MaterialSet sourceBlocks;

    public UnderWaterOreResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(5, args);
        this.material = BTEMaterialReader.get().readMaterial(args.get(0));
        this.size = readInt(args.get(1), 1, 8);
        this.frequency = readInt(args.get(2), 1, 100);
        this.rarity = readRarity(args.get(3));
        this.sourceBlocks = readMaterials(args, 4);
    }

    @Override
    public void spawn(IWorldGenRegion world, Random rand, int x, int z)
    {
        int firstSolidBlock = world.getBlockAboveSolidHeight(x, z) - 1;
        if (
            firstSolidBlock <= world.getWorldInfo().getEmptyChunkIndex() ||
            world.getBlockAboveLiquidHeight(x, z) < firstSolidBlock
        )
        {
            return;
        }

        if (world.getConfig().getResourceSettings().isDisableOreGen()) {
            if (this.material.isOre()) {
                return;
            }
        }

        int currentSize = rand.nextInt(this.size) + 2;
        int deltaX;
        int deltaZ;
        LocalMaterialData sourceBlock;
        for (int currentX = x - currentSize; currentX <= x + currentSize; currentX++) {
            for (int currentZ = z - currentSize; currentZ <= z + currentSize; currentZ++) {
                deltaX = currentX - x;
                deltaZ = currentZ - z;
                if (world.getDecorationArea().isInAreaBeingDecorated(currentX, currentZ)) {
                    BiomeSettings biome = world.getBiomeConfigForDecoration(currentX, currentZ);
                    if (deltaX * deltaX + deltaZ * deltaZ <= currentSize * currentSize) {
                        for (int y = firstSolidBlock - 2; y <= firstSolidBlock + 2; y++) {
                            sourceBlock = world.getMaterial(currentX, y, currentZ);
                            if (this.sourceBlocks.contains(sourceBlock)) {
                                world.setBlock(
                                    currentX,
                                    y,
                                    currentZ,
                                    this.material,
                                    biome.getSurfaceSettings().getReplacedBlocks()
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public String toString()
    {
        return "UnderWaterOre("
               + this.material
               + ","
               + this.size
               + ","
               + this.frequency
               + ","
               + this.rarity
               + makeMaterials(this.sourceBlocks)
               + ")";
    }
}
