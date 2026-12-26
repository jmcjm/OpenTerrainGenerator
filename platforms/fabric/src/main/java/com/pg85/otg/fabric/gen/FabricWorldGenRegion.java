package com.pg85.otg.fabric.gen;

import com.pg85.otg.config.preset.DimensionPresetConfig;
import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IPluginConfig;
import com.pg85.otg.shared.gen.SharedWorldGenRegion;
import com.pg85.otg.util.gen.OTGWorldInfo;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

public class FabricWorldGenRegion extends SharedWorldGenRegion {
    private final OTGFabricChunkGenerator fabricChunkGenerator;

    public FabricWorldGenRegion(
        String presetFolderName,
        IPluginConfig pluginConfig,
        DimensionPresetConfig presetConfig,
        OTGWorldInfo otgWorldInfo,
        WorldGenLevel worldGenLevel,
        ChunkAccess chunkAccess,
        OTGFabricChunkGenerator chunkGenerator
    ) {
        super(
            presetFolderName,
            pluginConfig,
            presetConfig,
            otgWorldInfo,
            worldGenLevel,
            chunkAccess,
            chunkGenerator,
            chunkGenerator.getInternalGenerator()
        );
        this.fabricChunkGenerator = chunkGenerator;
    }

    @Override
    protected OTGChunkGenerator getInternalGenerator() {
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
