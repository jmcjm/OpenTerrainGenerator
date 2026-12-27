package io.github.jmcjm.bte.customobject;

import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.interfaces.ICustomObject;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.nio.file.Path;
import java.util.Random;

/**
 * A custom object.
 *
 * <p>A custom object is a user-provided object that can be spawned in the
 * world. Unlike a plain {@link SpawnableObject}, it can have spawn conditions.
 * Also unlike a plain {@link SpawnableObject}, it can have other objects
 * attached to it using a {@link #getBranches(Rotation) branch system}.
 */
public interface CustomObject extends SpawnableObject, ICustomObject {
    /**
     * Called after all objects are loaded. The settings should be loaded
     * inside this method.
     *
     * @param otherObjectsInDirectory A map of all other objects in the
     *                                directory. Keys are lowercase.
     */
    boolean onEnable(
            String presetFolderName,
            Path bteRootFolder,
            CustomObjectManager customObjectManager,
            IMaterialReader materialReader,
            CustomObjectResourcesManager manager,
            IModLoadedChecker modLoadedChecker
    );

    /**
     * Returns the name of this object.
     *
     * @return The name, without the extension.
     */
    String getName();

    /**
     * Returns whether this object can spawn as a tree. UseWorld and UseBiome
     * should return true.
     *
     * @return Whether this object can spawn as a tree.
     */
    boolean canSpawnAsTree();

    /**
     * Returns whether this object can be placed with a random rotation. If
     * not, the rotation should always be NORTH.
     *
     * @return Whether this object can be placed with a random rotation.
     */
    boolean canRotateRandomly();

    /**
	 * Spawns the object at the given position. It should search a suitable y
	 * location by itself. If the object isn't a tree, it shouldn't spawn and it
	 * should return false.
	 *
	 * @param structureCache The structure cache.
	 * @param world The world to spawn in.
	 * @param random Random number generator.
	 * @param x X coordinate.
	 * @param z Z coordinate.
	 * @param minY Minimum Y height (-1 for default).
	 * @param maxY Maximum Y height (-1 for default).
	 * @param sourceBlocks Valid blocks the tree can spawn on (null for defaults).
	 * @return Whether the attempt was successful.
	 */
    boolean spawnAsTree(
			CustomStructureCache structureCache,
			IWorldGenRegion world,
			Random random,
			int x,
			int z,
			int minY,
			int maxY,
			MaterialSet sourceBlocks
    );

    /**
	 * Spawns the object one or more times in a chunk. The object can search a good y position by
	 * itself.
	 *
	 * @param chunkCoord The chunk to spawn the objects in.
	 * @param world      The world to spawn in.
	 * @param random     Random number generator based on the world seed.
	 * @return Whether at least one object spawned successfully.
	 */
    boolean process(
			CustomStructureCache structureCache,
			IWorldGenRegion world,
			Random random
    );

    boolean spawnFromSapling(
			IWorldGenRegion worldGenRegion,
			Random random,
			Rotation rotation,
			int x,
			int y,
			int z
    );

    boolean loadChecks(IModLoadedChecker modLoadedChecker);

    // Disables biomeconfig replaceBlocks to save performance.
    boolean doReplaceBlocks();
}
