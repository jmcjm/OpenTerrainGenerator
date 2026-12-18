package com.pg85.otg.gen.biome;

import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.config.settings.biome.UndergroundBiomeSettings;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IClimateSampler;
import com.pg85.otg.interfaces.IUndergroundBiomeMap;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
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
 * {@link #canOnlyResolveTo} exact. The gate inputs of one column (climate values, solid surface height)
 * come from a {@link Column}, computed at most once per column and only for candidates whose gates
 * need them, after their region noise has passed.</p>
 *
 * <p>Thread-safe: all state immutable after construction ({@link Column} instances are per lookup).</p>
 */
public class UndergroundBiomeResolver {

    /** Blocks over which the underground zone fades in below the surface threshold. */
    private static final int DEPTH_TRANSITION = 16;

    /** Number of probe samples used to build the empirical noise-value distribution. */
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
            int otgBiomeId, int minY, int maxY, int priority,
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
            boolean temperature, float minTemperature, float maxTemperature,
            boolean humidity, float minHumidity, float maxHumidity, float blend,
            boolean depth, boolean minDepthSet, int minDepth, boolean maxDepthSet, int maxDepth) {

        static Gates of(UndergroundBiomeSettings ubs) {
            boolean temperature = ubs.getMinClimateTemperature() > UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MIN
                    || ubs.getMaxClimateTemperature() < UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MAX;
            boolean humidity = ubs.getMinClimateHumidity() > UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MIN
                    || ubs.getMaxClimateHumidity() < UndergroundBiomeSettings.CLIMATE_UNBOUNDED_MAX;
            boolean depth = ubs.hasSurfaceDepthGate();
            if (!temperature && !humidity && !depth) return null;
            int minDepthDefault = UndergroundBiomeSettings.MIN_SURFACE_DEPTH.getDefaultValue();
            int maxDepthDefault = UndergroundBiomeSettings.MAX_SURFACE_DEPTH.getDefaultValue();
            return new Gates(
                    temperature, ubs.getMinClimateTemperature(), ubs.getMaxClimateTemperature(),
                    humidity, ubs.getMinClimateHumidity(), ubs.getMaxClimateHumidity(), ubs.getClimateBlend(),
                    depth, ubs.getMinSurfaceDepth() > minDepthDefault, ubs.getMinSurfaceDepth(),
                    ubs.getMaxSurfaceDepth() < maxDepthDefault, ubs.getMaxSurfaceDepth());
        }

        boolean climate() {
            return this.temperature || this.humidity;
        }
    }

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
        private double temperature = Double.NaN;
        private double humidity = Double.NaN;
        private int solidSurface;
        private boolean solidSurfaceKnown;

        private Column(IClimateSampler climate, int worldX, int worldZ, IntSupplier solidSurfaceY) {
            this.climate = climate;
            this.worldX = worldX;
            this.worldZ = worldZ;
            this.solidSurfaceY = solidSurfaceY;
        }

        double temperature() {
            if (Double.isNaN(this.temperature)) this.temperature = this.climate.temperature(this.worldX, this.worldZ);
            return this.temperature;
        }

        double humidity() {
            if (Double.isNaN(this.humidity)) this.humidity = this.climate.humidity(this.worldX, this.worldZ);
            return this.humidity;
        }

        int solidSurfaceY() {
            if (!this.solidSurfaceKnown) {
                this.solidSurface = this.solidSurfaceY.getAsInt();
                this.solidSurfaceKnown = true;
            }
            return this.solidSurface;
        }

        boolean hasClimate() {
            return this.climate != null;
        }
    }

    /** Null when no sampler was supplied: climate gates are then ignored (logged at construction). */
    private final IClimateSampler climateSampler;

    private final Int2ObjectOpenHashMap<List<UndergroundCandidate>> candidatesBySurfaceBiome;
    private final Int2ObjectOpenHashMap<Integer> startOffsetBySurfaceBiome;
    private final Int2ObjectOpenHashMap<UndergroundRegionNoise> noiseByBiomeId;

    /** Sorted empirical samples of the noise value distribution; maps coverage -> threshold. */
    private final float[] coverageQuantiles;

    /** True if any underground biome defines a non-1.0 cave scale; when false, cave-scale resolution is skipped entirely. */
    private final boolean hasCaveScaling;

    /**
     * @param climateSampler the climate noise for the climate gates, seeded from the same world seed; may be
     *                       null when no candidate needs it (a preset with climate limits then logs a warning
     *                       and places those biomes without the climate gates)
     */
    public UndergroundBiomeResolver(IBiome[] biomesById, long worldSeed, IClimateSampler climateSampler) {
        this.climateSampler = climateSampler;
        this.candidatesBySurfaceBiome = new Int2ObjectOpenHashMap<>();
        this.startOffsetBySurfaceBiome = new Int2ObjectOpenHashMap<>();
        this.noiseByBiomeId = new Int2ObjectOpenHashMap<>();

        // Collect underground biomes + build one noise field each.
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

        if (climateSampler == null) {
            for (UndergroundBiomeInfo ub : undergroundBiomes) {
                if (ub.gates() != null && ub.gates().climate()) {
                    OTGLog.warn(LogCategory.BIOME_REGISTRY,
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

            if (surfaceUbs != null && surfaceUbs.isUndergroundBiome()) continue; // ug biomes aren't surfaces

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
                // Optional soft coupling to the surface biome (defaults = no coupling).
                if (surfaceTemp < ub.minTemp || surfaceTemp > ub.maxTemp) continue;
                if (surfaceWet < ub.minWet || surfaceWet > ub.maxWet) continue;
                if (ub.requireColdSurface && !coldSurface) continue;
                if (hasAllowedFilter && !allowed.contains(ub.biomeName)) continue;
                if (hasDisallowedFilter && disallowed.contains(ub.biomeName)) continue;
                candidates.add(new UndergroundCandidate(
                        ub.otgBiomeId, ub.minY, ub.maxY, ub.priority,
                        ub.coverage, ub.regionSize, ub.verticalScale, ub.caveScale(), ub.gates()));
            }
            candidates.sort(Comparator.comparingInt(UndergroundCandidate::priority));
            if (!candidates.isEmpty()) {
                this.candidatesBySurfaceBiome.put(surfaceId, List.copyOf(candidates));
            }
        }

        OTGLog.info(LogCategory.BIOME_REGISTRY,
                "Underground biome resolver initialized: %d underground biomes, %d surface biomes have candidates",
                undergroundBiomes.size(), candidatesBySurfaceBiome.size());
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
     * Maps a desired coverage fraction [0,1] to the noise threshold that yields approximately
     * that fraction of volume, using the empirical distribution. coverageFraction=1 fills all,
     * 0 fills none.
     */
    // Must stay non-increasing in coverageFraction: the lazy resolve overload and canOnlyResolveTo
    // depend on it to stay exact.
    private float thresholdForCoverage(double coverageFraction) {
        double q = 1.0 - coverageFraction; // we want P(n >= threshold) == coverageFraction
        if (q <= 0.0) return Float.NEGATIVE_INFINITY; // fill everything
        if (q >= 1.0) return Float.POSITIVE_INFINITY; // fill nothing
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
     * @return OTG biome id of the underground biome at this position, or -1 for none.
     */
    public int resolve(int surfaceBiomeId, int worldX, int worldY, int worldZ, int estimatedSurfaceY, Column column) {
        Integer startOffset = this.startOffsetBySurfaceBiome.get(surfaceBiomeId);
        if (startOffset == null) return -1;

        // Cheap early exit before any arithmetic for surfaces with no candidates.
        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return -1;

        int undergroundStart = estimatedSurfaceY - startOffset.intValue();
        if (worldY >= undergroundStart) return -1;

        // Smooth fade-in: 0 at the threshold, ramping to 1 over DEPTH_TRANSITION blocks below.
        double depthWeight = (undergroundStart - worldY) / (double) DEPTH_TRANSITION;
        if (depthWeight > 1.0) depthWeight = 1.0;

        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.otgBiomeId());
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
            if (n >= threshold) return c.otgBiomeId();
        }
        return -1;
    }

    /**
     * Gate inputs for the quart-aligned column at {@code worldX, worldZ}. Pass the same column to every
     * lookup of that column; the climate values and the solid surface are computed at most once, and only
     * if a candidate's gates need them.
     *
     * @param solidSurfaceY the solid-surface height of this column (terrain without water), asked for only by
     *                      candidates with MinSurfaceDepth or MaxSurfaceDepth set
     */
    public Column column(int worldX, int worldZ, IntSupplier solidSurfaceY) {
        return new Column(this.climateSampler, worldX, worldZ, solidSurfaceY);
    }

    /** Climate part of a candidate's gate weight; 1 when it has no climate limits or there is no sampler. */
    private static double climateWeight(Gates gates, Column column) {
        if (!gates.climate() || !column.hasClimate()) return 1.0;
        double weight = 1.0;
        if (gates.temperature()) {
            weight = rangeWeight(column.temperature(), gates.minTemperature(), gates.maxTemperature(), gates.blend());
            if (weight <= 0.0) return 0.0;
        }
        if (gates.humidity()) {
            weight = Math.min(weight, rangeWeight(column.humidity(), gates.minHumidity(), gates.maxHumidity(), gates.blend()));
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

    /** Depth part of a candidate's gate weight; asks the column for its solid surface only when needed. */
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
     * Same result as {@link #resolve(int, int, int, int, int)}, but asks for the surface height only when
     * the outcome depends on it. The surface estimate is a full terrain noise column, while the region
     * noise is cheap, so the region noise is tested first: the depth fade only scales coverage down, which
     * can only raise a region's threshold, so a sample below the full-coverage threshold can never match.
     * Biome lookups that sample many columns once each (structure placement, /locate) rarely pay for the
     * surface estimate this way.
     *
     * <p>This is an exact rewrite of the eager overload, not an approximation. It stays exact only while
     * {@link #thresholdForCoverage} is non-increasing in coverage and the depth weight stays within
     * (0, 1], so that skipping a sample below the full-coverage threshold never skips a winner. Keep the
     * two overloads in step when either changes. The climate weight needs no surface height, so a sample
     * below the climate-weighted threshold is skipped before the estimate as well.</p>
     *
     * @return OTG biome id of the underground biome at this position, or -1 for none.
     */
    public int resolve(int surfaceBiomeId, int worldX, int worldY, int worldZ, IntSupplier estimatedSurfaceY,
                       Column column) {
        Integer startOffset = this.startOffsetBySurfaceBiome.get(surfaceBiomeId);
        if (startOffset == null) return -1;

        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return -1;

        double depthWeight = Double.NaN;
        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.otgBiomeId());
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
            if (n >= threshold) return c.otgBiomeId();
        }
        return -1;
    }

    /**
     * Tells whether every underground biome this position can resolve to, whatever the surface height, is
     * accepted by {@code accepted}, without computing the surface height. Only a region whose noise reaches
     * its full-coverage threshold can win (see {@link #resolve(int, int, int, int, IntSupplier)}); "no
     * underground biome" is always possible and is left to the caller. Relies on the same invariant as the
     * lazy {@code resolve} overload and has to change with it. The climate weight is applied (it needs no
     * surface height); the depth gate is not, which only keeps more candidates possible.
     */
    public boolean canOnlyResolveTo(int surfaceBiomeId, int worldX, int worldY, int worldZ, Column column,
                                    IntPredicate accepted) {
        if (this.startOffsetBySurfaceBiome.get(surfaceBiomeId) == null) return true;
        List<UndergroundCandidate> candidates = this.candidatesBySurfaceBiome.get(surfaceBiomeId);
        if (candidates == null) return true;

        for (UndergroundCandidate c : candidates) {
            if (worldY < c.minY() || worldY > c.maxY()) continue;
            if (c.coverage() <= 0.0f) continue;
            if (accepted.test(c.otgBiomeId())) continue;
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.otgBiomeId());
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
            UndergroundRegionNoise noise = this.noiseByBiomeId.get(c.otgBiomeId());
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

    private record UndergroundBiomeInfo(
            int otgBiomeId, String biomeName,
            int minY, int maxY, int priority,
            float coverage, int regionSize, float verticalScale,
            float minTemp, float maxTemp, float minWet, float maxWet,
            boolean requireColdSurface,
            float[] caveScale, Gates gates) {}
}
