package com.pg85.otg.gen.resource;

import com.pg85.otg.util.Pair;
import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.exceptions.InvalidConfigException;
import com.pg85.otg.interfaces.IWorldGenRegion;
import com.pg85.otg.util.helpers.RandomHelper;

import java.util.List;
import java.util.Random;

public final class FossilResource extends FrequencyResourceBase
{
    // The 1.12 form Fossil(Rarity) has no altitudes.
    private final boolean hasAltitudes;
    private final int maxAltitude;
    private final int minAltitude;

    public FossilResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(1, args);

        this.frequency = 1;
        this.rarity = readRarity(args.get(0));
        this.hasAltitudes = args.size() >= 3;
        if (this.hasAltitudes) {
            Pair<Integer, Integer> elevations = readElevations(args.get(1), args.get(2));
            this.minAltitude = elevations.getFirst();
            this.maxAltitude = elevations.getSecond();
        } else {
            this.minAltitude = 0;
            this.maxAltitude = 0;
        }
    }

    @Override
    public String toString()
    {
        return this.hasAltitudes
            ? "Fossil(" + this.rarity + "," + this.minAltitude + "," + this.maxAltitude + ")"
            : "Fossil(" + this.rarity + ")";
    }

    @Override
    public void spawn(IWorldGenRegion world, Random random, int x, int z)
    {
        // The fossil feature digs 15-24 blocks below the lower of y and the ocean floor. Without altitudes y is
        // the top of the world, so the fossil lies below the surface, as in 1.12.
        int y = this.hasAltitudes
            ? RandomHelper.numberInRange(random, this.minAltitude, this.maxAltitude)
            : world.getWorldInfo().maxY();
        world.placeFossil(random, x, y, z);
    }
}
