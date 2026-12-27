package io.github.jmcjm.bte.fabric.biome;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import net.minecraft.world.level.biome.BiomeSource;

public class BTEFabricBiomeProvider extends SharedBTEBiomeProvider {
    public static final MapCodec<BTEFabricBiomeProvider> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.fieldOf("preset_name").stable().forGetter(BTEFabricBiomeProvider::getPresetFolderName),
                    Codec.LONG.fieldOf("seed").stable().forGetter(BTEFabricBiomeProvider::getSeed)
            ).apply(instance, instance.stable(BTEFabricBiomeProvider::new)));

    public BTEFabricBiomeProvider(String presetFolderName, long seed) {
        super(presetFolderName, seed);
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }
}
