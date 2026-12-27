package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settingtype.DoubleArraySetting;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settings.preset.TerrainSettings;
import io.github.jmcjm.bte.constants.Constants;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class BiomeTerrainSettings extends ConfigSection {
    private final TerrainSettings parent;
    private final float biomeHeight;
    private final float biomeVolatility;
    private final int smoothRadius;
    private final int CHCSmoothRadius;
    private final double peakFactor;
    private final double valleyFactor;
    private final double volatility1;
    private final double volatility2;
    private final double volatilityWeight1;
    private final double volatilityWeight2;
    private final double biomeFractureHorizontal;
    private final double biomeFractureVertical;
    private final double jaggedness;
    private final double jaggednessScale;
    private final double biomeRoughnessMask;
    private final boolean disableBiomeHeight;
    private final double[] customHeightControl;
    @Override
    public String getSectionName() {
        return "Biome Terrain Settings";
    }

    public static final Setting<Integer> SMOOTH_RADIUS = Settings.intSetting(
            "SmoothRadius", 2, 0, 32,
            t -> ((BiomeTerrainSettings) t).getSmoothRadius(),
            "Smooth radius between biomes. Must be between 0 and 32, inclusive. The resulting",
            "smooth radius seems to be  (thisSmoothRadius + 1 + smoothRadiusOfBiomeOnOtherSide) * 4 .",
            "So if two biomes next to each other have both a smooth radius of 2, the",
            "resulting smooth area will be (2 + 1 + 2) * 4 = 20 blocks wide."
    );
    public static final Setting<Integer> CUSTOM_HEIGHT_CONTROL_SMOOTH_RADIUS = Settings.intSetting(
            "CustomHeightControlSmoothRadius", 2, 0, 32,
            t -> ((BiomeTerrainSettings) t).getCHCSmoothRadius(),
            "Works the same way as SmoothRadius but only acts on CustomHeightControl.",
            "Must be between 0 and 32, inclusive.",
            "Does nothing if Custom Height Control smoothing is not enabled in the world config."
    );
    public static final Setting<Double> VOLATILITY_1 = Settings.doubleSetting(
            "Volatility1", 1.0, -10000, 1000,
            t -> ((BiomeTerrainSettings) t).getVolatility1(),
            "Another type of noise. This noise is independent from biomes.",
            "The larger the values the more chaotic/volatile landscape generation becomes.",
            "Setting the values to negative will have the opposite effect and make landscape generation calmer/gentler."
    );
    public static final Setting<Double> VOLATILITY_2 = Settings.doubleSetting(
            "Volatility2", 1.0, -10000, 1000,
            t -> ((BiomeTerrainSettings) t).getVolatility2()
    );
    public static final Setting<Double> VOLATILITY_WEIGHT_1 = Settings.doubleSetting(
            "VolatilityWeight1", 0.45, -1000, 1000,
            t -> ((BiomeTerrainSettings) t).getVolatilityWeight1(),
            "Adjust the weight of the corresponding volatility settings.",
            "This allows you to change how prevalent you want either of the volatility settings to be in the terrain."
    );
    public static final Setting<Double> VOLATILITY_WEIGHT_2 = Settings.doubleSetting(
            "VolatilityWeight2", 0.5, -1000, 1000,
            t -> ((BiomeTerrainSettings) t).getVolatilityWeight2()
    );
    public static final Setting<Double> BIOME_FRACTURE_HORIZONTAL = Settings.doubleSetting(
            "BiomeFractureHorizontal", 1.0, 0.01, 100,
            t -> ((BiomeTerrainSettings) t).getBiomeFractureHorizontal(),
            "Multiplier on the dimension preset's effective FractureHorizontal for this biome only.",
            "Values above 1.0 make the terrain noise finer (rougher, steeper slopes), values below 1.0 smoother.",
            "Blended across SmoothRadius like the other biome terrain settings. 1.0 = no change."
    );
    public static final Setting<Double> BIOME_FRACTURE_VERTICAL = Settings.doubleSetting(
            "BiomeFractureVertical", 1.0, 0.01, 100,
            t -> ((BiomeTerrainSettings) t).getBiomeFractureVertical(),
            "Multiplier on the dimension preset's effective FractureVertical for this biome only.",
            "Values above 1.0 give more vertical variation (overhangs, cliffs), values below 1.0 less.",
            "Blended across SmoothRadius like the other biome terrain settings. 1.0 = no change."
    );
    public static final Setting<Double> JAGGEDNESS = Settings.doubleSetting(
            "Jaggedness", 0.0, 0.0, 100.0,
            t -> ((BiomeTerrainSettings) t).getJaggedness(),
            "Amplitude of a ridged, high-frequency height term that gives this biome sharp peaks and crests.",
            "1.0 raises the terrain by up to about 8 blocks along the ridge crests and lifts the whole biome",
            "by about 4 blocks on average (the ridged term averages about 0.5). Blended across SmoothRadius.",
            "0 = off (no extra cost). Only biomes with a value above 0 are affected."
    );
    public static final Setting<Double> JAGGEDNESS_SCALE = Settings.doubleSetting(
            "JaggednessScale", 1.0, 0.01, 1.5,
            t -> ((BiomeTerrainSettings) t).getJaggednessScale(),
            "Horizontal frequency of the Jaggedness ridges. 1.0 = ridges roughly 48 blocks apart, 1.5 = denser,",
            "0.5 = twice as wide. Limited to 1.5: above that the finest ridge octave is shorter than two",
            "4-block noise cells and aliases into noise. Does nothing when Jaggedness is 0."
    );
    public static final Setting<Double> BIOME_ROUGHNESS_MASK = Settings.doubleSetting(
            "BiomeRoughnessMask", 1.0, 0.0, 1.0,
            t -> ((BiomeTerrainSettings) t).getBiomeRoughnessMask(),
            "How strongly the preset's roughness mask (RoughnessMaskFloor below 1.0) applies to this biome.",
            "1.0 = fully: the biome is smooth in the mask's smooth zones and rough in its rough zones.",
            "0.0 = ignored: the biome keeps its full roughness everywhere, e.g. for mountains and peaks.",
            "Blended across SmoothRadius. Does nothing while the preset's roughness mask is off."
    );
    public static final Setting<Double> PEAK_FACTOR = Settings.doubleSetting(
            "PeakFactor", 1.0, -1000, 1000,
            t -> ((BiomeTerrainSettings) t).getPeakFactor(),
            "How strongly this biome responds to continental peaks. Multiplier: 1.0 = full",
            "response, between 0 and 1 = weaker peaks, 0 = no continental peaks in this biome.",
            "Negative values invert the response (continental peaks lower the terrain instead).",
            "Legacy configs store this as MaxAverageHeight (0-centered); converted on load.",
            "With ContinentalCurve: Legacy it is an offset, as 1.12's MaxAverageHeight: PeakFactor - 1 is added."
    );
    public static final Setting<Double> VALLEY_FACTOR = Settings.doubleSetting(
            "ValleyFactor", 1.0, -1000, 1000,
            t -> ((BiomeTerrainSettings) t).getValleyFactor(),
            "How strongly this biome responds to continental valleys (usually ocean depth).",
            "Multiplier: 1.0 = full response, between 0 and 1 = shallower valleys, 0 = none.",
            "Negative values invert the response (continental valleys raise the terrain instead).",
            "Legacy configs store this as MaxAverageDepth (0-centered); converted on load.",
            "With ContinentalCurve: Legacy it is an offset, as 1.12's MaxAverageDepth: ValleyFactor - 1 is subtracted."
    );
    public static final Setting<Float> BIOME_HEIGHT = Settings.floatSetting(
            "BiomeHeight", 0.1f, -10, 10,
            t -> ((BiomeTerrainSettings) t).getBiomeHeight(),
            "BiomeHeight defines how much height will be added during terrain generation",
            "Must be between -10.0 and 10.0",
            "With all other settings at their defaults, 0.0 puts the column centre at Y 123.75 with 8 height bits",
            "(WorldHeightScaleBits) and at Y 63.75 with 7, counted from Y 0 as in OTG."
    );
    public static final Setting<Float> BIOME_VOLATILITY = Settings.floatSetting(
            "BiomeVolatility", 0.3f, -1000, 1000,
            t -> ((BiomeTerrainSettings) t).getBiomeVolatility(),
            "Biome volatility."
    );
    public static final Setting<Boolean> DISABLE_BIOME_HEIGHT = Settings.booleanSetting(
            "DisableBiomeHeight", false,
            t -> ((BiomeTerrainSettings) t).isDisableBiomeHeight(),
            "Disable all noises except Volatility1 and Volatility2. Also disable default block chance from height."
    );
    public static final Setting<double[]> CUSTOM_HEIGHT_CONTROL = new DoubleArraySetting(
            "CustomHeightControl",
            t -> ((BiomeTerrainSettings) t).getCustomHeightControl(),
            "List of custom height factors, one entry per 8 blocks, starting at the bottom of the world (MinY, Y -64 in the overworld),",
            "not at Y 0 as in OTG 1.12: a 1.12 list needs 8 zeros in front. Positive entry - larger chance of spawn blocks, negative - smaller",
            "Values which affect your configuration may be found only experimentally. Values may be very big, like ~3000.0 depends from height",
            "Example:",
            "  CustomHeightControl:0.0,-2500.0,0.0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0",
            "Makes empty layer above bedrock layer. "
    );


    public static BiomeTerrainSettings getBiomeTerrainSettings(SettingsMap reader, TerrainSettings parent, int worldHeight) {
        BiomeTerrainSettingsBuilder builder = BiomeTerrainSettings.builder();

        builder.parent(parent);
        builder.biomeHeight(reader.getSetting(BIOME_HEIGHT));
        builder.biomeVolatility(reader.getSetting(BIOME_VOLATILITY));
        builder.smoothRadius(reader.getSetting(SMOOTH_RADIUS));
        builder.CHCSmoothRadius(reader.getSetting(CUSTOM_HEIGHT_CONTROL_SMOOTH_RADIUS));
        builder.peakFactor(reader.getSetting(PEAK_FACTOR));
        builder.valleyFactor(reader.getSetting(VALLEY_FACTOR));
        builder.volatility1(reader.getSetting(VOLATILITY_1));
        builder.volatility2(reader.getSetting(VOLATILITY_2));
        builder.volatilityWeight1(reader.getSetting(VOLATILITY_WEIGHT_1));
        builder.volatilityWeight2(reader.getSetting(VOLATILITY_WEIGHT_2));
        builder.biomeFractureHorizontal(reader.getSetting(BIOME_FRACTURE_HORIZONTAL));
        builder.biomeFractureVertical(reader.getSetting(BIOME_FRACTURE_VERTICAL));
        builder.jaggedness(reader.getSetting(JAGGEDNESS));
        builder.jaggednessScale(reader.getSetting(JAGGEDNESS_SCALE));
        builder.biomeRoughnessMask(reader.getSetting(BIOME_ROUGHNESS_MASK));
        int configVersion = reader.getVersion();
        if (configVersion < 2) {
            // Version 1 stores the raw values OTG 1.12 converted on load (BiomeConfig, 1.12-OTG+).
            // Absent settings already hold the new-scale defaults.
            if (reader.hasSetting(VOLATILITY_1)) {
                builder.volatility1(legacyVolatility(builder.volatility1));
            }
            if (reader.hasSetting(VOLATILITY_2)) {
                builder.volatility2(legacyVolatility(builder.volatility2));
            }
            if (reader.hasSetting(VOLATILITY_WEIGHT_1)) {
                builder.volatilityWeight1((builder.volatilityWeight1 - 0.5D) * 24.0D);
            }
            if (reader.hasSetting(VOLATILITY_WEIGHT_2)) {
                builder.volatilityWeight2((0.5D - builder.volatilityWeight2) * 24.0D);
            }
        }
        if (configVersion < 3) {
            // Pre-v3 configs store PeakFactor/ValleyFactor as MaxAverageHeight/MaxAverageDepth
            // (renamed on read) on a 0-centered additive scale; internal scale is a multiplier
            // with 1 = neutral, so shift by +1. Only convert values actually present in the file.
            if (reader.hasSetting(PEAK_FACTOR)) {
                builder.peakFactor(builder.peakFactor + 1);
            }
            if (reader.hasSetting(VALLEY_FACTOR)) {
                builder.valleyFactor(builder.valleyFactor + 1);
            }
        }

        builder.disableBiomeHeight(reader.getSetting(DISABLE_BIOME_HEIGHT));
        builder.customHeightControl(builder.readHeightSettings(reader, worldHeight));

        return builder.fixSettings().build();
    }

    private static double legacyVolatility(double raw) {
        return raw < 0.0D ? 1.0D / (Math.abs(raw) + 1.0D) : raw + 1.0D;
    }

    public static class BiomeTerrainSettingsBuilder {
        protected double[] readHeightSettings(SettingsMap settings, int worldHeight)
        {
            double[] heightMatrix = new double[worldHeight / Constants.PIECE_Y_SIZE + 1];
            double[] keys = settings.getSetting(CUSTOM_HEIGHT_CONTROL);
            for (int i = 0; i < heightMatrix.length && i < keys.length; i++)
            {
                heightMatrix[i] = keys[i];
            }
            return heightMatrix;
        }
        public BiomeTerrainSettingsBuilder fixSettings() {
            checkVolatility1();
            checkVolatility2();
            return this;
        }
        private void checkVolatility1() {
            if (this.volatility1 < 0.0D) {
                this.volatility1 = 1.0D / (Math.abs(this.volatility1) + 1.0D);
            }
        }
        private void checkVolatility2() {
            if (this.volatility2 < 0.0D) {
                this.volatility2 = 1.0D / (Math.abs(this.volatility2) + 1.0D);
            }
        }
    }

}