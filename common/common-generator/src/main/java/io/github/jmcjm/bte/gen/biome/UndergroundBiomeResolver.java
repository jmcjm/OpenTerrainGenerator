package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.biome.UndergroundBiomeSettings;
import io.github.jmcjm.bte.constants.settings.SurfaceDepthReference;
import io.github.jmcjm.bte.constants.settings.UndergroundBiomePlacement;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IClimateSampler;
import io.github.jmcjm.bte.interfaces.IUndergroundBiomeMap;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;

/**
 * Resolves underground biomes from a 3D noise field, independent of the surface biome
 * by default. Pre-computes per-surface-biome candidate lists at construction.
 *
 * <p>Per position, a candidate's coverage is scaled down by the depth fade below the surface and by
 * its optional climate and solid-surface depth gates ({@link Gates}). Every such term is a weight in
 * [0, 1] that only lowers coverage, which is what keeps the lazy {@code resolve} overload and
 * {@link #canOnlyResolveTo} exact.</p>
 *
 * <p>With {@link UndergroundBiomePlacement#Climate} the noise regions are not used. Every underground biome is
 * then a target box over the five climate parameters and the depth below the solid surface, and the nearest
 * box wins against "no underground biome", as in vanilla's {@code Climate.ParameterList}; see
 * {@link #resolveClimate}.</p>
 *
 * <p>Thread-safe: all state immutable after construction ({@link Column} instances are per lookup).</p>
 */
public class UndergroundBiomeResolver {

    /** Blocks over which the underground zone fades in below the surface threshold. */
    private static final int DEPTH_TRANSITION = 16;

    private static final int QUANTILE_SAMPLES = 4096;

    /** Width (in noise-value units) of the cross-fade band straddling each region's coverage threshold. */
    private static final double BLEND_BAND = 0.12;

    /**
     * Below this BiomeTemperature a surface biome is cold (snow falls, as in vanilla), for
     * {@code RequireColdSurface}.
     */
    private static final float COLD_SURFACE_TEMPERATURE = 0.15f;

    /** Returned (shared, never mutated by callers) when a position has no cave-scale influence. */
    private static final float[] ALL_ONES = { 1f, 1f, 1f, 1f, 1f };

    /**
     * @param gates the candidate's climate and depth gates, or null when it has none (then no gate input
     *              is ever computed for it and its placement is exactly the ungated one)
     */
    public record UndergroundCandidate(
            int bteBiomeId, int minY, int maxY, int priority,
            float coverage, int regionSize, float verticalScale, float[] caveScale, Gates gates) {}

    /**
     * Per-position gates of one underground biome, each a coverage weight in [0, 1].
     *
     * <p>Climate: each limit that is set (see {@link UndergroundBiomeSettings#hasClimateGate}) has a soft
     * edge {@code blend} wide, centred on the limit: weight 1 inside the range, 0 outside, linear across
     * the edge. A blend of 0 is a hard cut.</p>
     *
     * <p>Depth: blocks below the solid surface must lie within [minDepth, maxDepth]; the weight rises
     * from 0 to 1 over {@link #DEPTH_TRANSITION} blocks inside each limit that is set.</p>
     */
    public record Gates(
            boolean[] climateSet, float[] climateMin, float[] climateMax, float blend,
            boolean depth, boolean minDepthSet, int minDepth, boolean maxDepthSet, int maxDepth) {

        static Gates of(UndergroundBiomeSettings ubs) {
            float[] min = ubs.getClimateMin();
            float[] max = ubs.getClimateMax();
            boolean[] set = new boolean[CLIMATE_PARAMETERS];
            boolean climate = false;
            for (int i = 0; i < CLIMATE_PARAMETERS; i++) {
                set[i] = min[i] > UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MIN
                        || max[i] < UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MAX;
                climate |= set[i];
            }
            boolean depth = ubs.hasSurfaceDepthGate();
            if (!climate && !depth) return null;
            int minDepthDefault = UndergroundBiomeSettings.MIN_SURFACE_DEPTH.getDefaultValue();
            int maxDepthDefault = UndergroundBiomeSettings.MAX_SURFACE_DEPTH.getDefaultValue();
            return new Gates(
                    set, min, max, ubs.getClimateBlend(),
                    depth, ubs.getMinSurfaceDepth() > minDepthDefault, ubs.getMinSurfaceDepth(),
                    ubs.getMaxSurfaceDepth() < maxDepthDefault, ubs.getMaxSurfaceDepth());
        }

        boolean climate() {
            for (boolean set : this.climateSet) {
                if (set) return true;
            }
            return false;
        }
    }

    /** Climate parameters, in this order: temperature, humidity, continentalness, erosion, weirdness. */
    private static final int CLIMATE_PARAMETERS = UndergroundBiomeSettings.CLIMATE_PARAMETER_COUNT;

    /**
     * One underground biome in {@link UndergroundBiomePlacement#Climate} placement: its target box on vanilla's
     * quantized parameter scale ({@link #quantize}), indexed temperature, humidity, continentalness, erosion,
     * weirdness, and its depth limits in blocks below the solid surface, or on vanilla's depth parameter when
     * {@code vanillaDepth} ({@link SurfaceDepthReference#Vanilla}).
     *
     * @param winBound {@code winBound[D]} is the largest climate distance with which this biome can still beat
     *                 "no underground biome" at some depth between 0 and D blocks (see {@link #resolveClimate})
     */
    private record ClimateTarget(int bteBiomeId, int minY, int maxY, long[] min, long[] max,
                                 long minDepth, long maxDepth, boolean vanillaDepth, long[] winBound,
                                 float[] caveScale) {}

    /**
     * Gate inputs of one quart-aligned column, computed lazily and at most once: the climate values
     * and the solid-surface height. Create one per column per lookup with {@link #column}; not
     * thread-safe.
     */
    public static final class Column {
        private final IClimateSampler climate;
        private final int worldX;
        private final int worldZ;
        private final IntSupplier solidSurfaceY;
        /** Identity of the solid-surface estimator: cached columns are reused only for the same one. */
        private final int solidSurfaceEpoch;
        private final int solidSurfaceCeilingY;
        /** Climate placement only: this thread's recent columns, else null. */
        private final ColumnCache cache;
        private final double[] climateValues = { Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN };
        private long[] climateDistances;
        private double offset = Double.NaN;
        private int solidSurface;
        private boolean solidSurfaceKnown;

