package io.github.jmcjm.bte.customobject;

import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import io.github.jmcjm.bte.util.materials.MaterialSet;
import io.github.jmcjm.bte.util.minecraft.TreeType;

import java.nio.file.Path;
import java.util.Random;

/**
 * A Minecraft tree, viewed as a custom object.
 *
 * <p>For historical reasons, TreeObject implements {@link CustomObject} instead
 * of just {@link SpawnableObject}. We can probably refactor the Tree resource
 * to accept {@link SpawnableObject}s instead of {@link CustomObject}s, so that
 * all the extra methods are no longer needed.
 */
class TreeObject implements CustomObject {
    private final TreeType type;

    TreeObject(TreeType type) {
        this.type = type;
    }

    @Override
    public boolean onEnable(
            String presetFolderName,
            Path bteRootFolder,
            CustomObjectManager customObjectManager,
            IMaterialReader materialReader,
            CustomObjectResourcesManager manager,
            IModLoadedChecker modLoadedChecker
    ) {
        return true;
    }

    @Override
    public String getName() {
        return type.name();
    }

    @Override
    public boolean canSpawnAsTree() {
        return true;
    }

    // Called during decoration.
    @Override
    public boolean process(
            CustomStructureCache structureCache,
            IWorldGenRegion world,
            Random random
    ) {
        // A tree has no frequency or rarity, so spawn it once in the chunk
        // Make sure we stay within decoration bounds.
        int x = world.getDecorationArea().getChunkBeingDecoratedMinX()
                + random.nextInt(Constants.CHUNK_SIZE);
        int z = world.getDecorationArea().getChunkBeingDecoratedMinZ()
                + random.nextInt(Constants.CHUNK_SIZE);
        int y = world.getHighestBlockAboveYAt(x, z);
        if (y < world.getWorldInfo().minY() || y > world.getWorldInfo().maxY()) {
            return false;
        }
        return spawnForced(
                structureCache,
                world,
                random,
                Rotation.NORTH,
                x,
                y,
                z,
                false
        );
    }

    @Override
    public boolean spawnFromSapling(
            IWorldGenRegion worldGenRegion,
            Random random,
            Rotation rotation,
            int x,
            int y,
            int z
    ) {
        return worldGenRegion.placeTree(type, random, x, y, z);
    }

    @Override
    public boolean spawnForced(
            CustomStructureCache structureCache,
            IWorldGenRegion world,
            Random random,
            Rotation rotation,
            int x,
            int y,
            int z,
            boolean allowReplaceBlocks
    ) {
        return world.placeTree(type, random, x, y, z);
    }

    @Override
    public boolean spawnAsTree(
            CustomStructureCache structureCache,
            IWorldGenRegion world,
            Random random,
            int x,
            int z,
            int minY,
            int maxY,
            MaterialSet sourceBlocks
    ) {
        // Get highest block position (including liquids)
        int y = world.getHighestBlockAboveYAt(x, z);
        Rotation rotation = Rotation.getRandomRotation(random);

        if (y < world.getWorldInfo().minY() || y > world.getWorldInfo().maxY()) {
            return false;
        }

        if (!(minY == -1 && maxY == -1)) {
            if (y < minY || y > maxY) {
                return false;
            }
        }

        // Check that spawn position is air (not underwater!)
        LocalMaterialData blockAtY = world.getMaterial(x, y, z);
        if (blockAtY == null || !blockAtY.isAir()) {
            return false;
        }

        LocalMaterialData blockBelow = world.getMaterial(x, y - 1, z);
        if (blockBelow == null) {
            return false;
        }

        if (blockBelow.isLiquid() || blockBelow.isMaterial(LocalMaterials.ICE) ||
            blockBelow.isMaterial(LocalMaterials.PACKED_ICE) || blockBelow.isMaterial(LocalMaterials.BLUE_ICE)) {
            return false;
        }

        if (sourceBlocks != null) {
            if (!sourceBlocks.contains(blockBelow)) {
                return false;
            }
        } else {
            if (!isValidTreeSoil(blockBelow)) {
                return false;
            }
        }

        return spawnForced(
                structureCache,
                world,
                random,
                rotation,
                x,
                y,
                z,
                true
        );
    }

    /** Matches vanilla's tree placement soil rules. */
    private boolean isValidTreeSoil(LocalMaterialData material) {
        return material.isMaterial(LocalMaterials.GRASS) ||
               material.isMaterial(LocalMaterials.DIRT) ||
               material.isMaterial(LocalMaterials.PODZOL) ||
               material.isMaterial(LocalMaterials.MYCELIUM);
    }

    @Override
    public boolean canRotateRandomly() {
        // Trees cannot be rotated
        return false;
    }

    @Override
    public boolean loadChecks(IModLoadedChecker modLoadedChecker) {
        return true;
    }

    @Override
    public boolean doReplaceBlocks() {
        return false;
    }
}
