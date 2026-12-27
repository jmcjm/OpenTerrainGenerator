package io.github.jmcjm.bte.config.settings.preset;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settingtype.BitCountSetting;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.gen.noise.ContinentalCurve;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class TerrainSettings extends ConfigSection {
    private final double fractureHorizontal;
    private final double fractureVertical;
    private final int worldHeightCap;
    private final int worldHeightScale;
    private final boolean betterSnowFall;
    private final int waterLevelMax;
    private final int waterLevelMin;
    private final int carverLavaBlockHeight;
    private final ContinentalCurve continentalCurve;
    private final double continentalScale;
    private final double continentalBias;
    private final double baseHeightFraction;
    private final double biomeHeightWeight;
    private final double continentalHeightWeight;
    private final double falloffSteepness;
    private final double noiseAmplitude;
    private final double roughnessMaskScale;
    private final double roughnessMaskFloor;
    private final double roughnessMaskCoverage;
    private final double roughnessMaskTransition;

    public static final Setting<Boolean> BETTER_SNOW_FALL = Settings.booleanSetting(
            "BetterSnowFall", false,
            t -> ((TerrainSettings) t).isBetterSnowFall(),
            "When set to false, 1 layer of snow falls on the highest block only.",
            "When set to true, the number of layers (1-8) is dependent on biome temperature.",
            "Higher altitudes have lower temperatures, so snow becomes deeper higher up.",
            "Also causes snow to fall through leaves, leaves can carry 3 layers while the rest falls through."
    );
    public static final Setting<Integer> WORLD_HEIGHT_SCALE_BITS = new BitCountSetting(
            "WorldHeightScaleBits", 7, 5, 8,
            t -> Integer.numberOfTrailingZeros(((TerrainSettings) t).getWorldHeightScale()),
            "The height scale of the terrain: the column height formula spans 2^value / 8 + 1 noise cells of 8 blocks,",
            "counted from Y 0 as in OTG. Increasing this by one doubles the height above Y 0, subtracting one halves it.",
            "Values must be between 5 and 8, as in OTG 1.12; 8 is the scale of a 256-block 1.12 world."
    );
    public static final Setting<Integer> WORLD_HEIGHT_CAP_BITS = new BitCountSetting(
            "WorldHeightCapBits", 8, 5, 8,
            t -> Integer.numberOfTrailingZeros(((TerrainSettings) t).getWorldHeightCap()),
            "Kept for OTG 1.12 configs; the generator does not use it. Values must be between 5 and 8."
    );
    public static final Setting<Integer> WATER_LEVEL_MAX = Settings.intSetting(
            "WaterLevelMax", 63, Constants.WORLD_START_MIN_Y, Constants.WORLD_END_MAX_Y,
            t -> ((TerrainSettings) t).getWaterLevelMax(),
            "Set water level. Every empty block under this level down to min will be fill water or another block from WaterBlock."
    );
    public static final Setting<Integer> WATER_LEVEL_MIN = Settings.intSetting(
            "WaterLevelMin", 0, Constants.WORLD_START_MIN_Y, Constants.WORLD_END_MAX_Y,
            t -> ((TerrainSettings) t).getWaterLevelMin(),
            "Set water level. Every empty block over this level up to max will be fill water or another block from WaterBlock."
    );
    public static final Setting<Integer> CARVER_LAVA_BLOCK_HEIGHT = Settings.intSetting(
            "CarverLavaBlockHeight", 10, Constants.WORLD_START_MIN_Y, Constants.WORLD_END_MAX_Y,
            t -> ((TerrainSettings) t).getCarverLavaBlockHeight(),
            "All air blocks are replaced to CarverLavaBlock from world bottom up to CarverLavaBlockHeight.",
            "For example, vanilla replaces air in caves with lava up to Y10.",
            "Defaults to: 10"
    );
    public static final Setting<Double> FRACTURE_HORIZONTAL = Settings.doubleSetting(
            "FractureHorizontal", 0, -500, 500,
            t -> ((TerrainSettings) t).getFractureHorizontal(),
            "Can increase (values greater than 0) or decrease (values less than 0) how much the landscape is fractured horizontally.",
            "Values less than 0 will 'relax' the terrain, leading to more gradual and smoother height transitions."
    );
    public static final Setting<Double> FRACTURE_VERTICAL = Settings.doubleSetting(
            "FractureVertical", 0, -500, 500,
            t -> ((TerrainSettings) t).getFractureVertical(),
            "Can increase (values greater than 0) or decrease (values less than 0) how much the landscape is fractured vertically.",
            "Values above 0 will lead to large cliffs/overhangs, floating islands, and/or a cavern world depending on other settings.",
            "Values less than 0 will make terrain volatility more 'spiky' but lessen the likelihood of overhangs and floating terrain."
    );
    public static final Setting<ContinentalCurve> CONTINENTAL_CURVE = Settings.enumSetting(
            "ContinentalCurve", ContinentalCurve.Linear,
            t -> ((TerrainSettings) t).getContinentalCurve(),
            "Shape of the continental height curve. Possible values: Linear, Legacy.",
            "Linear (default): the depth noise is shifted by ContinentalBias, clamped and multiplied by the biome's",
            "PeakFactor/ValleyFactor. The surface follows a gentle large-scale slope almost everywhere.",
            "Legacy: the OTG 1.12 curve. It is flat over large areas (wide plateaus) and moves the surface mostly",
            "downwards, which keeps flat biomes flat. Use it for presets ported from 1.12. ContinentalBias has no",
            "effect with Legacy; ContinentalScale and ContinentalHeightWeight still apply (0.2 and 0.25 match 1.12).",
            "Changing this on an existing world makes seams between old and new chunks."
    );
    public static final Setting<Double> CONTINENTAL_SCALE = Settings.doubleSetting(
            "ContinentalScale", 0.2, 0.0, 10.0,
            t -> ((TerrainSettings) t).getContinentalScale(),
            "Overall amplitude of continental height variation.",
            "Controls how much the large-scale terrain undulates vertically.",
            "0 = no continental variation (flat baseline), 0.2 = default, higher = more dramatic."
    );
    public static final Setting<Double> CONTINENTAL_BIAS = Settings.doubleSetting(
            "ContinentalBias", -0.05, -1.0, 1.0,
            t -> ((TerrainSettings) t).getContinentalBias(),
            "Shifts the balance between valleys and peaks in continental noise.",
            "Positive values = more peaks than valleys. Negative = more valleys than peaks.",
            "Measured splits: -0.05 = ~55% valleys, -0.15 = ~65% valleys, -0.30 = ~77% valleys."
    );
    public static final Setting<Double> BASE_HEIGHT_FRACTION = Settings.doubleSetting(
            "BaseHeightFraction", 0.46875, 0.0, 1.0,
            t -> ((TerrainSettings) t).getBaseHeightFraction(),
            "Column centre at BiomeHeight 0, as a fraction of the height scale (WorldHeightScaleBits),",
            "counted from block 0 as in OTG: the centre sits 8 * (2^bits / 8 + 1) * value blocks above Y 0.",
            "The default 0.46875 puts it at Y 123.75 with 8 bits and at Y 63.75 with 7 bits."
    );
    public static final Setting<Double> BIOME_HEIGHT_WEIGHT = Settings.doubleSetting(
            "BiomeHeightWeight", 0.125, 0.0, 1.0,
            t -> ((TerrainSettings) t).getBiomeHeightWeight(),
            "How much biome height config shifts the terrain surface.",
            "0 = all biomes at same baseline, 0.125 = default.",
            "Higher values create more dramatic height differences between biomes."
    );
    public static final Setting<Double> CONTINENTAL_HEIGHT_WEIGHT = Settings.doubleSetting(
            "ContinentalHeightWeight", 0.25, 0.0, 1.0,
            t -> ((TerrainSettings) t).getContinentalHeightWeight(),
            "How much continental noise shifts the terrain surface.",
            "0 = continental noise has no effect on surface position, 0.25 = default.",
            "Higher values create larger-scale terrain undulation."
    );
    public static final Setting<Double> FALLOFF_STEEPNESS = Settings.doubleSetting(
            "FalloffSteepness", 6.0, 0.1, 100.0,
            t -> ((TerrainSettings) t).getFalloffSteepness(),
            "Controls how sharply terrain transitions from solid to air.",
            "Higher values = thinner transition zone = sharper terrain edges.",
            "Lower values = thicker transition zone = smoother, more blobby terrain.",
            "Default 6.0 produces ~80 block transition at default biome volatility (0.3)."
    );
    public static final Setting<Double> NOISE_AMPLITUDE = Settings.doubleSetting(
            "NoiseAmplitude", 1.0, 0.0, 1000.0,
            t -> ((TerrainSettings) t).getNoiseAmplitude(),
            "Global multiplier for terrain noise contribution.",
            "Scales the effect of Volatility1/Volatility2 from all biomes uniformly.",
            "1.0 = noise at face value, higher = more chaotic terrain, 0 = falloff-only terrain."
    );
    public static final Setting<Double> ROUGHNESS_MASK_SCALE = Settings.doubleSetting(
            "RoughnessMaskScale", 1024.0, 64.0, 16384.0,
            t -> ((TerrainSettings) t).getRoughnessMaskScale(),
            "Typical width in blocks of the smooth and rough zones made by the roughness mask.",
            "1024 = zones roughly 1 km across; vanilla's rough and smooth areas are about 1-3 km across.",
            "Does nothing while RoughnessMaskFloor is 1.0."
    );
    public static final Setting<Double> ROUGHNESS_MASK_FLOOR = Settings.doubleSetting(
            "RoughnessMaskFloor", 1.0, 0.0, 1.0,
            t -> ((TerrainSettings) t).getRoughnessMaskFloor(),
            "How rough the smooth zones of the roughness mask are, as a multiplier on terrain roughness.",
            "Below 1.0, a large-scale mask splits the land into smooth zones (gentle, rolling ground) and rough",
            "zones (full hills and crests): 0.5 = smooth zones have half the height variation, 0 = nearly flat.",
            "Only the amplitude of the terrain noise and of biome Jaggedness is scaled, never its frequency or",
            "BiomeHeight. Smooth zones also sit somewhat lower than before, because the noise and Jaggedness",
            "lift land more than they lower it. 1.0 = mask off (default, no extra cost)."
    );
    public static final Setting<Double> ROUGHNESS_MASK_COVERAGE = Settings.doubleSetting(
            "RoughnessMaskCoverage", 0.35, 0.0, 1.0,
            t -> ((TerrainSettings) t).getRoughnessMaskCoverage(),
            "Roughly the share of the world that is rough when the roughness mask is on.",
            "0.35 = about a third of the land keeps full roughness, the rest is smooth.",
            "Does nothing while RoughnessMaskFloor is 1.0."
    );
    public static final Setting<Double> ROUGHNESS_MASK_TRANSITION = Settings.doubleSetting(
            "RoughnessMaskTransition", 0.3, 0.01, 1.0,
            t -> ((TerrainSettings) t).getRoughnessMaskTransition(),
            "Share of the world taken by the soft border between smooth and rough zones of the roughness mask.",
            "Small values give sharp borders between flat and rugged land, large values a slow fade.",
            "Does nothing while RoughnessMaskFloor is 1.0."
    );

    /**
     * The fracture value the generator uses for a raw {@code FractureHorizontal}/{@code FractureVertical}
     * config value. Configs older than version 2 store it offset by one (0 means 1.0); negative values
     * mean the reciprocal.
     */
    public static double effectiveFracture(double raw, int configVersion) {
        if (configVersion < 2) {
            return raw < 0.0D ? 1.0D / (Math.abs(raw) + 1.0D) : raw + 1.0D;
        }
        return raw < 0.0D ? 1.0D / Math.abs(raw) : raw;
    }

    /** Upstream 1.20.1 presets carry the scale itself as {@code WorldHeightScale}; it counts when the Bits key is absent. */
    private static int readWorldHeightScaleBits(SettingsMap reader) {
        if (!reader.hasSetting(WORLD_HEIGHT_SCALE_BITS)) {
            // Not a static field: ConfigSection collects those, and the writer must not write this key back.
            Setting<Integer> upstreamScale = Settings.intSetting("WorldHeightScale", 128, 16, 2032);
            if (reader.hasSetting(upstreamScale)) {
                return worldHeightScaleBits(reader.getSetting(upstreamScale));
            }
        }
        return reader.getSetting(WORLD_HEIGHT_SCALE_BITS);
    }

    /** Upstream's WorldHeightScale as a bit count: rounded down to a power of two and clamped to 5..8. */
    public static int worldHeightScaleBits(int worldHeightScale) {
        int bits = 31 - Integer.numberOfLeadingZeros(Math.max(1, worldHeightScale));
        return Math.max(5, Math.min(8, bits));
    }

    public static TerrainSettings getTerrainSettings(SettingsMap reader) {
        var builder = builder();

        int configVersion = reader.getVersion();
        builder.fractureHorizontal(effectiveFracture(reader.getSetting(FRACTURE_HORIZONTAL), configVersion));
        builder.fractureVertical(effectiveFracture(reader.getSetting(FRACTURE_VERTICAL), configVersion));
        builder.worldHeightCap(1 << reader.getSetting(WORLD_HEIGHT_CAP_BITS));
        builder.worldHeightScale(1 << readWorldHeightScaleBits(reader));
        builder.betterSnowFall(reader.getSetting(BETTER_SNOW_FALL));
        builder.waterLevelMax(reader.getSetting(WATER_LEVEL_MAX));
        builder.waterLevelMin(reader.getSetting(WATER_LEVEL_MIN));
        builder.carverLavaBlockHeight(reader.getSetting(CARVER_LAVA_BLOCK_HEIGHT));
        builder.continentalCurve(reader.getSetting(CONTINENTAL_CURVE));
        builder.continentalScale(reader.getSetting(CONTINENTAL_SCALE));
        builder.continentalBias(reader.getSetting(CONTINENTAL_BIAS));
        builder.baseHeightFraction(reader.getSetting(BASE_HEIGHT_FRACTION));
        builder.biomeHeightWeight(reader.getSetting(BIOME_HEIGHT_WEIGHT));
        builder.continentalHeightWeight(reader.getSetting(CONTINENTAL_HEIGHT_WEIGHT));
        builder.falloffSteepness(reader.getSetting(FALLOFF_STEEPNESS));
        builder.noiseAmplitude(reader.getSetting(NOISE_AMPLITUDE));
        builder.roughnessMaskScale(reader.getSetting(ROUGHNESS_MASK_SCALE));
        builder.roughnessMaskFloor(reader.getSetting(ROUGHNESS_MASK_FLOOR));
        builder.roughnessMaskCoverage(reader.getSetting(ROUGHNESS_MASK_COVERAGE));
        builder.roughnessMaskTransition(reader.getSetting(ROUGHNESS_MASK_TRANSITION));

        return builder.fixSettings().build();
    }

    @Override
    public String getSectionName() {
        return "Terrain Settings";
    }

    public static class TerrainSettingsBuilder {
        public TerrainSettingsBuilder fixSettings() {
            checkWaterLevelMax();
            checkFractionHorizontal();
            checkFractionVertical();
            return this;
        }
        private void checkWaterLevelMax() {
            waterLevelMax = Math.max(waterLevelMax, waterLevelMin);
        }
        private void checkFractionHorizontal() {
            if (fractureHorizontal < 0) {
                fractureHorizontal = 1.0D / Math.abs(fractureHorizontal);
            }
        }
        private void checkFractionVertical() {
            if (fractureVertical < 0) {
                fractureVertical = 1.0D / Math.abs(fractureVertical);
            }
        }
    }
}