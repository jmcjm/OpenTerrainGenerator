package com.pg85.otg.shared.biome.colors;

import com.pg85.otg.util.biome.BiomeColorRule;

/**
 * The grass and foliage rule of one biome; either may be null, which leaves that colour to vanilla.
 */
public record BiomeColorRules(BiomeColorRule grass, BiomeColorRule foliage) {
}
