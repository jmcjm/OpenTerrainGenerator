package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.gen.resource.util.CoralHelper;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEDirection;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class CoralTreeResource extends FrequencyResourceBase
{
    private static final BTEDirection[] HORIZONTAL =
        {
            BTEDirection.NORTH,
            BTEDirection.EAST,
            BTEDirection.SOUTH,
            BTEDirection.WEST
        };

    public CoralTreeResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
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

        int height = random.nextInt(3) + 1;
        for (int i = 0; i < height; i++) {
            // Return if we don't have enough space to place the rest of the tree
            if (y + i < world.getWorldInfo().minY()
                || y + i > world.getWorldInfo().maxY()
                || !CoralHelper.placeCoralBlock(
                world, random, x,
                y + i, z, coral
            ))
            {
                return;
            }
        }

        y += height;

        // 2-4 branch, with a randomized index
        int dirEnd = random.nextInt(3) + 2;
        List<BTEDirection> directions = Arrays.asList(HORIZONTAL);
        Collections.shuffle(directions, random);

        // Iterate 2-4 directions
        int dx;
        int dy;
        int dz;
        int count;
        int placedIndex;
        for (BTEDirection direction : directions.subList(0, dirEnd)) {
            // Initial branch out
            dx = x + direction.getX();
            dy = y;
            dz = z + direction.getZ();

            // Branch size
            count = random.nextInt(5) + 2;
            placedIndex = 0;

            for (int i = 0;
                 i < count
                 && dy >= world.getWorldInfo().minY()
                 && dy <= world.getWorldInfo().maxY()
                 && CoralHelper.placeCoralBlock(world, random, dx, dy, dz, coral);
                 i++
            ) {
                placedIndex++;
                dy++;

                // Branch out if we're either the first index or if we've placed 2 or more with a 1/4 chance
                if (i == 0 || placedIndex >= 2 && random.nextFloat() < 0.25F) {
                    dx += direction.getX();
                    dz += direction.getZ();
                    placedIndex = 0;
                }
            }
        }
    }

    @Override
    public String toString()
    {
        return "CoralTree(" + this.frequency + "," + this.rarity + ")";
    }
}
