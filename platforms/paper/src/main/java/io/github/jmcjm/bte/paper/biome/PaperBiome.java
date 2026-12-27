package io.github.jmcjm.bte.paper.biome;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.biome.SharedBiomePlatformAdapter;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A biome BTE built before the server loaded its registries. BTE writes it to a datapack, the server reads it back as a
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
