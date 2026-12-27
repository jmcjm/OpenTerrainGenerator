package com.pg85.otg.client.preview.biome;

import com.mojang.serialization.MapCodec;
import com.pg85.otg.gen.biome.layers.util.CachingLayerContext;
import com.pg85.otg.gen.biome.layers.util.CachingLayerSampler;
import com.pg85.otg.interfaces.ILayerSampler;
import com.pg85.otg.shared.biome.SharedOTGBiomeProvider;
import net.minecraft.world.level.biome.BiomeSource;
import org.jspecify.annotations.Nullable;

/** The biome layout of the preset, or one biome everywhere. */
final class PreviewBiomeProvider extends SharedOTGBiomeProvider {
    private final @Nullable ThreadLocal<CachingLayerSampler> onlyBiome;

    /** @param onlyBiomeId the biome that is everywhere, or -1 for the layout of the preset */
    PreviewBiomeProvider(String guestName, int onlyBiomeId) {
        super(guestName, 0L);
        this.onlyBiome = onlyBiomeId < 0 ? null : ThreadLocal.withInitial(
                () -> new CachingLayerContext(1024, 0L, 0L).createSampler((x, z) -> onlyBiomeId));
    }

    @Override
    public ThreadLocal<CachingLayerSampler> getLayer() {
        return this.onlyBiome != null ? this.onlyBiome : super.getLayer();
    }

    @Override
    public ILayerSampler getSampler() {
        return getLayer().get();
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        throw new UnsupportedOperationException("A preview is never saved");
    }
}
