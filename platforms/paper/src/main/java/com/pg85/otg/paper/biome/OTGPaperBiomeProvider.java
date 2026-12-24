package com.pg85.otg.paper.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pg85.otg.shared.biome.SharedOTGBiomeProvider;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;

public class OTGPaperBiomeProvider extends SharedOTGBiomeProvider {
    public static final MapCodec<OTGPaperBiomeProvider> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.fieldOf("preset_name").stable().forGetter(OTGPaperBiomeProvider::getPresetFolderName),
                    Codec.LONG.fieldOf("seed").stable().forGetter(OTGPaperBiomeProvider::getSeed),
                    RegistryOps.<Biome, OTGPaperBiomeProvider>retrieveGetter(Registries.BIOME)
            ).apply(instance, instance.stable(OTGPaperBiomeProvider::decode)));

    public OTGPaperBiomeProvider(String presetFolderName, long seed) {
        super(presetFolderName, seed);
    }

    /** Decoding is where OTG meets the registry the server uses, so its biomes switch to that registry here. */
    private static OTGPaperBiomeProvider decode(String presetFolderName, long seed, HolderGetter<Biome> biomes) {
        PaperBiome.bindAll(biomes);
        return new OTGPaperBiomeProvider(presetFolderName, seed);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
