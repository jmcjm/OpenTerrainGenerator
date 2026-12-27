package io.github.jmcjm.bte.gen.resource;

import io.github.jmcjm.bte.util.Pair;
import io.github.jmcjm.bte.config.biome.BiomeResourceBase;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.helpers.MathHelper;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.BitSet;
import java.util.List;
import java.util.Random;

/**
 * Generates an ore structure by placing multiple spheres along a line.
 */
public class OreResource extends BiomeResourceBase implements IBasicResource
{
    private final int frequency;
    private final double rarity;
    private final LocalMaterialData material;
    private final int maxAltitude;
    private final int numberOfBlocks;
    private final int minAltitude;
    private final MaterialSet sourceBlocks;
    private final boolean useExtendedParams;
    private final int maxSpawn;

    public OreResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
    {
        super(biomeConfig, args);
        assureSize(7, args);

        this.material = BTEMaterialReader.get().readMaterial(args.get(0));
        this.numberOfBlocks = readInt(args.get(1), 1, 128);
        this.frequency = readInt(args.get(2), 1, 100);
        this.rarity = readRarity(args.get(3));
        Pair<Integer, Integer> elevations = readElevations(args.get(4), args.get(5));
        this.minAltitude = elevations.getFirst();
        this.maxAltitude = elevations.getSecond();

        // If there is a boolean parameter "true" after source blocks, read extended parameters (maxSpawn)
        boolean useExtendedParams = false;
        int maxSpawn = 0;
        if (args.get(args.size() - 2).toLowerCase().trim().equals("true")) {
            try {
                maxSpawn = readInt(args.get(args.size() - 1), 0, Integer.MAX_VALUE);
                // Remove the extended parameters so materials can be read as usual
                args = args.subList(0, args.size() - 2);
                useExtendedParams = true;
            } catch (InvalidConfigException ignored) { /* Extended params not present, using defaults */
            }
        }
        this.useExtendedParams = useExtendedParams;
        this.maxSpawn = maxSpawn;

        this.sourceBlocks = readMaterials(args, 6);
    }

    @Override
    public void spawnForChunkDecoration(IWorldGenRegion worldGenRegion, Random random)
    {
        // Override spawnForChunkDecoration so we can add a cache.

        int chunkX = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinX();
        int chunkZ = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinZ();
        int startX = worldGenRegion.getDecorationArea().getLeft();
        int startZ = worldGenRegion.getDecorationArea().getTop();
        int width = worldGenRegion.getDecorationArea().getWidth();
        int height = worldGenRegion.getDecorationArea().getHeight();
        // use a short since y is no more between 0-255
        short[] highestBlocksCache = new short[width * height];

        int x;
        int z;
        int spawned = 0;
        for (int t = 0; t < this.frequency; t++) {
            if (random.nextDouble() * 100.0 > this.rarity) {
                continue;
            }
            x = chunkX + random.nextInt(Constants.CHUNK_SIZE);
            z = chunkZ + random.nextInt(Constants.CHUNK_SIZE);
            if (spawn(worldGenRegion, random, false, x, z, highestBlocksCache, width, height, startX, startZ)) {
                spawned++;
            }
            if (this.maxSpawn > 0 && spawned == this.maxSpawn) {
                return;
            }
        }
    }