        private Column(IClimateSampler climate, int worldX, int worldZ, int solidSurfaceEpoch, IntSupplier solidSurfaceY,
                       int solidSurfaceCeilingY, ColumnCache cache) {
            this.cache = cache;
            this.solidSurfaceEpoch = solidSurfaceEpoch;
            this.climate = climate;
            this.worldX = worldX;
            this.worldZ = worldZ;
            this.solidSurfaceY = solidSurfaceY;
            this.solidSurfaceCeilingY = solidSurfaceCeilingY;
        }

        /** @param parameter 0 temperature, 1 humidity, 2 continentalness, 3 erosion, 4 weirdness */
        double climate(int parameter) {
            double value = this.climateValues[parameter];
            if (Double.isNaN(value)) {
                value = switch (parameter) {
                    case 0 -> this.climate.temperature(this.worldX, this.worldZ);
                    case 1 -> this.climate.humidity(this.worldX, this.worldZ);
                    case 2 -> this.climate.continentalness(this.worldX, this.worldZ);
                    case 3 -> this.climate.erosion(this.worldX, this.worldZ);
                    default -> this.climate.weirdness(this.worldX, this.worldZ);
                };
                this.climateValues[parameter] = value;
            }
            return value;
        }

        /**
         * Squared climate distance of every target, without depth, followed by that of "no underground biome"
         * (index {@code targets.length}, see {@link #noneClimateDistance}); computed once per column.
         */
        long[] climateDistances(ClimateTarget[] targets) {
            if (this.climateDistances == null && this.cache != null) {
                int slot = this.cache.slot(this.worldX, this.worldZ, this.solidSurfaceEpoch, this.solidSurfaceCeilingY);
                if (this.cache.distances[slot] == null) this.cache.distances[slot] = computeClimateDistances(targets);
                this.climateDistances = this.cache.distances[slot];
            }
            if (this.climateDistances == null) this.climateDistances = computeClimateDistances(targets);
            return this.climateDistances;
        }

        private long[] computeClimateDistances(ClimateTarget[] targets) {
            long[] point = new long[CLIMATE_PARAMETERS];
            for (int p = 0; p < CLIMATE_PARAMETERS; p++) point[p] = quantize(climate(p));
            long[] distances = new long[targets.length + 1];
            for (int i = 0; i < targets.length; i++) {
                ClimateTarget target = targets[i];
                long sum = 0L;
                for (int p = 0; p < CLIMATE_PARAMETERS; p++) {
                    long d = parameterDistance(target.min()[p], target.max()[p], point[p]);
                    sum += d * d;
                }
                distances[i] = sum;
            }
            distances[targets.length] = noneClimateDistance(point);
            return distances;
        }

        /** Vanilla's terrain offset of this column ({@link IClimateSampler#offset}); computed once per column. */
        double offset() {
            if (Double.isNaN(this.offset) && this.cache != null) {
                int slot = this.cache.slot(this.worldX, this.worldZ, this.solidSurfaceEpoch, this.solidSurfaceCeilingY);
                if (Double.isNaN(this.cache.offset[slot])) this.cache.offset[slot] = this.climate.offset(this.worldX, this.worldZ);
                this.offset = this.cache.offset[slot];
            }
            if (Double.isNaN(this.offset)) this.offset = this.climate.offset(this.worldX, this.worldZ);
            return this.offset;
        }

        int solidSurfaceY() {
            if (!this.solidSurfaceKnown) {
                if (this.cache != null) {
                    int slot = this.cache.slot(this.worldX, this.worldZ, this.solidSurfaceEpoch, this.solidSurfaceCeilingY);
                    if (!this.cache.solidKnown[slot]) {
                        this.cache.solid[slot] = this.solidSurfaceY.getAsInt();
                        this.cache.solidKnown[slot] = true;
                    }
                    this.solidSurface = this.cache.solid[slot];
                } else {
                    this.solidSurface = this.solidSurfaceY.getAsInt();
                }
                this.solidSurfaceKnown = true;
            }
            return this.solidSurface;
        }

        boolean hasClimate() {
            return this.climate != null;
        }
    }

    /**
     * Climate placement: per-thread, direct-mapped cache of the climate distances and solid surface of recent
     * quart columns, since the biome source answers every quart of a chunk separately. It holds only primitives:
     * a reference to the estimator would keep its generator, and the level behind it, alive through the worker
     * thread after the world is closed.
     */
    static final class ColumnCache {
        private static final int SIZE = 256;
        private final int[] x = new int[SIZE];
        private final int[] z = new int[SIZE];
        private final int[] ceiling = new int[SIZE];
        private final int[] epoch = new int[SIZE];
        private final boolean[] used = new boolean[SIZE];
        final long[][] distances = new long[SIZE][];
        final double[] offset = new double[SIZE];
        final int[] solid = new int[SIZE];
        final boolean[] solidKnown = new boolean[SIZE];

        /** Slot of this column, cleared first when it held another column. */
        int slot(int worldX, int worldZ, int solidSurfaceEpoch, int ceilingY) {
            int slot = (((worldX >> 2) & 15) << 4) | ((worldZ >> 2) & 15);
            if (!this.used[slot] || this.x[slot] != worldX || this.z[slot] != worldZ || this.ceiling[slot] != ceilingY
                    || this.epoch[slot] != solidSurfaceEpoch) {
                this.used[slot] = true;
                this.epoch[slot] = solidSurfaceEpoch;
                this.x[slot] = worldX;
                this.z[slot] = worldZ;
                this.ceiling[slot] = ceilingY;
                this.distances[slot] = null;
                this.offset[slot] = Double.NaN;
                this.solidKnown[slot] = false;
            }
            return slot;
        }
    }

