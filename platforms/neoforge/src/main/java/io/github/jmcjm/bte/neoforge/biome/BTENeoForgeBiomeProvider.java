package io.github.jmcjm.bte.neoforge.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import net.minecraft.world.level.biome.BiomeSource;

public class BTENeoForgeBiomeProvider extends SharedBTEBiomeProvider {
    public static final MapCodec<BTENeoForgeBiomeProvider> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.fieldOf("preset_name").stable().forGetter(BTENeoForgeBiomeProvider::getPresetFolderName),
                    Codec.LONG.fieldOf("seed").stable().forGetter(BTENeoForgeBiomeProvider::getSeed)
            ).apply(instance, instance.stable(BTENeoForgeBiomeProvider::new)));

    public BTENeoForgeBiomeProvider(String presetFolderName, long seed) {
        super(presetFolderName, seed);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
