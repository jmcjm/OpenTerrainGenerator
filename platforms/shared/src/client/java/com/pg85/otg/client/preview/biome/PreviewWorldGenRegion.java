package com.pg85.otg.client.preview.biome;

import com.pg85.otg.OTG;
import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IEntityFunction;
import com.pg85.otg.shared.gen.SharedWorldGenRegion;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.util.biome.ReplaceBlockMatrix;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.minecraft.TreeType;
import com.pg85.otg.util.nbt.NamedBinaryTag;
import net.minecraft.world.level.chunk.ChunkAccess;

import java.util.Random;

/** What OTG's resources see of a {@link PreviewLevel}. What needs entities, block entities or a server is left out. */
final class PreviewWorldGenRegion extends SharedWorldGenRegion {
    // Only BO3AtSpawn asks, and a preview does not know where the spawn of the world will be.
    private static final ChunkCoordinate NO_SPAWN = ChunkCoordinate.fromChunkCoords(Integer.MIN_VALUE, Integer.MIN_VALUE);

    private final PreviewChunkGenerator generator;
    private final PreviewLevel level;

    PreviewWorldGenRegion(PreviewChunkGenerator generator, PreviewLevel level, ChunkAccess chunk) {
        super(generator.getPreset().getFolderName(), OTG.getEngine().getPluginConfig(), generator.getPreset().getConfig(),
                generator.getOtgWorldInfo(), level, chunk, generator, generator.getInternalGenerator());
        this.generator = generator;
        this.level = level;
    }

    @Override
    protected OTGChunkGenerator getInternalGenerator() {
        return this.generator.getInternalGenerator();
    }

    @Override
    public ChunkCoordinate getSpawnChunk() {
        return NO_SPAWN;
    }

    @Override
    public void setBlock(int x, int y, int z, LocalMaterialData material, NamedBinaryTag nbt, ReplaceBlockMatrix replaceBlocks) {
        super.setBlock(x, y, z, material, null, replaceBlocks);
    }

    @Override
    public void spawnEntity(IEntityFunction entityData) {
    }

    @Override
    protected void treeFailed(TreeType type, RuntimeException failure) {
        this.generator.reportMissing("Tree " + type, failure);
    }

    @Override
    public void placeDungeon(Random random, int x, int y, int z) {
    }

    @Override
    public void placeFossil(Random random, int x, int y, int z) {
    }

    @Override
    protected LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z) {
        return this.generator.terrainAt(this.level, x, y, z);
    }

    @Override
    protected int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow) {
        return this.generator.terrainHeight(this.level, x, z, findSolid, findLiquid, ignoreLiquid, ignoreSnow);
    }
}
