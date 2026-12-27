package io.github.jmcjm.bte.neoforge.gen;

import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.shared.gen.SharedWorldGenRegion;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

public class NeoForgeWorldGenRegion extends SharedWorldGenRegion {
    private final BTENeoForgeChunkGenerator neoForgeChunkGenerator;

    public NeoForgeWorldGenRegion(
        String presetFolderName,
        IPluginConfig pluginConfig,
        DimensionPresetConfig presetConfig,
        BTEWorldInfo bteWorldInfo,
        WorldGenLevel worldGenLevel,
        ChunkAccess chunkAccess,
        BTENeoForgeChunkGenerator chunkGenerator
    ) {
        super(
            presetFolderName,
            pluginConfig,
            presetConfig,
            bteWorldInfo,
            worldGenLevel,
            chunkAccess,
            chunkGenerator,
            chunkGenerator.getInternalGenerator()
        );
        this.neoForgeChunkGenerator = chunkGenerator;
    }

    @Override
    protected BTEChunkGenerator getInternalGenerator() {
        return neoForgeChunkGenerator.getInternalGenerator();
    }

    @Override
    protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
        return neoForgeChunkGenerator.getMaterialInUnloadedChunk(this.worldGenLevel.getLevel(), x, y, z);
    }

    @Override
    protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return neoForgeChunkGenerator.getHighestBlockYInUnloadedChunk(this.worldGenLevel.getLevel(), x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }
}
