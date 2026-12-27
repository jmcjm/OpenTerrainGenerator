package io.github.jmcjm.bte.paper.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;

public class BTEPaperBiomeProvider extends SharedBTEBiomeProvider {
    public static final MapCodec<BTEPaperBiomeProvider> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.fieldOf("preset_name").stable().forGetter(BTEPaperBiomeProvider::getPresetFolderName),
                    Codec.LONG.fieldOf("seed").stable().forGetter(BTEPaperBiomeProvider::getSeed),
                    RegistryOps.<Biome, BTEPaperBiomeProvider>retrieveGetter(Registries.BIOME)
            ).apply(instance, instance.stable(BTEPaperBiomeProvider::decode)));

    public BTEPaperBiomeProvider(String presetFolderName, long seed) {
        super(presetFolderName, seed);
    }

    /** Decoding is where BTE meets the registry the server uses, so its biomes switch to that registry here. */
    private static BTEPaperBiomeProvider decode(String presetFolderName, long seed, HolderGetter<Biome> biomes) {
        PaperBiome.bindAll(biomes);
        return new BTEPaperBiomeProvider(presetFolderName, seed);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
