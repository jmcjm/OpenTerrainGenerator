package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiome;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public interface BiomePlatformAdapter {
    IBiome createPlatformBiome(BiomeSettings settings, Biome biome, Holder.Reference<Biome> ref);
    boolean biomeHasTag(Registry<Biome> registry, ResourceKey<Biome> key, String tag);
}
