package io.github.jmcjm.bte.client.preview.biome;

import io.github.jmcjm.bte.interfaces.ILayerSampler;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

import java.util.function.BooleanSupplier;
import java.util.function.IntPredicate;

/** Looks for a place near the middle of the world where a biome lies. Positions here count in blocks of 4, as biomes do. */
final class BiomeFinder {
    private static final int STEP = 16;
    private static final int MAX_RINGS = 256;
    /** The search goes on a little after the first place, for one with more of the biome. */
    private static final int CANDIDATES = 8;
    private static final int MORE_RINGS = 16;
    private static final double GOOD_SHARE = 0.6;

    private BiomeFinder() {}

    /**
     * @param giveUp ends the search with what it has found so far
     * @return the first chunk of a square of {@code chunks} chunks per side, or null
     */
    static @Nullable ChunkPos find(ILayerSampler layout, IntPredicate wanted, int chunks, BooleanSupplier giveUp) {
        ChunkPos best = null;
        double bestShare = 0;
        int candidates = 0;
        int lastRing = MAX_RINGS;
        for (int ring = 0; ring <= lastRing && !giveUp.getAsBoolean(); ring++) {
            for (int x = -ring; x <= ring; x++) {
                int zStep = Math.abs(x) == ring ? 1 : Math.max(1, 2 * ring);
                for (int z = -ring; z <= ring; z += zStep) {
                    if (!wanted.test(layout.sample(x * STEP, z * STEP))) {
                        continue;
                    }
                    ChunkPos place = centredOn(layout, wanted, x * STEP, z * STEP, chunks);
                    double share = share(layout, wanted, place, chunks);
                    if (best == null) {
                        lastRing = Math.min(ring + MORE_RINGS, MAX_RINGS);
                    }
                    if (best == null || share > bestShare) {
                        best = place;
                        bestShare = share;
                    }
                    if (bestShare >= GOOD_SHARE || ++candidates == CANDIDATES) {
                        return best;
                    }
                }
            }
        }
        return best;
    }

    /** Moves the square onto the middle of what it holds of the biome. */
    private static ChunkPos centredOn(ILayerSampler layout, IntPredicate wanted, int middleX, int middleZ, int chunks) {
        int half = chunks * 2;
        for (int round = 0; round < 3; round++) {
            long sumX = 0;
            long sumZ = 0;
            int count = 0;
            for (int x = middleX - half; x < middleX + half; x += 2) {
                for (int z = middleZ - half; z < middleZ + half; z += 2) {
                    if (wanted.test(layout.sample(x, z))) {
                        sumX += x;
                        sumZ += z;
                        count++;
                    }
                }
            }
            if (count == 0) {
                break;
            }
            middleX = (int) (sumX / count);
            middleZ = (int) (sumZ / count);
        }
        return new ChunkPos(Math.round((middleX - half) / 4f), Math.round((middleZ - half) / 4f));
    }

    private static double share(ILayerSampler layout, IntPredicate wanted, ChunkPos place, int chunks) {
        int count = 0;
        for (int x = 0; x < chunks * 4; x++) {
            for (int z = 0; z < chunks * 4; z++) {
                if (wanted.test(layout.sample(place.x() * 4 + x, place.z() * 4 + z))) {
                    count++;
                }
            }
        }
        return count / (16.0 * chunks * chunks);
    }
}
