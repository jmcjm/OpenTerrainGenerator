package io.github.jmcjm.bte.util.biome;

import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.util.Color;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.util.Arrays;
import java.util.List;

/**
 * How a biome's grass or foliage colour follows the biome info noise, with the meaning of the setting it came
 * from: OTG 1.12's GrassColor2/FoliageColor2 or upstream 1.16.4's GrassColorControl/FoliageColorControl.
 */
public final class BiomeColorRule {

    private static final int WHITE = 0xFFFFFF;
    private static final double LEGACY_THRESHOLD = -0.1D;

    private final boolean legacy;
    private final int below;
    private final int above;
    private final int[] colors;
    private final float[] maxNoise;

    private BiomeColorRule(boolean legacy, int below, int above, int[] colors, float[] maxNoise) {
        this.legacy = legacy;
        this.below = below;
        this.above = above;
        this.colors = colors;
        this.maxNoise = maxNoise;
    }

    /** OTG 1.12: noise below -0.1 gives the first colour, any other noise the second. */
    public static BiomeColorRule legacy(int below, int above) {
        return new BiomeColorRule(true, below, above, new int[0], new float[0]);
    }

    /** Upstream 1.16.4: the first layer whose maximum noise is not below the noise, else the vanilla colour. */
    public static BiomeColorRule layers(int[] colors, float[] maxNoise) {
        if (colors.length != maxNoise.length) {
            throw new IllegalArgumentException("colors and maxNoise differ in length");
        }
        return new BiomeColorRule(false, 0, 0, colors.clone(), maxNoise.clone());
    }

    /**
     * The rule a biome config gives, or null when it leaves the colour to vanilla. A written second colour wins
     * over a control setting, as it did when 26.4 read it into the control setting.
     */
    public static BiomeColorRule of(Color baseColor, String legacyColor2, Setting<String> legacySetting, ColorSet control) {
        if (legacyColor2 != null) {
            try {
                int second = StringHelper.readColor(legacyColor2.trim());
                if (second != WHITE) {
                    // 1.12 (OTGBiome) fills an unset colour from the other one.
                    int first = baseColor != null && baseColor.intValue() != WHITE ? baseColor.intValue() : second;
                    return legacy(first, second);
                }
            } catch (InvalidConfigException | RuntimeException e) {
                BTELog.error(LogCategory.CONFIGS, "Invalid colour {} in {}, it is not used: {}",
                    legacyColor2, legacySetting.getName(), e.getMessage());
            }
        }
        if (control != null && control.getLayers() != null && !control.getLayers().isEmpty()) {
            List<ColorThreshold> layers = control.getLayers();
            int[] layerColors = new int[layers.size()];
            float[] layerNoise = new float[layers.size()];
            for (int i = 0; i < layers.size(); i++) {
                layerColors[i] = layers.get(i).getColor().intValue();
                layerNoise[i] = layers.get(i).getMaxNoise();
            }
            return layers(layerColors, layerNoise);
        }
        return null;
    }

    public int apply(double noise, int vanillaColor) {
        if (this.legacy) {
            return noise < LEGACY_THRESHOLD ? this.below : this.above;
        }
        for (int i = 0; i < this.colors.length; i++) {
            if (noise <= this.maxNoise[i]) {
                return this.colors[i];
            }
        }
        return vanillaColor;
    }

    public boolean isLegacy() {
        return this.legacy;
    }

    public int getBelow() {
        return this.below;
    }

    public int getAbove() {
        return this.above;
    }

    public int[] getColors() {
        return this.colors.clone();
    }

    public float[] getMaxNoise() {
        return this.maxNoise.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof BiomeColorRule r && r.legacy == this.legacy && r.below == this.below && r.above == this.above
            && Arrays.equals(r.colors, this.colors) && Arrays.equals(r.maxNoise, this.maxNoise);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(this.colors) + Arrays.hashCode(this.maxNoise) + (this.legacy ? this.below * 7 + this.above : 0);
    }
}
