package com.pg85.otg.test.biome;

import com.pg85.otg.interfaces.ILayerSampler;
import com.pg85.otg.interfaces.ILayerSource;

/** Test ILayerSource: either one biome everywhere or a deterministic per-coordinate pick from a list. */
public class TestBiomeProvider implements ILayerSource {

    private final int defaultBiomeId;
    private final long seed;
    private final int[] availableBiomeIds;
    private final boolean singleBiomeMode;

    public TestBiomeProvider(int defaultBiomeId) {
        this.defaultBiomeId = defaultBiomeId;
        this.seed = 0;
        this.availableBiomeIds = null;
        this.singleBiomeMode = true;
    }

    public TestBiomeProvider(long seed, int[] availableBiomeIds) {
        this.defaultBiomeId = availableBiomeIds.length > 0 ? availableBiomeIds[0] : 0;
        this.seed = seed;
        this.availableBiomeIds = availableBiomeIds.clone();
        this.singleBiomeMode = false;
    }

    @Override
    public ILayerSampler getSampler() {
        if (singleBiomeMode) {
            return (x, z) -> defaultBiomeId;
        } else {
            return (x, z) -> {
                if (availableBiomeIds == null || availableBiomeIds.length == 0) {
                    return defaultBiomeId;
                }
                int hash = computeHash(seed, x, z);
                int index = Math.abs(hash) % availableBiomeIds.length;
                return availableBiomeIds[index];
            };
        }
    }

    private int computeHash(long seed, int x, int z) {
        long hash = seed;
        hash ^= x * 0x5DEECE66DL;
        hash ^= z * 0xB3C6EF3720L;
        hash ^= (hash >>> 33);
        hash *= 0xFF51AFD7ED558CCDL;
        hash ^= (hash >>> 33);
        return (int) hash;
    }
}
