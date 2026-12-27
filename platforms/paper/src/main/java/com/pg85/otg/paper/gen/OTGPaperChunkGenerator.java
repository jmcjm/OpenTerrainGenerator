package com.pg85.otg.paper.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pg85.otg.paper.biome.OTGPaperBiomeProvider;
import com.pg85.otg.paper.registry.PresetDatapack;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.shared.gen.SharedChunkBuffer;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.shared.gen.SharedShadowChunkGenerator;
import com.pg85.otg.shared.gen.SharedWorldGenRegion;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.materials.LocalMaterialData;
import lombok.Getter;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import java.util.Optional;

@Getter
public class OTGPaperChunkGenerator extends SharedOTGChunkGenerator {

    public static final MapCodec<OTGPaperChunkGenerator> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                            OTGPaperBiomeProvider.CODEC.forGetter(OTGPaperChunkGenerator::getBiomeSource),
                            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(OTGPaperChunkGenerator::getSettings),
                            DIMENSION_SEED_CODEC.forGetter(OTGPaperChunkGenerator::getDimensionSeed)
                    ).apply(instance, instance.stable(OTGPaperChunkGenerator::createFromCodec)));

    private final OTGPaperBiomeProvider biomeSource;
    private final SharedShadowChunkGenerator shadowChunkGenerator;

    /**
     * World presets are decoded in the same batch as the noise settings, before any holder of the batch has its value.
     * OTG's own noise settings are known already, from the pack OTG wrote, so the generator is built from those.
     */
    public static OTGPaperChunkGenerator createFromCodec(
            OTGPaperBiomeProvider biomeSource, Holder<NoiseGeneratorSettings> settings, Optional<Long> dimensionSeed
    ) {
        return new OTGPaperChunkGenerator(biomeSource, settings,
                settings.isBound() ? settings.value() : PresetDatapack.noiseSettings(settings), null, dimensionSeed);
    }

    public OTGPaperChunkGenerator(
            OTGPaperBiomeProvider biomeSource, Holder<NoiseGeneratorSettings> settings,
            NoiseGeneratorSettings settingsValue, Registry<Biome> biomeRegistry, Optional<Long> dimensionSeed
    ) {
        super(biomeSource, settings, settingsValue, biomeRegistry, dimensionSeed);
        this.biomeSource = biomeSource;
        this.shadowChunkGenerator = new SharedShadowChunkGenerator();
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    protected SharedWorldGenRegion createWorldGenRegion(
            String presetFolderName, WorldGenLevel worldGenLevel, ChunkAccess chunkAccess) {
        return new PaperWorldGenRegion(
                presetFolderName,
                com.pg85.otg.OTG.getEngine().getPluginConfig(),
                this.getPreset().getConfig(),
                this.getOtgWorldInfo(),
                worldGenLevel,
                chunkAccess,
                this
        );
    }

    @Override
    protected ChunkBuffer createChunkBuffer(ChunkAccess chunkAccess) {
        return new SharedChunkBuffer(chunkAccess);
    }

    @Override
    protected BiomeGenerationSettings getBiomeGenerationSettings(IBiome biome) {
        return ((SharedBiome) biome).getBiome().getGenerationSettings();
    }

    @Override
    public Boolean checkHasVanillaStructureWithoutLoading(ServerLevel level, ChunkCoordinate chunkCoord) {
        return this.shadowChunkGenerator.checkHasVanillaStructureWithoutLoading(
                level, chunkCoord, this.getInternalGenerator().getCachedBiomeProvider(), false);
    }

    @Override
    public int getHighestBlockYInUnloadedChunk(ServerLevel level, int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return this.shadowChunkGenerator.getHighestBlockYInUnloadedChunk(
                level, level.palettedContainerFactory(), this, this.getOtgWorldInfo(), x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }

    @Override
    public LocalMaterialData getMaterialInUnloadedChunk(ServerLevel level, int x, int y, int z) {
        return this.shadowChunkGenerator.getMaterialInUnloadedChunk(
                level, level.palettedContainerFactory(), this, this.getOtgWorldInfo(), x, y, z);
    }
}
