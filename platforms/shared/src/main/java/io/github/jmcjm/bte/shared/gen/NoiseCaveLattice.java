package io.github.jmcjm.bte.shared.gen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import org.jspecify.annotations.Nullable;

/**
 * Vanilla 26.4.1's overworld cave term on BTE's terrain: the underground term (damped cheese, spaghetti, pillars) is
 * combined at each lattice corner and interpolated, and the noodle caves join it per block, as in vanilla's final
 * density. Which of vanilla's two zones a block is in, and the entrance term {@code min(sloped_cheese, 5 * entrances)},
 * are decided per block from the terrain density the fill interpolated, so the zone stays where the terrain puts it;
 * with {@code NoiseCaveVanillaEvaluation} they are decided at each corner and interpolated with the rest, and the noodle
 * caves are sampled per block, as in vanilla.
 */
final class NoiseCaveLattice {

    /** Vanilla's terrain density (sloped_cheese) below which only entrances and noodle caves carve. */
    static final double ENTRANCE_ZONE = 1.5625;

    private final DensityVolume volume;
    private final int cellXZ;
    private final int cellY;
    private final float[] terrain;
    private final float[] cheese;
    private final float[] underground;
    private final float[] spaghetti;
    private final float[] entrances;
    private final float[] noodle;
    /** Vanilla's per-corner cave term, entrances included; null when entrances are decided per block. */
    private final float @Nullable [] caves;
    /** The noodle caves at each block of {@link #blockVolume}; null when they are interpolated from the corners. */
    private final float @Nullable [] blockNoodle;
    private final @Nullable DensityVolume blockVolume;

    /**
     * @param terrain           BTE's terrain density at each corner, in sloped_cheese units
     * @param cheese            the cheese caves, bottom slide applied without the damping
     * @param finalDensityScale the preset's final density scale, which the components already carry
     * @param bottomSlide       whether {@code NoiseCaveBottomSlide} blends the cave term towards solid near the bottom
     * @param entrancesPerCorner whether the zone and the entrance term are decided at each corner, as in vanilla
     * @param blockVolume       blocks whose noodle value is given in blockNoodle, inside the lattice; null to interpolate
     *                          the noodle corners
     */
    NoiseCaveLattice(DensityVolume volume, int cellXZ, int cellY, float[] terrain, float[] cheese, float[] spaghetti,
                     float[] pillars, float[] entrances, float[] noodle, double finalDensityScale, boolean bottomSlide,
                     boolean entrancesPerCorner, @Nullable DensityVolume blockVolume, float @Nullable [] blockNoodle) {
        this.volume = volume;
        this.cellXZ = cellXZ;
        this.cellY = cellY;
        this.terrain = terrain;
        this.spaghetti = spaghetti;
        this.entrances = entrances;
        this.noodle = noodle;
        this.blockVolume = blockVolume;
        this.blockNoodle = blockNoodle;
        this.cheese = new float[terrain.length];
        this.underground = new float[terrain.length];
        this.caves = entrancesPerCorner ? new float[terrain.length] : null;
        for (int cy = 0; cy < volume.sizeY(); cy++) {
            // Vanilla slides the damped cheese as a whole; the slide is linear, so the damping takes its weight.
            double slide = bottomSlide ? Math.clamp(cy * cellY / 24.0, 0.0, 1.0) : 1.0;
            for (int cx = 0; cx < volume.sizeX(); cx++) {
                for (int cz = 0; cz < volume.sizeZ(); cz++) {
                    int i = volume.indexUnchecked(cx, cy, cz);
                    double damping = Math.clamp(1.5 - 0.64 * terrain[i], 0.0, 0.5);
                    this.cheese[i] = (float) (cheese[i] + finalDensityScale * slide * damping);
                    this.underground[i] = (float) Math.max(Math.min(this.cheese[i], spaghetti[i]), pillars[i]);
                    if (entrancesPerCorner) {
                        boolean entranceZone = terrain[i] < ENTRANCE_ZONE;
                        this.caves[i] = entranceZone ? Math.min(terrain[i], 5.0F * entrances[i]) : this.underground[i];
                    }
                }
            }
        }
    }

