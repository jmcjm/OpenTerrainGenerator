package io.github.jmcjm.bte.shared.biome.colors;

import io.github.jmcjm.bte.util.biome.BiomeColorRule;

/**
 * The grass and foliage rule of one biome; either may be null, which leaves that colour to vanilla.
 */
public record BiomeColorRules(BiomeColorRule grass, BiomeColorRule foliage) {
}
