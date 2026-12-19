package com.pg85.otg.biome;

import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.gen.biome.BiomeData;
import com.pg85.otg.gen.biome.layers.BiomeGroup;

import java.util.*;

/** Resolved biome IDs, groups and relationships for layer generation and MC biome registration; no MC dependency. */
public record BiomePlan(
    List<BiomeEntry> biomeEntries,
    /** Ocean biome settings, or null if no ocean defined */
    BiomeSettings oceanBiomeConfig,
    /** Ocean temperature variant IDs: [warm, lukewarm, cold, frozen] */
    int[] oceanTemperatures,
    Map<Integer, List<BiomeData>> isleBiomesAtDepth,
    Map<Integer, List<BiomeData>> borderBiomesAtDepth,
    Map<String, List<Integer>> biomeIdsByName,
    /** Biome color (int) -> OTG biome ID (for FromImage mode) */
    HashMap<Integer, Integer> biomeColorMap,
    Map<Integer, BiomeGroup> groupRegistry,
    Set<Integer> biomeDepths,
    Map<Integer, List<BiomeGroup>> groupDepths,
    /** Total number of biome slots (array size for IBiome[]) */
    int totalBiomeSlots
) {
    public record BiomeEntry(
        BiomeSettings settings,
        int otgBiomeId,
        boolean isOcean
    ) {}
}
