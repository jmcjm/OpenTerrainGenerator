package io.github.jmcjm.bte.constants.settings;

/** How a dimension preset places its underground biomes. */
public enum UndergroundBiomePlacement {
    /** Independent 3D noise regions per underground biome, sized by UndergroundRegionSize and UndergroundBiomeRarity. */
    Noise3D,
    /** Vanilla-style nearest-target selection over the climate parameters and the depth below the solid surface. */
    Climate
}
