package io.github.jmcjm.bte.gen.resource;

import com.google.common.collect.Lists;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.gen.resource.util.CoralHelper;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEDirection;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.util.Collections;
import java.util.List;
import java.util.Random;

public class CoralClawResource extends FrequencyResourceBase
{
    private static final BTEDirection[] HORIZONTAL =
        {
            BTEDirection.NORTH,
            BTEDirection.EAST,
            BTEDirection.SOUTH,
            BTEDirection.WEST
        };

    private static BTEDirection randomDirection(BTEDirection[] array, Random random)
    {
        return array[random.nextInt(array.length)];
    }

    private static BTEDirection randomDirection(Random random)
    {
        return HORIZONTAL[random.nextInt(3)];
    }

    public CoralClawResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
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

        // Return if we don't have enough space to place the claw
        if (y < world.getWorldInfo().minY() ||
            y > world.getWorldInfo().maxY() ||
            !CoralHelper.placeCoralBlock(world, random, x, y, z, coral)
        )
        {
            return;
        }

        BTEDirection initial = randomDirection(random);
        List<BTEDirection> list = Lists.newArrayList(initial, initial.getClockWise(), initial.getCounterClockWise());
        Collections.shuffle(list, random);

        int dirEnd = random.nextInt(2) + 2;

        int dx;
        int dy;
        int dz;
        int branchLength;
        int clawLength;
        BTEDirection finalDir;
        for (BTEDirection direction : list.subList(0, dirEnd)) {
            dx = x + direction.getX();
            dy = y;
            dz = z + direction.getZ();

            branchLength = random.nextInt(2) + 1;

            if (direction == initial) {
                finalDir = direction;
                clawLength = random.nextInt(3) + 2;
            } else {
                dy++;
                finalDir = randomDirection(new BTEDirection[]{direction, BTEDirection.UP}, random);
                clawLength = random.nextInt(3) + 3;
            }

            for (int i = 0;
                 i < branchLength
                 && dy >= world.getWorldInfo().minY()
                 && dy <= world.getWorldInfo().maxY()
                 && CoralHelper.placeCoralBlock(world, random, dx, dy, dz, coral);
                 ++i
            ) {
                dx += finalDir.getX();
                dy += finalDir.getY();
                dz += finalDir.getZ();
            }

            // Go backwards 1
            dx -= finalDir.getX();
            dy -= finalDir.getY();
            dz -= finalDir.getZ();

            // Go up 1
            dy++;

            for (int i = 0; i < clawLength; ++i) {
                dx += initial.getX();
                dy += initial.getY();
                dz += initial.getZ();

                if (dy < world.getWorldInfo().minY()
                    || dy > world.getWorldInfo().maxY()
                    || !CoralHelper.placeCoralBlock(world, random, dx, dy, dz, coral))
                {
                    break;
                }

                if (random.nextFloat() < 0.25) {
                    dy++;
                }
            }
        }
    }

    @Override
    public String toString()
    {
        return "CoralClaw(" + this.frequency + "," + this.rarity + ")";
    }
}