    /** Climate placement only, else null. */
    private final ThreadLocal<ColumnCache> columnCache;

    /** Null when no sampler was supplied: climate gates are then ignored (logged at construction). */
    private final IClimateSampler climateSampler;

    /** The placement actually used: {@code Climate} falls back to {@code Noise3D} without a climate sampler. */
    private final UndergroundBiomePlacement placement;

    /** Climate placement only: every underground biome, ordered by priority (lowest value first), else null. */
    private final ClimateTarget[] climateTargets;

    /**
     * Climate placement only: per surface biome id, which of {@link #climateTargets} its surface conditions
     * admit. Absent for surface biomes that admit none, so those never have an underground biome.
     */
    private final Int2ObjectOpenHashMap<boolean[]> admittedBySurfaceBiome;

    private final Int2ObjectOpenHashMap<List<UndergroundCandidate>> candidatesBySurfaceBiome;
    private final Int2ObjectOpenHashMap<Integer> startOffsetBySurfaceBiome;
    private final Int2ObjectOpenHashMap<UndergroundRegionNoise> noiseByBiomeId;

    /** Sorted empirical samples of the noise value distribution; maps coverage -> threshold. */
    private final float[] coverageQuantiles;

    private final boolean hasCaveScaling;

    /**
     * @param climateSampler the climate noise for the climate gates, seeded from the same world seed; may be
     *                       null when no candidate needs it (a preset with climate limits then logs a warning
     *                       and places those biomes without the climate gates)
     */
    public UndergroundBiomeResolver(IBiome[] biomesById, long worldSeed, IClimateSampler climateSampler) {
        this(biomesById, worldSeed, climateSampler, UndergroundBiomePlacement.Noise3D);
    }

    /**
     * @param placement how the preset places underground biomes; {@code Climate} needs a climate sampler and
     *                  places with {@code Noise3D} (logging an error) when there is none
     */
    public UndergroundBiomeResolver(IBiome[] biomesById, long worldSeed, IClimateSampler climateSampler,
                                    UndergroundBiomePlacement placement) {
        this.climateSampler = climateSampler;
        this.candidatesBySurfaceBiome = new Int2ObjectOpenHashMap<>();
        this.startOffsetBySurfaceBiome = new Int2ObjectOpenHashMap<>();
        this.noiseByBiomeId = new Int2ObjectOpenHashMap<>();

        List<UndergroundBiomeInfo> undergroundBiomes = new ArrayList<>();
        for (int id = 0; id < biomesById.length; id++) {
            if (biomesById[id] == null) continue;
            BiomeSettings settings = biomesById[id].getBiomeSettings();
            if (settings.getUndergroundSettings() == null) continue;
            UndergroundBiomeSettings ubs = settings.getUndergroundSettings();
            if (!ubs.isUndergroundBiome()) continue;
            undergroundBiomes.add(new UndergroundBiomeInfo(
                    id, settings.getConfigName(),
                    ubs.getUndergroundMinY(), ubs.getUndergroundMaxY(), ubs.getUndergroundPriority(),
                    ubs.getUndergroundBiomeRarity(), ubs.getUndergroundRegionSize(), ubs.getUndergroundVerticalScale(),
                    ubs.getMinSurfaceTemperature(), ubs.getMaxSurfaceTemperature(),
                    ubs.getMinSurfaceWetness(), ubs.getMaxSurfaceWetness(),
                    ubs.isRequireColdSurface(),
                    ubs.getCaveScales(), Gates.of(ubs)));
            this.noiseByBiomeId.put(id, new UndergroundRegionNoise(worldSeed, id));
        }

        this.coverageQuantiles = buildCoverageQuantiles(worldSeed);

        boolean anyScaling = false;
        for (UndergroundBiomeInfo ub : undergroundBiomes) {
            for (float s : ub.caveScale()) {
                if (s != 1.0f) { anyScaling = true; break; }
            }
            if (anyScaling) break;
        }
        this.hasCaveScaling = anyScaling;

        boolean climatePlacement = placement == UndergroundBiomePlacement.Climate;
        if (climatePlacement && climateSampler == null) {
            BTELog.error(LogCategory.BIOME_REGISTRY,
                    "UndergroundBiomePlacement: Climate needs the climate noise, which is not available here; placing underground biomes with Noise3D");
            climatePlacement = false;
        }
        this.placement = climatePlacement ? UndergroundBiomePlacement.Climate : UndergroundBiomePlacement.Noise3D;

        if (climateSampler == null) {
            for (UndergroundBiomeInfo ub : undergroundBiomes) {
                if (ub.gates() != null && ub.gates().climate()) {
                    BTELog.warn(LogCategory.BIOME_REGISTRY,
                            "No climate sampler for the underground biome resolver; climate limits of {} and other underground biomes are ignored",
                            ub.biomeName());
                    break;
                }
            }
        }

        for (int surfaceId = 0; surfaceId < biomesById.length; surfaceId++) {
            if (biomesById[surfaceId] == null) continue;
            BiomeSettings surfaceSettings = biomesById[surfaceId].getBiomeSettings();
            UndergroundBiomeSettings surfaceUbs = surfaceSettings.getUndergroundSettings();

            int startOffset = (surfaceUbs != null) ? surfaceUbs.getUndergroundBiomeStartOffset() : 8;
            this.startOffsetBySurfaceBiome.put(surfaceId, Integer.valueOf(startOffset));

            if (surfaceUbs != null && surfaceUbs.isUndergroundBiome()) continue;

            float surfaceTemp = surfaceSettings.getVisualSettings().getBiomeTemperature();
            float surfaceWet = surfaceSettings.getVisualSettings().getBiomeWetness();
            boolean coldSurface = surfaceTemp < COLD_SURFACE_TEMPERATURE
                    || surfaceSettings.getSurfaceSettings().isUseFrozenOceanTemperature();

            List<String> allowed = (surfaceUbs != null) ? surfaceUbs.getAllowedUndergroundBiomes() : List.of();
            List<String> disallowed = (surfaceUbs != null) ? surfaceUbs.getDisallowedUndergroundBiomes() : List.of();
            boolean hasAllowedFilter = allowed != null && !allowed.isEmpty();
            boolean hasDisallowedFilter = disallowed != null && !disallowed.isEmpty();

            List<UndergroundCandidate> candidates = new ArrayList<>();
            for (UndergroundBiomeInfo ub : undergroundBiomes) {
                if (surfaceTemp < ub.minTemp || surfaceTemp > ub.maxTemp) continue;
                if (surfaceWet < ub.minWet || surfaceWet > ub.maxWet) continue;
                if (ub.requireColdSurface && !coldSurface) continue;
                if (hasAllowedFilter && !allowed.contains(ub.biomeName)) continue;
                if (hasDisallowedFilter && disallowed.contains(ub.biomeName)) continue;
                candidates.add(new UndergroundCandidate(
                        ub.bteBiomeId, ub.minY, ub.maxY, ub.priority,
                        ub.coverage, ub.regionSize, ub.verticalScale, ub.caveScale(), ub.gates()));
            }
            candidates.sort(Comparator.comparingInt(UndergroundCandidate::priority));
            if (!candidates.isEmpty()) {
                this.candidatesBySurfaceBiome.put(surfaceId, List.copyOf(candidates));
            }
        }

        if (climatePlacement) {
            List<UndergroundBiomeInfo> ordered = new ArrayList<>(undergroundBiomes);
            ordered.sort(Comparator.comparingInt(UndergroundBiomeInfo::priority)); // stable: id order breaks ties
            this.climateTargets = new ClimateTarget[ordered.size()];
            for (int i = 0; i < ordered.size(); i++) {
                this.climateTargets[i] = climateTarget(ordered.get(i), biomesById[ordered.get(i).bteBiomeId()]
                        .getBiomeSettings().getUndergroundSettings());
            }
            this.admittedBySurfaceBiome = new Int2ObjectOpenHashMap<>();
            for (var entry : this.candidatesBySurfaceBiome.int2ObjectEntrySet()) {
                boolean[] admitted = new boolean[this.climateTargets.length];
                for (UndergroundCandidate c : entry.getValue()) {
                    for (int i = 0; i < this.climateTargets.length; i++) {
                        if (this.climateTargets[i].bteBiomeId() == c.bteBiomeId()) admitted[i] = true;
                    }
                }
                this.admittedBySurfaceBiome.put(entry.getIntKey(), admitted);
            }
            this.columnCache = ThreadLocal.withInitial(ColumnCache::new);
        } else {
            this.climateTargets = null;
            this.admittedBySurfaceBiome = null;
            this.columnCache = null;
        }

        BTELog.info(LogCategory.BIOME_REGISTRY,
                "Underground biome resolver initialized: %d underground biomes, %d surface biomes have candidates, placement %s",
                undergroundBiomes.size(), candidatesBySurfaceBiome.size(), this.placement);
    }