    public boolean spawn(
        IWorldGenRegion worldGenRegion,
        Random rand,
        boolean villageInChunk,
        int x,
        int z,
        short[] highestBlocksCache,
        int width,
        int height,
        int startX,
        int startZ
    )
    {
        BTEWorldInfo world = worldGenRegion.getWorldInfo();
        if (worldGenRegion.getConfig().getResourceSettings().isDisableOreGen()) {
            if (this.material.isOre()) {
                return true;
            }
        }

        float randomAngle = rand.nextFloat() * (float) Math.PI;
        double randomX1 = (float) (x) - MathHelper.sin(randomAngle) * (float) this.numberOfBlocks / 8.0F;
        double randomX2 = (float) (x) + MathHelper.sin(randomAngle) * (float) this.numberOfBlocks / 8.0F;
        double randomZ1 = (float) (z) - MathHelper.cos(randomAngle) * (float) this.numberOfBlocks / 8.0F;
        double randomZ2 = (float) (z) + MathHelper.cos(randomAngle) * (float) this.numberOfBlocks / 8.0F;

        int randomY = RandomHelper.numberInRange(rand, this.minAltitude, this.maxAltitude);
        double randomY1 = randomY + rand.nextInt(3) - 2;
        double randomY2 = randomY + rand.nextInt(3) - 2;

        float currentNumberOfBlocksFraction;
        double xCenter;
        double yCenter;
        double zCenter;
        double randomSize;
        double xzRadius;
        double yRadius;
        int startWorldX;
        int startWorldY;
        int startWorldZ;
        int endWorldX;
        int endWorldY;
        int endWorldZ;
        double xDistanceToCenterFraction;
        double yDistanceToCenterFraction;
        double zDistanceToCenterFraction;
        int highestSolidBlock;
        boolean hasSpawned = false;

        // The spheres overlap a lot. A block that one of them has tested is done: it was no source block, or it is
        // ore now. The box holds every sphere, whose radius is at most numberOfBlocks / 16 + 0.5.
        double maxRadius = this.numberOfBlocks / 16.0D + 0.5D;
        int boxX = MathHelper.floor(Math.min(randomX1, randomX2) - maxRadius) - 1;
        int boxY = MathHelper.floor(Math.min(randomY1, randomY2) - maxRadius) - 1;
        int boxZ = MathHelper.floor(Math.min(randomZ1, randomZ2) - maxRadius) - 1;
        int boxSizeY = MathHelper.floor(Math.max(randomY1, randomY2) + maxRadius) + 2 - boxY;
        int boxSizeZ = MathHelper.floor(Math.max(randomZ1, randomZ2) + maxRadius) + 2 - boxZ;
        BitSet tested = new BitSet();

        // NumberOfBlocks determines the radius we try to place ore blobs in, each blob has a
        // random diameter between 0 and numberOfBlocks / 16, so numberOfBlocks does two things.
        for (int currentNumberOfBlocks = 0; currentNumberOfBlocks < this.numberOfBlocks; currentNumberOfBlocks++) {
            currentNumberOfBlocksFraction = (float) currentNumberOfBlocks / (float) this.numberOfBlocks;
            xCenter = randomX2 + (randomX1 - randomX2) * (double) currentNumberOfBlocksFraction;
            yCenter = randomY2 + (randomY1 - randomY2) * (double) currentNumberOfBlocksFraction;
            zCenter = randomZ2 + (randomZ1 - randomZ2) * (double) currentNumberOfBlocksFraction;

            randomSize = rand.nextDouble() * (double) this.numberOfBlocks / 16.0D;
            xzRadius =
                ((double) (MathHelper.sin((float) Math.PI * currentNumberOfBlocksFraction) + 1.0F) * randomSize + 1.0D)
                / 2.0D;
            yRadius =
                ((double) (MathHelper.sin((float) Math.PI * currentNumberOfBlocksFraction) + 1.0F) * randomSize + 1.0D)
                / 2.0D;

            startWorldX = MathHelper.floor(xCenter - xzRadius);
            startWorldY = MathHelper.floor(yCenter - yRadius);
            startWorldZ = MathHelper.floor(zCenter - xzRadius);

            endWorldX = MathHelper.floor(xCenter + xzRadius);
            endWorldY = MathHelper.floor(yCenter + yRadius);
            endWorldZ = MathHelper.floor(zCenter + xzRadius);

            if (
                !worldGenRegion.getDecorationArea().isInAreaBeingDecorated(startWorldX, startWorldZ) ||
                !worldGenRegion.getDecorationArea().isInAreaBeingDecorated(endWorldX, endWorldZ) ||
                endWorldY < world.minY() ||
                startWorldY > world.maxY()
            )
            {
                continue;
            }

            if (startWorldY < world.minY()) {
                startWorldY = world.minY();
            }
            if (endWorldY > world.maxY()) {
                endWorldY = world.maxY();
            }

            for (int worldX = startWorldX; worldX <= endWorldX; worldX++) {
                xDistanceToCenterFraction = ((double) worldX + 0.5D - xCenter) / xzRadius;
                // Get the distance to the center as a fraction, then square it to get rid of negative values.
                // The result must be < 1.0D, otherwise it exceeded xzRadius so exclude.
                if (xDistanceToCenterFraction * xDistanceToCenterFraction < 1.0D) {
                    for (int worldZ = startWorldZ; worldZ <= endWorldZ; worldZ++) {
                        zDistanceToCenterFraction = ((double) worldZ + 0.5D - zCenter) / xzRadius;
                        // Get the distance to the center as a fraction for xz axes, then square it to get rid of negative values.
                        // Add up all squared results, the result must be < 1.0D, otherwise it exceeded xzRadius so exclude.
                        if (xDistanceToCenterFraction * xDistanceToCenterFraction
                            + zDistanceToCenterFraction * zDistanceToCenterFraction < 1.0D)
                        {
                            // Optimisation, don't look for highestblock if we're already looking below 63, default worlds have base terrain height at 63.
                            // TODO: Add sea level info to bteworldinfo, for optimisation like here
                            // The surface only caps this column: the blob's own top applies to the next one.
                            int columnEndWorldY = endWorldY;
                            if (endWorldY > 63) {
                                highestSolidBlock =
                                    highestBlocksCache[(worldX - startX) * height + (worldZ - startZ)];
                                if (highestSolidBlock == 0)  // 0 is default / unset.
                                {
                                    highestSolidBlock = worldGenRegion.getHeightMapHeight(worldX, worldZ);
                                    // TODO: This causes getHeightMapHeight to be called every time on a 0 height column,
                                    // 0 doubles as unset in the cache. At least we're aborting the column
                                    // immediately, since OreGen shouldn't be used to spawn things in empty columns. If
                                    // that's what you want, make a cloud generator or something, optimised for spawning in
                                    // air/void.
                                    highestBlocksCache[(worldX - startX) * height + (worldZ - startZ)] =
                                        (short) highestSolidBlock;
                                }
                                if (columnEndWorldY > highestSolidBlock) {
                                    columnEndWorldY = highestSolidBlock;
                                }
                            }
                            for (int worldY = startWorldY; worldY <= columnEndWorldY; worldY++) {
                                yDistanceToCenterFraction = ((double) worldY + 0.5D - yCenter) / yRadius;
                                // Get the distance to the center as a fraction for each axis, then square it to get rid of negative values.
                                // Add up all squared results, the result must be < 1.0D, otherwise it exceeded xzRadius/yRadius so exclude.
                                if (xDistanceToCenterFraction * xDistanceToCenterFraction
                                    + yDistanceToCenterFraction * yDistanceToCenterFraction
                                    + zDistanceToCenterFraction * zDistanceToCenterFraction < 1.0D)
                                {
                                    int blockInBox = ((worldX - boxX) * boxSizeZ + worldZ - boxZ) * boxSizeY + worldY - boxY;
                                    if (tested.get(blockInBox)) {
                                        continue;
                                    }
                                    tested.set(blockInBox);
                                    if (this.sourceBlocks.contains(worldGenRegion.getMaterial(
                                        worldX,
                                        worldY,
                                        worldZ
                                    )))
                                    {
                                        worldGenRegion.setBlock(worldX, worldY, worldZ, this.material);
                                        hasSpawned = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return hasSpawned;
    }

    @Override
    public String toString()
    {
        return "Ore("
               + this.material
               + ","
               + this.numberOfBlocks
               + ","
               + this.frequency
               + ","
               + this.rarity
               + ","
               + this.minAltitude
               + ","
               + this.maxAltitude
               + makeMaterials(this.sourceBlocks)
               + (this.useExtendedParams ? ",true," + this.maxSpawn : "")
               + ")";
    }
}
