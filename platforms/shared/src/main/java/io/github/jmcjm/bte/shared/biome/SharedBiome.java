package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.shared.registry.BTERegistryHelper;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

@Getter
public class SharedBiome implements IBiome {
    private final BiomeSettings biomeSettings;
    private final Biome biome;
    private final Holder.Reference<Biome> biomeHolder;

    public SharedBiome(BiomeSettings biomeSettings, Biome biome, Holder.Reference<Biome> biomeHolder) {
        this.biomeSettings = biomeSettings;
        this.biome = biome;
        this.biomeHolder = biomeHolder;
    }

    @Override
    public float getTemperatureAt(int x, int y, int z) {
        return biome.getBaseTemperature();
    }

    @Override
    public float getTemperatureWithHeight(int x, int y, int z) {
        return GameInternals.temperature(biome, new BlockPos(x, y, z), BTERegistryHelper.SEA_LEVEL);
    }
}
