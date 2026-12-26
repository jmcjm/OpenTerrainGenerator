package com.pg85.otg.shared.biome;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

/**
 * Implemented by every {@link Biome} through {@code BiomeClimateMixin}; cast a biome to this
 * interface to read climate values {@link Biome} has no getter for.
 */
public interface BiomeClimateAccess {

    Biome.TemperatureModifier otg$getTemperatureModifier();

    float otg$getTemperature(BlockPos pos, int seaLevel);
}
