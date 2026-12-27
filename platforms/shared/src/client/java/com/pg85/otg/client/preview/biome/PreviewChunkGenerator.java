package com.pg85.otg.client.preview.biome;

import com.mojang.serialization.MapCodec;
import com.pg85.otg.OTG;
import com.pg85.otg.constants.settings.structure.CustomStructureType;
import com.pg85.otg.customobject.structures.CustomStructureCache;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.shared.gen.SharedChunkBuffer;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.shared.gen.SharedShadowChunkGenerator;
import com.pg85.otg.shared.gen.SharedWorldGenRegion;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.ReportedException;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;

import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** The chunk generator of OTG worlds, for a {@link PreviewLevel}. */
final class PreviewChunkGenerator extends SharedOTGChunkGenerator {
    private final SharedShadowChunkGenerator shadowChunkGenerator = new SharedShadowChunkGenerator();
    private final CustomStructureCache structures;
    private final Set<String> missingFeatures = new TreeSet<>();

    PreviewChunkGenerator(PreviewBiomeProvider biomes, Holder<NoiseGeneratorSettings> settings, Registry<Biome> biomeRegistry, long seed) {
        super(biomes, settings, biomeRegistry, Optional.empty());
        // Nothing is ever read from or saved to the folder.
        this.structures = OTG.getEngine().createCustomStructureCache(getPreset().getFolderName(), Path.of("otg-preview"),
                BiomeManager.obfuscateSeed(seed),
                getPreset().getConfig().getResourceSettings().getCustomStructureType() == CustomStructureType.BO4).forThrowawayChunks();
    }

    /** What the game does when it opens a world. */
    void start(long seed, RandomState randomState) {
        // The provider knows no biome of the game before it was asked for all of them.
        getBiomeSource().possibleBiomes();
        setSeed(BiomeManager.obfuscateSeed(seed), randomState);
        initCaveComponents(randomState);
    }

    @Override
    protected CustomStructureCache structuresFor(WorldGenLevel level, ChunkAccess chunk) {
        return this.structures;
    }

    /** Some features need a running server, and one of them must not cost the others. */
    @Override
    protected void featureFailed(String feature, ReportedException failure) {
        // From "ResourceKey[minecraft:worldgen/placed_feature / minecraft:fossil_upper]"
        reportMissing(feature.replaceAll("^ResourceKey\\[.* / |]$", ""), failure.getCause());
    }

    void reportMissing(String feature, Throwable failure) {
        if (this.missingFeatures.add(feature)) {
            OTGLog.warn("The preview cannot show {}: {}", feature, String.valueOf(failure));
        }
    }

    Set<String> missingFeatures() {
        return this.missingFeatures;
    }

    @Override
    protected SharedWorldGenRegion createWorldGenRegion(String presetFolderName, WorldGenLevel level, ChunkAccess chunk) {
        return new PreviewWorldGenRegion(this, (PreviewLevel) level, chunk);
    }

    @Override
    protected ChunkBuffer createChunkBuffer(ChunkAccess chunk) {
        return new SharedChunkBuffer(chunk);
    }

    @Override
    protected BiomeGenerationSettings getBiomeGenerationSettings(IBiome biome) {
        return ((SharedBiome) biome).getBiome().getGenerationSettings();
    }

    @Override
    public Boolean checkHasVanillaStructureWithoutLoading(ServerLevel level, ChunkCoordinate chunk) {
        return false;
    }

    LocalMaterialData terrainAt(PreviewLevel level, int x, int y, int z) {
        return this.shadowChunkGenerator.getMaterialInUnloadedChunk(level, level.containers(), this, getOtgWorldInfo(), x, y, z);
    }

    int terrainHeight(PreviewLevel level, int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return this.shadowChunkGenerator.getHighestBlockYInUnloadedChunk(level, level.containers(), this, getOtgWorldInfo(), x, z,
                findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }

    @Override
    public LocalMaterialData getMaterialInUnloadedChunk(ServerLevel level, int x, int y, int z) {
        throw new UnsupportedOperationException("A preview has no server level");
    }

    @Override
    public int getHighestBlockYInUnloadedChunk(ServerLevel level, int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        throw new UnsupportedOperationException("A preview has no server level");
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        throw new UnsupportedOperationException("A preview is never saved");
    }
}
