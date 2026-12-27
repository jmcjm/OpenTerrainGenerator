package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.config.biome.BiomeResourceBase;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;

import java.util.List;
import java.util.Random;

// Frequency resources uses frequency and rarity settings to spawn in each chunk being decorated.
// Within the 2x2 chunk decoration area, a 16x16 area in the center (8 blocks margin on each side)
// is used to pick starting spots to spawn the resource. <frequency> attempts are made at <rarity>
// probability of success. For each successful attempt, the spawn() method is called.
// TODO: Will need to move over to 3x3 decoration area for 1.16.
public abstract class FrequencyResourceBase extends BiomeResourceBase implements IBasicResource
{
    protected int frequency;
    protected double rarity;

    public FrequencyResourceBase(BiomeSettings biomeConfig, List<String> args)
    {
        super(biomeConfig, args);
    }

    @Override
    public void spawnForChunkDecoration(IWorldGenRegion worldGenRegion, Random random)
    {
        int blockX = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinX();
        int blockZ = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinZ();

        for (int t = 0; t < this.frequency; t++) {
            if (random.nextDouble() * 100.0 > this.rarity) {
                continue;
            }
            int x = blockX + random.nextInt(Constants.CHUNK_SIZE);
            int z = blockZ + random.nextInt(Constants.CHUNK_SIZE);
            spawn(worldGenRegion, random, x, z);
        }
    }

    public abstract void spawn(IWorldGenRegion world, Random random, int x, int z);
}
