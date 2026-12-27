package io.github.jmcjm.bte.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.biome.BiomeData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeGroup;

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
    /** Biome color (int) -> BTE biome ID (for FromImage mode) */
    HashMap<Integer, Integer> biomeColorMap,
    Map<Integer, BiomeGroup> groupRegistry,
    Set<Integer> biomeDepths,
    Map<Integer, List<BiomeGroup>> groupDepths,
    /** Total number of biome slots (array size for IBiome[]) */
    int totalBiomeSlots
) {
    public record BiomeEntry(
        BiomeSettings settings,
        int bteBiomeId,
        boolean isOcean
    ) {}
}
