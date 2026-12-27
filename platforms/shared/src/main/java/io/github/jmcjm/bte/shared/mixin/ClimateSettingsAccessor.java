package io.github.jmcjm.bte.shared.mixin;

import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes the temperature modifier of {@code Biome.ClimateSettings}. The record is private,
 * so it is targeted by name; see {@link BiomeClimateMixin} for how the instance is obtained.
 */
@Mixin(targets = "net.minecraft.world.level.biome.Biome$ClimateSettings")
public interface ClimateSettingsAccessor {

    @Accessor("temperatureModifier")
    Biome.TemperatureModifier bte$getTemperatureModifier();
}
