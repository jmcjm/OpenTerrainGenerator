package com.pg85.otg.interfaces;

/**
 * Per-position climate values on vanilla's biome-parameter scale, for underground biome placement.
 * The values are 2D: they depend on the block column only, not on Y.
 *
 * <p>Implementations must be pure functions of the world seed and the column, and safe to call from
 * several threads, because the biome source and chunk generation each sample them on their own and
 * have to get the same answer at the same column. Underground placement always samples quart-aligned
 * columns ({@code x} and {@code z} multiples of 4).</p>
 *
 * <p>Temperature and humidity are what the {@code Noise3D} placement uses. Continentalness, erosion
 * and weirdness are meant to join here for climate-based placement.</p>
 */
public interface IClimateSampler {

    /** Vanilla's {@code minecraft:temperature} climate parameter at this column. */
    double temperature(int blockX, int blockZ);

    /** Vanilla's {@code minecraft:vegetation} climate parameter (humidity) at this column. */
    double humidity(int blockX, int blockZ);
}
