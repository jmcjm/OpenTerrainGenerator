package com.pg85.otg.shared.mixin;

import com.pg85.otg.shared.biome.BiomeClimateAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Makes the temperature modifier of a biome and its temperature at a position readable ({@link BiomeClimateAccess}).
 *
 * <p>{@code Biome.climateSettings} has the private type {@code Biome.ClimateSettings}, which
 * source code outside {@link Biome} cannot name, so an {@code @Accessor} for the field cannot
 * be declared. The constructor argument is captured as {@code Object} instead and read
 * through {@link ClimateSettingsAccessor}. Unlike an access widener, which NeoForge does not
 * apply at runtime, this works the same on both loaders.</p>
 */
@Mixin(Biome.class)
public class BiomeClimateMixin implements BiomeClimateAccess {

    @Unique
    private Biome.TemperatureModifier otg$temperatureModifier;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void otg$captureTemperatureModifier(
            @Coerce Object climateSettings,
            EnvironmentAttributeMap attributes,
            BiomeSpecialEffects specialEffects,
            BiomeGenerationSettings generationSettings,
            CallbackInfo ci
    ) {
        this.otg$temperatureModifier = ((ClimateSettingsAccessor) climateSettings).otg$getTemperatureModifier();
    }

    @Override
    public Biome.TemperatureModifier otg$getTemperatureModifier() {
        return this.otg$temperatureModifier;
    }

    @Shadow
    private float getTemperature(BlockPos pos, int seaLevel) {
        throw new AssertionError();
    }

    @Override
    public float otg$getTemperature(BlockPos pos, int seaLevel) {
        return this.getTemperature(pos, seaLevel);
    }
}
