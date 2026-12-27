package io.github.jmcjm.bte.interfaces;

/**
 * Per-position climate values on vanilla's biome-parameter scale, for underground biome placement.
 * The values are 2D: they depend on the block column only, not on Y.
 *
 * <p>Implementations must be pure functions of the world seed and the column, and safe to call from
 * several threads, because the biome source and chunk generation each sample them on their own and
 * have to get the same answer at the same column. Underground placement always samples quart-aligned
 * columns ({@code x} and {@code z} multiples of 4).</p>
 *
 * <p>The {@code Climate} placement reads all five values the way vanilla's biome source does. There
 * continentalness, erosion and weirdness serve only as fields that shape the underground regions: they
 * do not describe BTE's terrain, which comes from its own layers and noise.</p>
 */
public interface IClimateSampler {

    /** Vanilla's {@code minecraft:temperature} climate parameter at this column. */
    double temperature(int blockX, int blockZ);

    /** Vanilla's {@code minecraft:vegetation} climate parameter (humidity) at this column. */
    double humidity(int blockX, int blockZ);

    /** Vanilla's {@code minecraft:continentalness} climate parameter at this column. */
    double continentalness(int blockX, int blockZ);

    /** Vanilla's {@code minecraft:erosion} climate parameter at this column. */
    double erosion(int blockX, int blockZ);

    /** Vanilla's weirdness climate parameter ({@code minecraft:ridge} noise, unfolded) at this column. */
    double weirdness(int blockX, int blockZ);

    /** Vanilla's {@code overworld/offset} terrain function at this column; see {@link #depth}. */
    double offset(int blockX, int blockZ);

    /** Vanilla's depth parameter ({@code overworld/depth}) at this block: {@link #depthGradient} plus {@link #offset}. */
    default double depth(int blockX, int blockY, int blockZ) {
        return depthGradient(blockY) + offset(blockX, blockZ);
    }

    /** The Y part of vanilla's depth parameter: {@code clampedMap(y, -64, 320, 1.5, -1.5)}. */
    static double depthGradient(int blockY) {
        double t = (blockY + 64) / 384.0;
        return t < 0.0 ? 1.5 : t > 1.0 ? -1.5 : 1.5 + t * -3.0;
    }
}
