package io.github.jmcjm.bte.shared.gen;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NoiseCaveLatticeTest {

    private static final float NO_PILLAR = -1000000.0F;
    private static final float CLOSED = 1.0F;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Corners of a lattice of {@code cellsX} cells along X, one cell along Y and Z, each corner set to one value. */
    private static final class Corners {
        final DensityVolume volume;
        final float[] terrain, cheese, spaghetti, pillars, entrances, noodle;

        Corners(int cellsX, double terrain, double cheese, double spaghetti, double entrances) {
            this.volume = new DensityVolume(cellsX + 1, 2, 2, 0, 0, 0, 4, 8, 4);
            int size = this.volume.size();
            this.terrain = filled(size, terrain);
            this.cheese = filled(size, cheese);
            this.spaghetti = filled(size, spaghetti);
            this.pillars = filled(size, NO_PILLAR);
            this.entrances = filled(size, entrances);
            this.noodle = filled(size, CLOSED);
        }

        void set(float[] corners, int cx, int cy, int cz, double value) {
            corners[this.volume.indexUnchecked(cx, cy, cz)] = (float) value;
        }

        boolean carved(int lx, int ly, int lz) {
            return carved(lx, ly, lz, false);
        }

        boolean carved(int lx, int ly, int lz, boolean entrancesPerCorner) {
            return carved(lx, ly, lz, entrancesPerCorner, false);
        }

        boolean carved(int lx, int ly, int lz, boolean entrancesPerCorner, boolean noSurfaceCaves) {
            return lattice(entrancesPerCorner).density(lx, ly, lz, noSurfaceCaves) <= 0;
        }

        NoiseCaveLattice lattice(boolean vanilla) {
            return new NoiseCaveLattice(this.volume, 4, 8, this.terrain, this.cheese, this.spaghetti, this.pillars,
                    this.entrances, this.noodle, 1.0, false, vanilla, null, null);
        }

        private static float[] filled(int size, double value) {
            float[] corners = new float[size];
            Arrays.fill(corners, (float) value);
            return corners;
        }
    }

    // Terrain density is in sloped_cheese units: about 1.56 is 18 blocks under a DefaultPreset plains surface.
    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "a cheese cavern near the surface stays closed,              0.5, 0.3, -0.8, 0.2, false",
            "an entrance tunnel near the surface opens,                  0.5, -0.05, 0.4, 0.2, true",
            "a block above the noise surface raised by a structure stays, -0.2, -0.3, -0.4, -0.2, false",
            "just below the switch the cheese is damped shut,            1.9, 0.3, -0.2, 0.2, false",
            "deeper the cheese opens undamped,                           3.0, 0.3, -0.2, 0.2, true",
            "deeper an entrance tunnel opens through the spaghetti term, 3.0, -0.1, 0.4, -0.1, true",
    })
    void nearSurfaceOnlyEntrancesCarve(String name, double terrain, double entrances, double cheese, double spaghetti,
                                       boolean carved) {
        assertEquals(carved, new Corners(1, terrain, cheese, spaghetti, entrances).carved(1, 3, 2), name);
    }

    @Test
    void aPillarStandsBetweenItsCornersInTheDampingBand() {
        Corners corners = new Corners(1, 2.0, -0.5, CLOSED, CLOSED);
        for (int cy = 0; cy < 2; cy++) {
            for (int cz = 0; cz < 2; cz++) {
                corners.set(corners.pillars, 0, cy, cz, 0.15);
            }
        }
        assertEquals(false, corners.carved(1, 3, 2), "a quarter cell from the pillar's face");
    }

    @Test
    void theFaceOfADeepAndADampedCellCarvesAsTheDeepSide() {
        Corners corners = new Corners(2, 3.0, CLOSED, CLOSED, CLOSED);
        // Cheese and spaghetti cross on the shared face: each corner is open by one of them, the midpoint by neither alone.
        for (int cz = 0; cz < 2; cz++) {
            for (int cx = 0; cx < 2; cx++) {
                corners.set(corners.cheese, cx, 0, cz, -0.2);
                corners.set(corners.spaghetti, cx, 0, cz, 0.6);
                corners.set(corners.cheese, cx, 1, cz, 0.6);
                corners.set(corners.spaghetti, cx, 1, cz, -0.2);
            }
            corners.set(corners.terrain, 2, 0, cz, 2.0);
        }
        assertEquals(corners.carved(3, 4, 0), corners.carved(4, 4, 0), "either side of the face");
        assertEquals(true, corners.carved(4, 4, 0), "on the face");
    }

    @Test
    void aNoodleCrossingACavernBetweenCornersDoesNotCarveDeep() {
        Corners corners = new Corners(1, 3.0, CLOSED, CLOSED, CLOSED);
        // Each corner is open by the cheese or by the noodle, the middle of the cell by neither alone.
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                corners.set(corners.cheese, cx, 0, cz, -0.2);
                corners.set(corners.noodle, cx, 0, cz, 0.6);
                corners.set(corners.cheese, cx, 1, cz, 0.6);
                corners.set(corners.noodle, cx, 1, cz, -0.2);
            }
        }
        assertEquals(false, corners.carved(1, 4, 2), "half way between the corners");
    }

    @Test
    void anEntranceUnderTheSurfaceOpensAsVanillaOnlyPerCorner() {
        Corners corners = new Corners(1, 1.0, CLOSED, CLOSED, -0.1);
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                corners.set(corners.terrain, cx, 1, cz, -0.5);
                corners.set(corners.entrances, cx, 1, cz, 0.5);
            }
        }
        // Three blocks up the terrain is 0.44 and 5 * entrances 0.63; vanilla's corners are min(1.0, -0.5) and min(-0.5, 2.5).
        assertEquals(false, corners.carved(1, 3, 2, false), "per block");
        assertEquals(true, corners.carved(1, 3, 2, true), "per corner");
    }

    // The lower corners' underground term is 0.25: the cheese damped by 0.22 at terrain 2.0, undamped at 14.0.
    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "half way up the terrain is 0.5 in the entrance zone; the corners interpolate to (0.25 - 1.0) / 2, 2.0, 0.03, -1.0, 4",
            "a floor this steep leaves no zone; six blocks up the terrain is 1.625 and the corners -1.81,     14.0, 0.25, -2.5, 6",
    })
    void underTerrainWaterAVanillaCellKeepsTheFloor(String name, double lowerTerrain, double lowerCheese,
                                                    double upperTerrain, int ly) {
        Corners corners = new Corners(1, lowerTerrain, lowerCheese, CLOSED, CLOSED);
        for (int cx = 0; cx < 2; cx++) {
            for (int cz = 0; cz < 2; cz++) {
                corners.set(corners.terrain, cx, 1, cz, upperTerrain);
            }
        }
        assertEquals(false, corners.carved(1, ly, 2, true, true), name + ": a column without surface caves");
        assertEquals(true, corners.carved(1, ly, 2, true, false), name + ": a column with surface caves");
    }

    @Test
    void aNoodleReachesVanillasFinalDensityUnscaled() {
        Corners corners = new Corners(1, 3.0, CLOSED, CLOSED, CLOSED);
        Arrays.fill(corners.noodle, -0.3F);
        NoiseCaveLattice vanilla = corners.lattice(true);
        assertEquals(-0.3, vanilla.finalDensity(vanilla.density(1, 4, 2, false)), 1e-6, "vanilla: min(squeeze(0.64 * caves), noodle)");
        NoiseCaveLattice old = corners.lattice(false);
        assertEquals(NoiseCaveLattice.squeeze(-0.3), old.finalDensity(old.density(1, 4, 2, false)), 1e-6, "off: squeeze(0.64 * min(caves, noodle))");
    }
}
