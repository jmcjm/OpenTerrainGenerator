package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiome;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

public class SharedBiomePlatformAdapter implements BiomePlatformAdapter {
    @Override
    public IBiome createPlatformBiome(BiomeSettings settings, Biome biome, Holder.Reference<Biome> ref) {
        return new SharedBiome(settings, biome, ref);
    }

    @Override
    public boolean biomeHasTag(Registry<Biome> registry, ResourceKey<Biome> key, String tag) {
        return BiomeTagMapper.biomeHasTag(registry, key, tag);
    }
}