    /**
     * The cave density of one block, carved where it is 0 or less. lx, ly, lz are block offsets from the lattice
     * origin. With {@code NoiseCaveVanillaEvaluation} it is on the scale of vanilla's final density, otherwise the
     * unscaled cave term; {@link #finalDensity} maps either to vanilla's final density.
     *
     * @param noSurfaceCaves no entrances and no noodle caves in the entrance zone (a column under terrain water)
     */
    double density(int lx, int ly, int lz, boolean noSurfaceCaves) {
        boolean vanilla = this.caves != null;
        double t = terrain(lx, ly, lz);
        if (t <= 0) {
            // Solid above BTE's noise surface: raised by a structure's terrain adaptation in the fill, which vanilla
            // keeps solid through its beardifier.
            return vanilla ? squeeze(1.0) : 1.0;
        }
        if (noSurfaceCaves) {
            // A column under terrain water keeps the per-block path, so no corner in the entrance zone can drag a
            // hole into the solid layer under the water.
            if (t < ENTRANCE_ZONE) {
                return vanilla ? squeeze(t) : t;
            }
            double underground = lerp(this.underground, lx, ly, lz);
            return Math.min(vanilla ? squeeze(underground) : underground, noodle(lx, ly, lz));
        }
        if (vanilla) {
            // Vanilla's final density: the noodle caves join after the 0.64 scale and the squeeze.
            return Math.min(squeeze(lerp(this.caves, lx, ly, lz)), noodle(lx, ly, lz));
        }
        if (t >= ENTRANCE_ZONE) {
            return Math.min(lerp(this.underground, lx, ly, lz), noodle(lx, ly, lz));
        }
        return Math.min(Math.min(t, 5.0 * lerp(this.entrances, lx, ly, lz)), noodle(lx, ly, lz));
    }

    /** Vanilla's final density for a value of {@link #density}. */
    double finalDensity(double density) {
        return this.caves != null ? density : squeeze(density);
    }

    /** A cave term (not the noodle) on the scale of {@link #density}. */
    double caveScale(double caveTerm) {
        return this.caves != null ? squeeze(caveTerm) : caveTerm;
    }

    /**
     * Vanilla's {@code squeeze(0.64 * caves)}, the scale its aquifer and beardifier work on. The sign, and so what is
     * carved, does not change.
     */
    static double squeeze(double caveDensity) {
        double d = Math.clamp(caveDensity * 0.64, -1.0, 1.0);
        return d / 2.0 - d * d * d / 24.0;
    }

    double terrain(int lx, int ly, int lz) {
        return lerp(this.terrain, lx, ly, lz);
    }

    /** The damped cheese caves, which carve only outside the entrance zone. */
    double cheese(int lx, int ly, int lz) {
        return lerp(this.cheese, lx, ly, lz);
    }

    double entrances(int lx, int ly, int lz) {
        return lerp(this.entrances, lx, ly, lz);
    }

    double spaghetti(int lx, int ly, int lz) {
        return lerp(this.spaghetti, lx, ly, lz);
    }

    double noodle(int lx, int ly, int lz) {
        if (this.blockNoodle == null) {
            return lerp(this.noodle, lx, ly, lz);
        }
        DensityVolume blocks = this.blockVolume;
        return this.blockNoodle[blocks.indexUnchecked(lx - (blocks.minBlockX() - this.volume.minBlockX()), ly,
                lz - (blocks.minBlockZ() - this.volume.minBlockZ()))];
    }

    private double lerp(float[] corners, int lx, int ly, int lz) {
        int cx = lx / this.cellXZ;
        int cy = ly / this.cellY;
        int cz = lz / this.cellXZ;
        double tx = (lx - cx * this.cellXZ) / (double) this.cellXZ;
        double ty = (ly - cy * this.cellY) / (double) this.cellY;
        double tz = (lz - cz * this.cellXZ) / (double) this.cellXZ;
        return Mth.lerp3(tx, ty, tz,
                corners[this.volume.indexUnchecked(cx, cy, cz)],         corners[this.volume.indexUnchecked(cx + 1, cy, cz)],
                corners[this.volume.indexUnchecked(cx, cy + 1, cz)],     corners[this.volume.indexUnchecked(cx + 1, cy + 1, cz)],
                corners[this.volume.indexUnchecked(cx, cy, cz + 1)],     corners[this.volume.indexUnchecked(cx + 1, cy, cz + 1)],
                corners[this.volume.indexUnchecked(cx, cy + 1, cz + 1)], corners[this.volume.indexUnchecked(cx + 1, cy + 1, cz + 1)]);
    }
}
