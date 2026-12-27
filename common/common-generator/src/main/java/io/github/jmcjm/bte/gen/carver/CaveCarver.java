package io.github.jmcjm.bte.gen.carver;

import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.interfaces.ISurfaceGeneratorNoiseProvider;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.helpers.MathHelper;
import io.github.jmcjm.bte.util.helpers.RandomHelper;

import java.util.BitSet;
import java.util.Random;

public class CaveCarver extends Carver {
    public CaveCarver(DimensionPresetSettings presetConfig) {
        super(presetConfig);
    }

    @Override
    public boolean carve(
            ISurfaceGeneratorNoiseProvider noiseProvider,
            ChunkBuffer chunk,
            Random random,
            int chunkX,
            int chunkZ,
            int mainChunkX,
            int mainChunkZ,
            BitSet carvingMask,
            ICachedBiomeProvider cachedBiomeProvider,
            BTEWorldInfo bteWorldInfo
    ) {
        int branchFactor = (this.getBranchFactor() * 2 - 1) * Constants.CHUNK_SIZE;
        int caveCount =
                random.nextInt(random.nextInt(random.nextInt(this.getMaxCaveCount())
                                              + 1) + 1);

        if (this.presetConfig.getCarverSettings().isEvenCaveDistribution()) {
            caveCount = this.presetConfig.getCarverSettings().getCaveFrequency();
        }

        for (int cave = 0; cave < caveCount; ++cave) {
            double x = chunkX * Constants.CHUNK_SIZE
                       + random.nextInt(Constants.CHUNK_SIZE);
            double y = this.getCaveY(random);
            double z = chunkZ * Constants.CHUNK_SIZE
                       + random.nextInt(Constants.CHUNK_SIZE);
            // Vanilla Behavior: Defaults to 1.
            int tunnelCount =
                    this.presetConfig.getCarverSettings().getCaveSystemFrequency();

            if (random.nextInt(100) < this.presetConfig.getCarverSettings()
                                                       .getIndividualCaveRarity()) {
                float size = 1.0F + random.nextFloat() * 6.0F;
                this.carveCave(
                        noiseProvider,
                        chunk,
                        random.nextLong(),
                        mainChunkX,
                        mainChunkZ,
                        x,
                        y,
                        z,
                        size,
                        0.5D,
                        carvingMask,
                        cachedBiomeProvider,
                        bteWorldInfo
                );
                // Vanilla Behavior: Add 0 to 3 more caves when generating a spherical cave.
                // tunnelCount += random.nextInt(4);
                tunnelCount += RandomHelper.numberInRange(
                        random,
                        this.presetConfig.getCarverSettings()
                                         .getCaveSystemPocketMinSize(),
                        this.presetConfig.getCarverSettings()
                                         .getCaveSystemPocketMaxSize()
                );
            } else if (random.nextInt(100)
                       <= this.presetConfig.getCarverSettings()
                                           .getCaveSystemPocketChance() - 1) {
                tunnelCount += RandomHelper.numberInRange(
                        random,
                        this.presetConfig.getCarverSettings()
                                         .getCaveSystemPocketMinSize(),
                        this.presetConfig.getCarverSettings()
                                         .getCaveSystemPocketMaxSize()
                );
            }

            for (int r = 0; r < tunnelCount; ++r) {
                float yaw = random.nextFloat() * ((float) Math.PI * 2F);//* 6.2831855F;
                float size = (random.nextFloat() - 0.5F) / 4.0F;
                float width = this.getTunnelSystemWidth(random);
                int branchCount = branchFactor - random.nextInt(branchFactor / 4);
                this.carveTunnels(
                        noiseProvider,
                        chunk,
                        random.nextLong(),
                        mainChunkX,
                        mainChunkZ,
                        x,
                        y,
                        z,
                        width,
                        yaw,
                        size,
                        0,
                        branchCount,
                        this.getTunnelSystemHeightWidthRatio(),
                        carvingMask,
                        cachedBiomeProvider,
                        bteWorldInfo
                );
            }
        }

        return true;
    }

    @Override
    public boolean isStartChunk(Random random, int chunkX, int chunkZ) {
        if (this.presetConfig.getCarverSettings().getCaveFrequency() <= 0) {
            return false;
        }

        // Vanilla uses 0.0-1.0, we use 0-100.
        return random.nextInt(100) < this.presetConfig.getCarverSettings()
                                                      .getCaveRarity();
    }

    protected int getMaxCaveCount() {
        // Vanilla Behavior: Defaults to 15.
        return this.presetConfig.getCarverSettings().getCaveFrequency();
    }

    protected float getTunnelSystemWidth(Random random) {
        float width = random.nextFloat() * 2.0F + random.nextFloat();
        if (random.nextInt(10) == 0) {
            width *= random.nextFloat() * random.nextFloat() * 3.0F + 1.0F;
        }

        return width;
    }

    protected double getTunnelSystemHeightWidthRatio() {
        return 1.0D;
    }

    protected int getCaveY(Random random) {
        // Vanilla Behavior: Random value from 8 to 120, biased downwards.
        // return random.nextInt(random.nextInt(120) + 8);
        if (this.presetConfig.getCarverSettings().isEvenCaveDistribution()) {
            return RandomHelper.numberInRange(
                    random,
                    this.presetConfig.getCarverSettings().getCaveMinAltitude(),
                    this.presetConfig.getCarverSettings().getCaveMaxAltitude()
            );
        } else {
            return random.nextInt(random.nextInt(this.presetConfig.getCarverSettings()
                                                                  .getCaveMaxAltitude()
                                                 - this.presetConfig.getCarverSettings()
                                                                    .getCaveMinAltitude()
                                                 + 1) + 1)
                   + this.presetConfig.getCarverSettings().getCaveMinAltitude();
        }
    }

