package io.github.jmcjm.bte.paper.gen;

import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.shared.gen.SharedWorldGenRegion;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

public class PaperWorldGenRegion extends SharedWorldGenRegion {
    private final BTEPaperChunkGenerator chunkGenerator;

    public PaperWorldGenRegion(
        String presetFolderName,
        IPluginConfig pluginConfig,
        DimensionPresetConfig presetConfig,
        BTEWorldInfo bteWorldInfo,
        WorldGenLevel worldGenLevel,
        ChunkAccess chunkAccess,
        BTEPaperChunkGenerator chunkGenerator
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
        this.chunkGenerator = chunkGenerator;
    }

    @Override
    protected BTEChunkGenerator getInternalGenerator() {
        return chunkGenerator.getInternalGenerator();
    }

    @Override
    protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
        return chunkGenerator.getMaterialInUnloadedChunk(this.worldGenLevel.getLevel(), x, y, z);
    }

    @Override
    protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return chunkGenerator.getHighestBlockYInUnloadedChunk(this.worldGenLevel.getLevel(), x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }
}
