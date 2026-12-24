package com.pg85.otg.paper.biome;

import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.shared.biome.SharedBiomePlatformAdapter;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A biome OTG built before the server loaded its registries. OTG writes it to a datapack, the server reads it back as a
 * biome of its own, and from then on this class stands for the server's biome.
 */
public final class PaperBiome extends SharedBiome {
    private static final List<PaperBiome> ALL = new CopyOnWriteArrayList<>();

    private volatile Holder.Reference<Biome> serverHolder;

    private PaperBiome(BiomeSettings biomeSettings, Biome biome, Holder.Reference<Biome> biomeHolder) {
        super(biomeSettings, biome, biomeHolder);
    }

    static void bindAll(HolderGetter<Biome> biomes) {
        for (PaperBiome biome : ALL) {
            biome.serverHolder = biomes.getOrThrow(biome.getBiomeHolder().key());
        }
    }

    @Override
    public Holder.Reference<Biome> getBiomeHolder() {
        Holder.Reference<Biome> holder = this.serverHolder;
        return holder != null ? holder : super.getBiomeHolder();
    }

    @Override
    public Biome getBiome() {
        Holder.Reference<Biome> holder = this.serverHolder;
        return holder != null && holder.isBound() ? holder.value() : super.getBiome();
    }

    public static final class Adapter extends SharedBiomePlatformAdapter {
        @Override
        public IBiome createPlatformBiome(BiomeSettings settings, Biome biome, Holder.Reference<Biome> ref) {
            PaperBiome paperBiome = new PaperBiome(settings, biome, ref);
            ALL.add(paperBiome);
            return paperBiome;
        }
    }
}
