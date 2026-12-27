package io.github.jmcjm.bte.fabric.gen;

import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.shared.gen.SharedWorldGenRegion;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

public class FabricWorldGenRegion extends SharedWorldGenRegion {
    private final BTEFabricChunkGenerator fabricChunkGenerator;

    public FabricWorldGenRegion(
        String presetFolderName,
        IPluginConfig pluginConfig,
        DimensionPresetConfig presetConfig,
        BTEWorldInfo bteWorldInfo,
        WorldGenLevel worldGenLevel,
        ChunkAccess chunkAccess,
        BTEFabricChunkGenerator chunkGenerator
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
        this.fabricChunkGenerator = chunkGenerator;
    }

    @Override
    protected BTEChunkGenerator getInternalGenerator() {
        return fabricChunkGenerator.getInternalGenerator();
    }

    @Override
    protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
        return fabricChunkGenerator.getMaterialInUnloadedChunk(this.worldGenLevel.getLevel(), x, y, z);
    }

    @Override
    protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return fabricChunkGenerator.getHighestBlockYInUnloadedChunk(this.worldGenLevel.getLevel(), x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }
}
