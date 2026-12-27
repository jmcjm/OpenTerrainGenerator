package io.github.jmcjm.bte.neoforge.gen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.jmcjm.bte.neoforge.biome.BTENeoForgeBiomeProvider;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.gen.SharedChunkBuffer;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.gen.SharedShadowChunkGenerator;
import io.github.jmcjm.bte.shared.gen.SharedWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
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
public class BTENeoForgeChunkGenerator extends SharedBTEChunkGenerator {

    public static final MapCodec<BTENeoForgeChunkGenerator> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                            BTENeoForgeBiomeProvider.CODEC.forGetter(BTENeoForgeChunkGenerator::getBiomeSource),
                            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(BTENeoForgeChunkGenerator::getSettings),
                            DIMENSION_SEED_CODEC.forGetter(BTENeoForgeChunkGenerator::getDimensionSeed)
                    ).apply(instance, instance.stable(BTENeoForgeChunkGenerator::createFromCodec)));

    private final BTENeoForgeBiomeProvider biomeSource;
    private final SharedShadowChunkGenerator shadowChunkGenerator;

    public static BTENeoForgeChunkGenerator createFromCodec(
            BTENeoForgeBiomeProvider biomeSource, Holder<NoiseGeneratorSettings> settings, Optional<Long> dimensionSeed
    ) {
        return new BTENeoForgeChunkGenerator(biomeSource, settings, null, dimensionSeed);
    }

    public BTENeoForgeChunkGenerator(
            BTENeoForgeBiomeProvider biomeSource, Holder<NoiseGeneratorSettings> settings, Registry<Biome> biomeRegistry,
            Optional<Long> dimensionSeed
    ) {
        super(biomeSource, settings, biomeRegistry, dimensionSeed);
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
        return new NeoForgeWorldGenRegion(
                presetFolderName,
                io.github.jmcjm.bte.BTE.getEngine().getPluginConfig(),
                this.getPreset().getConfig(),
                this.getBteWorldInfo(),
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
                level, level.palettedContainerFactory(), this, this.getBteWorldInfo(), x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }

    @Override
    public LocalMaterialData getMaterialInUnloadedChunk(ServerLevel level, int x, int y, int z) {
        return this.shadowChunkGenerator.getMaterialInUnloadedChunk(
                level, level.palettedContainerFactory(), this, this.getBteWorldInfo(), x, y, z);
    }
}