    /**
     * Builds an empirical, sorted sample of the noise value distribution. Perlin output is
     * not uniform, so we calibrate coverage% against the real distribution: see
     * {@link #thresholdForCoverage}. The distribution shape is seed-independent in frequency,
     * so one calibration noise represents all underground biomes.
     */
    private static float[] buildCoverageQuantiles(long worldSeed) {
        UndergroundRegionNoise calibration = new UndergroundRegionNoise(worldSeed, 0x5EED);
        java.util.Random probe = new java.util.Random(worldSeed ^ 0xA17C5EEDL);
        float[] samples = new float[QUANTILE_SAMPLES];
        for (int i = 0; i < QUANTILE_SAMPLES; i++) {
            int x = probe.nextInt(1_000_000) - 500_000;
            int y = probe.nextInt(1_000_000) - 500_000;
            int z = probe.nextInt(1_000_000) - 500_000;
            samples[i] = (float) calibration.sample(x, y, z, 1.0, 1.0);
        }
        java.util.Arrays.sort(samples);
        return samples;
    }

    /**
     * Maps a desired coverage fraction [0,1] to the noise threshold that yields approximately that fraction
     * of volume, using the empirical distribution. Must stay non-increasing in coverageFraction: the lazy
     * resolve overload and canOnlyResolveTo depend on it to stay exact.
     */
    private float thresholdForCoverage(double coverageFraction) {
        double q = 1.0 - coverageFraction; // we want P(n >= threshold) == coverageFraction
        if (q <= 0.0) return Float.NEGATIVE_INFINITY;
        if (q >= 1.0) return Float.POSITIVE_INFINITY;
        int idx = (int) (q * (this.coverageQuantiles.length - 1));
        return this.coverageQuantiles[idx];
    }

