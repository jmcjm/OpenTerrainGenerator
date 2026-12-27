package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.gen.resource.util.CoralHelper;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.util.List;
import java.util.Random;

public class CoralMushroomResource extends FrequencyResourceBase
{
    public CoralMushroomResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        this.frequency = readInt(args.get(0), 1, 500);
        this.rarity = readRarity(args.get(1));
    }

    @Override
    public void spawn(IWorldGenRegion world, Random random, int x, int z)
    {
        int y = world.getBlockAboveSolidHeight(x, z);
        LocalMaterialData coral = CoralHelper.getRandomCoralBlock(random);

        int xRadius = random.nextInt(3) + 3;
        int yRadius = random.nextInt(3) + 3;
        int zRadius = random.nextInt(3) + 3;
        int yOffset = random.nextInt(3) + 1;

        for (int x1 = 0; x1 <= xRadius; ++x1) {
            for (int y1 = 0; y1 <= yRadius; ++y1) {
                for (int z1 = 0; z1 <= zRadius; ++z1) {

                    // TODO: this is how it was in the decompiled source but FernFlower is most likely lying to us, needs cleanup
                    if (
                        (x1 != 0 && x1 != yRadius || y1 != 0 && y1 != xRadius) &&
                        (z1 != 0 && z1 != zRadius || y1 != 0 && y1 != xRadius) &&
                        (x1 != 0 && x1 != yRadius || z1 != 0 && z1 != zRadius) &&
                        (x1 == 0 || x1 == yRadius || y1 == 0 || y1 == xRadius || z1 == 0 || z1 == zRadius) &&
                        !(random.nextFloat() < 0.1F) &&
                        (
                            y + y1 - yOffset < world.getWorldInfo().minY() ||
                            y + y1 - yOffset > world.getWorldInfo().maxY() ||
                            !CoralHelper.placeCoralBlock(world, random, x + x1, y + y1 - yOffset, z + z1, coral)
                        )
                    )
                    {
                        // Lol
                    }
                }
            }
        }
    }

    @Override
    public String toString()
    {
        return "CoralMushroom(" + this.frequency + "," + this.rarity + ")";
    }
}
