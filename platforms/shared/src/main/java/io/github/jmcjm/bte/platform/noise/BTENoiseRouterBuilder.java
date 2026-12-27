package io.github.jmcjm.bte.platform.noise;

import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import io.github.jmcjm.bte.config.settings.preset.NoiseCaveSettings;

import java.util.List;
import java.util.Optional;

/**
 * Thin wrapper to build a NoiseRouter using vanilla Overworld defaults.
 * Since 26.1 the router no longer carries aquifer or ore vein functions: aquifers live in
 * {@code NoiseGeneratorSettings.aquifers()} and ore veins are material rules, so each has
 * its own builder method here.
 */
public class BTENoiseRouterBuilder {
    private final HolderGetter<DensityFunction> densityGetter;
    private final HolderGetter<NormalNoise> noiseGetter;

    public BTENoiseRouterBuilder(HolderGetter<DensityFunction> densityGetter, HolderGetter<NormalNoise> noiseGetter) {
        this.densityGetter = densityGetter;
        this.noiseGetter = noiseGetter;
    }

    /**
     * Builds a NoiseRouter, optionally tweaking final_density using NoiseCaveSettings
     * (offset/scale or disabling caves entirely). Everything else stays vanilla.
     */
    public NoiseRouter buildWithSettings(NoiseCaveSettings settings, String presetName, boolean large, boolean amplified) {
        if (isVanilla(settings, presetName)) {
            return BTENoiseRouterData.vanillaOverworld(this.densityGetter, large, amplified);
        }
        return BTENoiseRouterData.overworld(this.densityGetter, this.noiseGetter, settings, presetName, large, amplified);
    }

    /**
     * Aquifer functions for {@code NoiseGeneratorSettings.aquifers()}. Empty when the preset
     * disables aquifers, which gives the disabled aquifer (plain sea level fluid).
     */
    public Optional<Aquifer.Config> buildAquifers(NoiseCaveSettings settings, String presetName, boolean large, boolean amplified) {
        if (isVanilla(settings, presetName)) {
            return Optional.of(BTENoiseRouterData.aquifers(this.densityGetter, this.noiseGetter, null, large, amplified));
        }
        if (!settings.isAquifersEnabled()) {
            return Optional.empty();
        }
        return Optional.of(BTENoiseRouterData.aquifers(this.densityGetter, this.noiseGetter, presetName, large, amplified));
    }

    /**
     * Copper and iron ore vein material rules, in vanilla order. Empty when the preset disables
     * ore veins. They belong in the material rule sequence before the surface rules.
     */
    public List<MaterialRule> buildOreVeinRules(NoiseCaveSettings settings, String presetName) {
        if (isVanilla(settings, presetName)) {
            return BTENoiseRouterData.oreVeinRules(this.densityGetter, this.noiseGetter, null, null);
        }
        if (!settings.isVeinsEnabled()) {
            return List.of();
        }
        return BTENoiseRouterData.oreVeinRules(this.densityGetter, this.noiseGetter, settings, presetName);
    }

    private static boolean isVanilla(NoiseCaveSettings settings, String presetName) {
        return settings == null || presetName == null || presetName.isEmpty();
    }
}