    protected void carveCave(
            ISurfaceGeneratorNoiseProvider noiseProvider,
            ChunkBuffer chunk,
            long seed,
            int mainChunkX,
            int mainChunkZ,
            double x,
            double y,
            double z,
            float yaw,
            double yawPitchRatio,
            BitSet carvingMask,
            ICachedBiomeProvider cachedBiomeProvider,
            BTEWorldInfo bteWorldInfo
    ) {
        //double scaledYaw = 1.5D + (double)(MathHelper.sin(((float)Math.PI / 2F)) * yaw);
        double scaledYaw = 1.5D + (double) (MathHelper.sin(1.5707964F) * yaw);
        double scaledPitch = scaledYaw * yawPitchRatio;
        this.carveRegion(
                noiseProvider,
                null,
                chunk,
                seed,
                mainChunkX,
                mainChunkZ,
                x + 1.0D,
                y,
                z,
                scaledYaw,
                scaledPitch,
                carvingMask,
                cachedBiomeProvider,
                bteWorldInfo
        );
    }

    protected void carveTunnels(
            ISurfaceGeneratorNoiseProvider noiseProvider,
            ChunkBuffer chunk,
            long seed,
            int mainChunkX,
            int mainChunkZ,
            double x,
            double y,
            double z,
            float width,
            float yaw,
            float pitch,
            int branchStartIndex,
            int branchCount,
            double yawPitchRatio,
            BitSet carvingMask,
            ICachedBiomeProvider cachedBiomeProvider,
            BTEWorldInfo bteWorldInfo
    ) {
        Random random = new Random(seed);
        int nextBranchIndex = random.nextInt(branchCount / 2) + branchCount / 4;
        boolean isBigger = random.nextInt(6) == 0;
        float yawChange = 0.0F;
        float pitchChange = 0.0F;
        double currentYaw;
        double currentPitch;
        float delta;

        for (
                int branchIndex = branchStartIndex;
                branchIndex < branchCount;
                ++branchIndex
        ) {
            currentYaw =
                    1.5D + (double) (MathHelper.sin(3.1415927F * (float) branchIndex
                                                    / (float) branchCount) * width);
            //currentYaw = 1.5D + (double)(MathHelper.sin((float)Math.PI * (float)branchIndex / (float)branchCount) * width);
            currentPitch = currentYaw * yawPitchRatio;
            delta = MathHelper.cos(pitch);
            x += MathHelper.cos(yaw) * delta;
            y += MathHelper.sin(pitch);
            z += MathHelper.sin(yaw) * delta;
            pitch *= isBigger ? 0.92F : 0.7F;
            pitch += pitchChange * 0.1F;
            yaw += yawChange * 0.1F;
            pitchChange *= 0.9F;
            yawChange *= 0.75F;
            pitchChange += (random.nextFloat() - random.nextFloat())
                           * random.nextFloat()
                           * 2.0F;
            yawChange += (random.nextFloat() - random.nextFloat())
                         * random.nextFloat()
                         * 4.0F;
            if (branchIndex == nextBranchIndex && width > 1.0F) {
                this.carveTunnels(
                        noiseProvider,
                        chunk,
                        random.nextLong(),
                        mainChunkX,
                        mainChunkZ,
                        x,
                        y,
                        z,
                        random.nextFloat() * 0.5F + 0.5F,
                        yaw - 1.5707964F,
                        pitch / 3.0F,
                        branchIndex,
                        branchCount,
                        1.0D,
                        carvingMask,
                        cachedBiomeProvider,
                        bteWorldInfo
                );
                this.carveTunnels(
                        noiseProvider,
                        chunk,
                        random.nextLong(),
                        mainChunkX,
                        mainChunkZ,
                        x,
                        y,
                        z,
                        random.nextFloat() * 0.5F + 0.5F,
                        yaw + 1.5707964F,
                        pitch / 3.0F,
                        branchIndex,
                        branchCount,
                        1.0D,
                        carvingMask,
                        cachedBiomeProvider,
                        bteWorldInfo
                );
                return;
            }

            if (random.nextInt(4) != 0) {
                if (!this.canCarveBranch(
                        mainChunkX,
                        mainChunkZ,
                        x,
                        z,
                        branchIndex,
                        branchCount,
                        width
                )) {
                    return;
                }

                this.carveRegion(
                        noiseProvider,
                        null,
                        chunk,
                        seed,
                        mainChunkX,
                        mainChunkZ,
                        x,
                        y,
                        z,
                        currentYaw,
                        currentPitch,
                        carvingMask,
                        cachedBiomeProvider,
                        bteWorldInfo
                );
            }
        }
    }

    @Override
    protected boolean isPositionExcluded(
            float[] cache,
            double scaledRelativeX,
            double scaledRelativeY,
            double scaledRelativeZ,
            int y,
            BTEWorldInfo bteWorldInfo
    ) {
        return scaledRelativeY <= -0.7D
               || scaledRelativeX * scaledRelativeX
                  + scaledRelativeY * scaledRelativeY
                  + scaledRelativeZ * scaledRelativeZ >= 1.0D;
    }
}