    /**
     * Used by chunk generation. Biome source lookups use the lazy
     * {@link #resolve(int, int, int, int, IntSupplier)} overload and {@link #canOnlyResolveTo}, which must
     * return exactly what this method returns, or blocks and the biome source disagree at the same position.
     * Any change to the decision logic here (depth fade, candidate order, per-candidate terms,
     * {@link #thresholdForCoverage}) has to be mirrored there, and must keep the invariant they rely on:
     * the effective coverage never exceeds the full coverage {@code coverage / 100}, nor the full coverage
     * times the climate weight, and the threshold never decreases when coverage decreases.
     *
     * @param column gate inputs of this column, from {@link #column} with the same x and z
     * @return BTE biome id of the underground biome at this position, or -1 for none.
     */
    public int resolve(int surfaceBiomeId, int worldX, int worldY, int worldZ, int estimatedSurfaceY, Column column) {
        if (this.climateTargets != null) return resolveClimate(surfaceBiomeId, worldY, column);
        Integer startOffset = this.startOffsetBySurfaceBiome.get(surfaceBiomeId);
        if (startOffset == null) return -1;

        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return -1;

        int undergroundStart = estimatedSurfaceY - startOffset.intValue();
        if (worldY >= undergroundStart) return -1;

        double depthWeight = (undergroundStart - worldY) / (double) DEPTH_TRANSITION;
        if (depthWeight > 1.0) depthWeight = 1.0;

        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.bteBiomeId());
            if (noise == null) continue;
            double n = noise.sample(worldX, worldY, worldZ, c.regionSize(), c.verticalScale());
            Gates gates = c.gates();
            double gateWeight = 1.0;
            if (gates != null) {
                // Gates only lower coverage, so a sample below the ungated threshold cannot match: skip
                // the gate inputs for it (exact, see the lazy overload).
                if (n < thresholdForCoverage(c.coverage() / 100.0)) continue;
                double climateWeight = climateWeight(gates, column);
                if (n < thresholdForCoverage((c.coverage() / 100.0) * climateWeight)) continue;
                gateWeight = climateWeight * depthGateWeight(gates, column, worldY);
            }
            double effectiveCoverage = (c.coverage() / 100.0) * depthWeight; // [0,1] target volume fraction
            if (gates != null) effectiveCoverage *= gateWeight;
            float threshold = thresholdForCoverage(effectiveCoverage);
            if (n >= threshold) return c.bteBiomeId();
        }
        return -1;
    }

    /**
     * Gate inputs for the quart-aligned column at {@code worldX, worldZ}. Pass the same column to every
     * lookup of that column; the climate values and the solid surface are computed at most once, and only
     * if a candidate's gates need them.
     *
     * @param solidSurfaceEpoch    the {@link #nextSolidSurfaceEpoch} of the estimator behind {@code solidSurfaceY}
     *                             (0 without one): the per-thread column cache reuses a solid surface only for the
     *                             same estimator
     * @param solidSurfaceY        the solid-surface height of this column (terrain without water), asked for only
     *                             by candidates with MinSurfaceDepth or MaxSurfaceDepth set, or in Climate
     *                             placement when a biome can still win here
     * @param solidSurfaceCeilingY the highest value {@code solidSurfaceY} can return; Climate placement uses it to
     *                             decide, without the estimate, that no biome can win (a higher value is safe)
     */
    public Column column(int worldX, int worldZ, int solidSurfaceEpoch, IntSupplier solidSurfaceY, int solidSurfaceCeilingY) {
        return new Column(this.climateSampler, worldX, worldZ, solidSurfaceEpoch, solidSurfaceY, solidSurfaceCeilingY,
                this.columnCache != null ? this.columnCache.get() : null);
    }

    private static final java.util.concurrent.atomic.AtomicInteger SOLID_SURFACE_EPOCHS = new java.util.concurrent.atomic.AtomicInteger();

    /**
     * A new token for a solid-surface estimator, unique in this JVM and never 0, to pass to {@link #column}. Take one
     * whenever the estimator is replaced.
     */
    public static int nextSolidSurfaceEpoch() {
        return SOLID_SURFACE_EPOCHS.incrementAndGet();
    }

    /** Climate part of a candidate's gate weight; 1 when it has no climate limits or there is no sampler. */
    private static double climateWeight(Gates gates, Column column) {
        if (!gates.climate() || !column.hasClimate()) return 1.0;
        double weight = 1.0;
        for (int p = 0; p < CLIMATE_PARAMETERS; p++) {
            if (!gates.climateSet()[p]) continue;
            weight = Math.min(weight, rangeWeight(column.climate(p), gates.climateMin()[p], gates.climateMax()[p], gates.blend()));
            if (weight <= 0.0) return 0.0;
        }
        return weight;
    }

    /** Soft membership of {@code value} in [min, max]; a limit at the unbounded default is open. */
    private static double rangeWeight(double value, float min, float max, float blend) {
        double weight = 1.0;
        if (min > UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MIN) weight = edgeWeight(value - min, blend);
        if (max < UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MAX) weight = Math.min(weight, edgeWeight(max - value, blend));
        return weight;
    }

    /** @param inside distance inside the limit (negative outside) */
    private static double edgeWeight(double inside, float blend) {
        if (blend <= 0.0f) return inside >= 0.0 ? 1.0 : 0.0;
        double weight = inside / blend + 0.5;
        return weight <= 0.0 ? 0.0 : (weight >= 1.0 ? 1.0 : weight);
    }

    private static double depthGateWeight(Gates gates, Column column, int worldY) {
        if (!gates.depth()) return 1.0;
        int depth = column.solidSurfaceY() - worldY;
        if (depth < gates.minDepth() || depth > gates.maxDepth()) return 0.0;
        double weight = 1.0;
        if (gates.minDepthSet()) weight = Math.min(weight, (depth - gates.minDepth()) / (double) DEPTH_TRANSITION);
        if (gates.maxDepthSet()) weight = Math.min(weight, (gates.maxDepth() - depth) / (double) DEPTH_TRANSITION);
        return weight;
    }

    /**
     * Same result as {@link #resolve(int, int, int, int, int)}, but asks for the surface height (a full
     * terrain noise column) only when the outcome depends on it. The depth fade and the climate weight only
     * lower coverage, so a sample below the full-coverage or climate-weighted threshold can never match and is
     * skipped before the estimate. This stays exact only while {@link #thresholdForCoverage} is non-increasing
     * in coverage and the depth weight stays within (0, 1]; keep the two overloads in step.
     *
     * @return BTE biome id of the underground biome at this position, or -1 for none.
     */
    public int resolve(int surfaceBiomeId, int worldX, int worldY, int worldZ, IntSupplier estimatedSurfaceY,
                       Column column) {
        if (this.climateTargets != null) return resolveClimate(surfaceBiomeId, worldY, column);
        Integer startOffset = this.startOffsetBySurfaceBiome.get(surfaceBiomeId);
        if (startOffset == null) return -1;

        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return -1;

        double depthWeight = Double.NaN;
        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.bteBiomeId());
            if (noise == null) continue;
            double n = noise.sample(worldX, worldY, worldZ, c.regionSize(), c.verticalScale());
            if (n < thresholdForCoverage(c.coverage() / 100.0)) continue;
            Gates gates = c.gates();
            double climateWeight = 1.0;
            if (gates != null) {
                climateWeight = climateWeight(gates, column);
                if (n < thresholdForCoverage((c.coverage() / 100.0) * climateWeight)) continue;
            }

            if (Double.isNaN(depthWeight)) {
                int undergroundStart = estimatedSurfaceY.getAsInt() - startOffset.intValue();
                if (worldY >= undergroundStart) return -1;
                depthWeight = (undergroundStart - worldY) / (double) DEPTH_TRANSITION;
                if (depthWeight > 1.0) depthWeight = 1.0;
            }
            double effectiveCoverage = (c.coverage() / 100.0) * depthWeight;
            if (gates != null) effectiveCoverage *= climateWeight * depthGateWeight(gates, column, worldY);
            float threshold = thresholdForCoverage(effectiveCoverage);
            if (n >= threshold) return c.bteBiomeId();
        }
        return -1;
    }

    /**
     * Tells whether every underground biome this position can resolve to, whatever the surface height, is
     * accepted by {@code accepted}, without computing the surface height; "no underground biome" is always
     * possible and is left to the caller. Relies on the same invariant as the lazy {@code resolve} overload. The
     * depth gate is not applied, which only keeps more candidates possible.
     */
    public boolean canOnlyResolveTo(int surfaceBiomeId, int worldX, int worldY, int worldZ, Column column,
                                    IntPredicate accepted) {
        if (this.climateTargets != null) return canOnlyResolveToClimate(surfaceBiomeId, worldY, column, accepted);
        if (this.startOffsetBySurfaceBiome.get(surfaceBiomeId) == null) return true;
        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return true;

        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            if (accepted.test(c.bteBiomeId())) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.bteBiomeId());
            if (noise == null) continue;
            double n = noise.sample(worldX, worldY, worldZ, c.regionSize(), c.verticalScale());
            if (n < thresholdForCoverage(c.coverage() / 100.0)) continue;
            Gates gates = c.gates();
            if (gates != null && n < thresholdForCoverage((c.coverage() / 100.0) * climateWeight(gates, column))) continue;
            return false;
        }
        return true;
    }

    /**
     * Cross-faded per-cave-type density multipliers at this position. Each candidate region
     * contributes by its membership weight (a fade band straddling its coverage threshold);
     * any remaining weight defaults to 1.0 (normal caves). When total region weight exceeds
     * 1.0 (overlapping regions) the region weights are renormalised so they sum to 1.0.
     *
     * @return length-{@link IUndergroundBiomeMap#CAVE_SCALE_COUNT} array; all 1.0 when no region applies.
     */
    public float[] resolveCaveScales(int surfaceBiomeId, int worldX, int worldY, int worldZ, int estimatedSurfaceY,
                                     Column column) {
        if (!this.hasCaveScaling) return ALL_ONES;
        if (this.climateTargets != null) return caveScalesOf(resolveClimate(surfaceBiomeId, worldY, column));

        Integer startOffset = this.startOffsetBySurfaceBiome.get(surfaceBiomeId);
        if (startOffset == null) return ALL_ONES;
        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return ALL_ONES;

        int undergroundStart = estimatedSurfaceY - startOffset.intValue();
        if (worldY >= undergroundStart) return ALL_ONES;

        double depthWeight = (undergroundStart - worldY) / (double) DEPTH_TRANSITION;
        if (depthWeight > 1.0) depthWeight = 1.0;

        int n = candidates.size();
        double[] weights = null;
        double total = 0.0;
        for (int i = 0; i < n; i++) {
            UndergroundCandidate c = candidates.get(i);
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.bteBiomeId());
            if (noise == null) continue;
            double sample = noise.sample(worldX, worldY, worldZ, c.regionSize(), c.verticalScale());
            Gates gates = c.gates();
            double effectiveCoverage = (c.coverage() / 100.0) * depthWeight;
            if (gates != null) {
                // Same weight as resolve(), so cave shaping follows the biome. Gates only raise the
                // threshold, so a sample a full blend band below the ungated one has no weight anyway.
                if (sample - thresholdForCoverage(c.coverage() / 100.0) + BLEND_BAND <= 0.0) continue;
                effectiveCoverage *= climateWeight(gates, column) * depthGateWeight(gates, column, worldY);
            }
            float threshold = thresholdForCoverage(effectiveCoverage);
            double margin = sample - threshold;             // >0 = core, ~0 = edge
            double w = (margin + BLEND_BAND) / BLEND_BAND;  // 1 at/above threshold, ramps to 0 a BLEND_BAND below
            if (w <= 0.0) continue;
            if (w > 1.0) w = 1.0;
            if (weights == null) weights = new double[n];
            weights[i] = w;
            total += w;
        }
        if (weights == null) return ALL_ONES;

        double scaleFactor;
        double normalWeight;
        if (total > 1.0) { scaleFactor = 1.0 / total; normalWeight = 0.0; }
        else { scaleFactor = 1.0; normalWeight = 1.0 - total; }

        float[] out = new float[] { 1f, 1f, 1f, 1f, 1f };
        for (int t = 0; t < IUndergroundBiomeMap.CAVE_SCALE_COUNT; t++) {
            double acc = normalWeight; // normal contributes a multiplier of 1.0
            for (int i = 0; i < n; i++) {
                double w = weights[i];
                if (w == 0.0) continue;
                acc += (w * scaleFactor) * candidates.get(i).caveScale()[t];
            }
            out[t] = (float) acc;
        }
        return out;
    }

    public boolean hasUndergroundBiomes() {
        return !this.candidatesBySurfaceBiome.isEmpty();
    }

    public boolean isClimatePlacement() {
        return this.climateTargets != null;
    }

    /**
     * Cave-type density multipliers of one resolved underground biome, for Climate placement, where a
     * position's cave shaping is exactly its biome's (no cross-fade: the biome changes at one quart boundary).
     *
     * @param bteBiomeId the result of {@code resolve}, -1 for none
     */
    public float[] caveScalesOf(int bteBiomeId) {
        if (!this.hasCaveScaling || bteBiomeId < 0 || this.climateTargets == null) return ALL_ONES;
        for (ClimateTarget target : this.climateTargets) {
            if (target.bteBiomeId() == bteBiomeId) return target.caveScale();
        }
        return ALL_ONES;
    }

    /** Vanilla's {@code Climate.quantizeCoord}: parameters are compared as longs, 1 = 0.0001. */
    private static long quantize(double value) {
        return (long) ((float) value * 10000.0F);
    }

    /** Quantized depth of a position {@code blocks} below the solid surface: vanilla's depth scale, 128 blocks = 1. */
    private static long depthTarget(int blocks) {
        return quantize(blocks / 128.0);
    }

    /**
     * Vanilla's {@code Climate.Parameter.distance}: 0 inside [min, max], else the distance to the nearer end,
     * with vanilla's one-unit offset above the maximum.
     */
    private static long parameterDistance(long min, long max, long target) {
        long above = target - max + 1L;
        long below = min - target;
        return above > 0L ? above : Math.max(below, 0L);
    }

    private static final long SURFACE_DEPTH = 0L;
    private static final long BOTTOM_DEPTH = quantize(1.0);

    /**
     * Depth part of the fitness of "no underground biome". Vanilla's overworld lists every surface biome
     * twice, at depth 0 and at depth 1, so outside cave boxes the nearest surface biome has depth fitness
     * {@code min(d², (1 - d)²)}; its climate part is {@link #noneClimateDistance}.
     */
    private static long noneFitness(long depth) {
        long top = parameterDistance(SURFACE_DEPTH, SURFACE_DEPTH, depth);
        long bottom = parameterDistance(BOTTOM_DEPTH, BOTTOM_DEPTH, depth);
        return Math.min(top * top, bottom * bottom);
    }

    /**
     * Quantized bounds of the climate range vanilla's overworld surface biomes tile: temperature, humidity,
     * erosion and weirdness -1..1, continentalness -1.2..1 (mushroom fields start below -1).
     */
    private static final long[] SURFACE_HULL_MIN = { quantize(-1.0), quantize(-1.0), quantize(-1.2), quantize(-1.0), quantize(-1.0) };
    private static final long[] SURFACE_HULL_MAX = { quantize(1.0), quantize(1.0), quantize(1.0), quantize(1.0), quantize(1.0) };

    /**
     * Climate part of the fitness of "no underground biome": the squared distance to that surface hull. The
     * surface biome boxes tile the hull, so this is the distance to the nearest of them; it is 0 inside the hull.
     */
    private static long noneClimateDistance(long[] point) {
        long sum = 0L;
        for (int p = 0; p < CLIMATE_PARAMETERS; p++) {
            long d = parameterDistance(SURFACE_HULL_MIN[p], SURFACE_HULL_MAX[p], point[p]);
            sum += d * d;
        }
        return sum;
    }

    /**
     * Depth table length for {@link ClimateTarget#winBound}: depths in blocks from 0 to this minus 1. Deeper
     * positions (taller worlds) are treated as able to hold any biome, which stays exact.
     */
    private static final int WIN_BOUND_DEPTHS = 4096;

    private static ClimateTarget climateTarget(UndergroundBiomeInfo ub, UndergroundBiomeSettings ubs) {
        float[] climateMin = ubs.getClimateMin();
        float[] climateMax = ubs.getClimateMax();
        long[] min = new long[CLIMATE_PARAMETERS];
        long[] max = new long[CLIMATE_PARAMETERS];
        for (int p = 0; p < CLIMATE_PARAMETERS; p++) {
            min[p] = quantize(climateMin[p]);
            max[p] = quantize(climateMax[p]);
        }
        long minDepth = depthTarget(ubs.getMinSurfaceDepth());
        long maxDepth = depthTarget(ubs.getMaxSurfaceDepth());
        // winBound[D] = max over depths 0..D blocks of none(d) - depthDistance(d)²: the biome can beat "none"
        // somewhere in that range only if its climate distance is below this.
        long[] winBound = new long[WIN_BOUND_DEPTHS];
        long best = Long.MIN_VALUE;
        for (int blocks = 0; blocks < WIN_BOUND_DEPTHS; blocks++) {
            long depth = depthTarget(blocks);
            long dd = parameterDistance(minDepth, maxDepth, depth);
            best = Math.max(best, noneFitness(depth) - dd * dd);
            winBound[blocks] = best;
        }
        return new ClimateTarget(ub.bteBiomeId(), ub.minY(), ub.maxY(), min, max, minDepth, maxDepth,
                ubs.getSurfaceDepthReference() == SurfaceDepthReference.Vanilla, winBound, ub.caveScale());
    }

    /**
     * Largest climate distance, beyond that of "none", with which {@code target} can still win at {@code worldY}
     * for some solid surface this column can have. At and above the surface (depth 0 or negative) {@link #resolveClimate}
     * places no biome, so only positive depths count: above the ceiling none can win, and the table entry for the
     * deepest possible depth, which also covers depth 0, bounds the rest.
     */
    private static long winBound(ClimateTarget target, int worldY, Column column) {
        long deepest = (long) column.solidSurfaceCeilingY - worldY;
        if (deepest < 0L) return Long.MIN_VALUE;
        if (deepest >= WIN_BOUND_DEPTHS) return Long.MAX_VALUE;
        return target.winBound()[(int) deepest];
    }

    /**
     * Whether {@code target} (index {@code i}) can beat "none" at {@code worldY} for some solid surface this column
     * can have. A target on vanilla's depth needs no surface for that: its depth is known, and the solid surface
     * only removes positions.
     */
    private static boolean canWin(ClimateTarget target, int i, long[] climate, int worldY, Column column) {
        long noneClimate = climate[climate.length - 1];
        if (!target.vanillaDepth()) return climate[i] - noneClimate < winBound(target, worldY, column);
        if (column.solidSurfaceCeilingY <= worldY) return false;
        return margin(target, climate[i], noneClimate, vanillaDepth(worldY, column)) < 0L;
    }

    /** Whether target {@code a} is nearer than target {@code b} at vanilla's depth; ties go to the lower priority. */
    private static boolean beatsAtVanillaDepth(ClimateTarget[] targets, long[] climate, int a, int b, long vanillaDepth) {
        long da = parameterDistance(targets[a].minDepth(), targets[a].maxDepth(), vanillaDepth);
        long db = parameterDistance(targets[b].minDepth(), targets[b].maxDepth(), vanillaDepth);
        long fa = climate[a] + da * da;
        long fb = climate[b] + db * db;
        return fa < fb || (fa == fb && a < b);
    }

    /** Fitness of {@code target} minus that of "none" at the same depth; negative when the target beats "none". */
    private static long margin(ClimateTarget target, long climateDistance, long noneClimate, long depth) {
        long dd = parameterDistance(target.minDepth(), target.maxDepth(), depth);
        return climateDistance + dd * dd - (noneFitness(depth) + noneClimate);
    }

    /** Vanilla's quantized depth parameter at this position ({@link IClimateSampler#depth}). */
    private static long vanillaDepth(int worldY, Column column) {
        return quantize(IClimateSampler.depthGradient(worldY) + column.offset());
    }

    /**
     * Climate placement, as vanilla's {@code Climate.ParameterList} picks a biome: the fitness of a target is the
     * sum of squared parameter distances to its box (temperature, humidity, continentalness, erosion, weirdness,
     * depth; no offset term, vanilla's cave biomes use offset 0), and the smallest fitness wins. The competitor
     * "none" ({@link #noneFitness} plus {@link #noneClimateDistance}) wins ties; between targets, the lower {@code UndergroundPriority} wins ties
     * (vanilla's R-tree has no fixed tie order). A target beats "none" at its own depth (solid surface or vanilla's,
     * {@link SurfaceDepthReference}). When targets on both depths beat "none", the best of each is compared at
     * vanilla's depth, as vanilla would compare them, so neither takes the other's place where vanilla keeps it.
     * A winner that fails the surface conditions of this column's surface biome or its {@code UndergroundMinY/MaxY}
     * band gives "none": it is not dropped from the competition, so its neighbours do not grow into its place.
     *
     * <p>The solid-surface estimate is asked for only when some admitted target's climate distance is below its
     * {@link #winBound}; otherwise no target can win at any depth this column can have.</p>
     */
    private int resolveClimate(int surfaceBiomeId, int worldY, Column column) {
        boolean[] admitted = this.admittedBySurfaceBiome.get(surfaceBiomeId);
        if (admitted == null) return -1;
        ClimateTarget[] targets = this.climateTargets;
        long[] climate = column.climateDistances(targets);
        long noneClimate = climate[targets.length];
        boolean possible = false;
        for (int i = 0; i < targets.length && !possible; i++) {
            // A target that is not admitted here or out of its Y band can only make the result "none".
            ClimateTarget target = targets[i];
            possible = admitted[i] && worldY >= target.minY() && worldY <= target.maxY()
                    && canWin(target, i, climate, worldY, column);
        }
        if (!possible) return -1;

        // At and above the solid surface (one above the top solid block, so depth 0 is already air) no
        // underground biome is placed, whatever the climate: there a target whose depth box starts at 0 costs
        // as much depth as "none", and "none" pays its own climate distance, so a target with an open climate
        // side could otherwise win through the whole air column.
        int solidSurfaceY = column.solidSurfaceY();
        if (solidSurfaceY <= worldY) return -1;
        long surfaceDepth = depthTarget(solidSurfaceY - worldY);
        long best = noneFitness(surfaceDepth) + noneClimate;
        int winner = -1;
        int vanillaWinner = -1;
        long vanillaBest = 0L;
        long vanillaDepth = Long.MIN_VALUE;
        for (int i = 0; i < targets.length; i++) {
            ClimateTarget target = targets[i];
            if (target.vanillaDepth()) {
                if (vanillaDepth == Long.MIN_VALUE) vanillaDepth = vanillaDepth(worldY, column);
                long margin = margin(target, climate[i], noneClimate, vanillaDepth);
                if (margin < vanillaBest) {
                    vanillaBest = margin;
                    vanillaWinner = i;
                }
                continue;
            }
            long fitness = climate[i];
            if (fitness >= best) continue;
            long dd = parameterDistance(target.minDepth(), target.maxDepth(), surfaceDepth);
            fitness += dd * dd;
            if (fitness < best) {
                best = fitness;
                winner = i;
            }
        }
        if (vanillaWinner >= 0 && (winner < 0 || beatsAtVanillaDepth(targets, climate, vanillaWinner, winner, vanillaDepth))) {
            winner = vanillaWinner;
        }
        if (winner < 0 || !admitted[winner]) return -1;
        ClimateTarget target = targets[winner];
        if (worldY < target.minY() || worldY > target.maxY()) return -1;
        return target.bteBiomeId();
    }

    /** {@link #canOnlyResolveTo} for Climate placement: only admitted targets within their bound can result. */
    private boolean canOnlyResolveToClimate(int surfaceBiomeId, int worldY, Column column, IntPredicate accepted) {
        boolean[] admitted = this.admittedBySurfaceBiome.get(surfaceBiomeId);
        if (admitted == null) return true;
        ClimateTarget[] targets = this.climateTargets;
        long[] climate = null;
        for (int i = 0; i < targets.length; i++) {
            ClimateTarget target = targets[i];
            if (!admitted[i] || worldY < target.minY() || worldY > target.maxY()) continue;
            if (accepted.test(target.bteBiomeId())) continue;
            if (climate == null) climate = column.climateDistances(targets);
            if (canWin(target, i, climate, worldY, column)) return false;
        }
        return true;
    }

    private record UndergroundBiomeInfo(
            int bteBiomeId, String biomeName,
            int minY, int maxY, int priority,
            float coverage, int regionSize, float verticalScale,
            float minTemp, float maxTemp, float minWet, float maxWet,
            boolean requireColdSurface,
            float[] caveScale, Gates gates) {}
}
