package io.github.jmcjm.bte.client.preview;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.preview.world.PreviewWorld;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.bo2.BO2;
import io.github.jmcjm.bte.customobject.bofunctions.BlockFunction;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFile;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.shared.materials.IBlockStateMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BOPreviewHelper {

    private static final Logger LOG = LoggerFactory.getLogger(BOPreviewHelper.class);

    public record BOBounds(Vector3f center, float radius, int blockCount, int sizeX, int sizeY, int sizeZ) {}

    /** The object as worldgen would load it, or null if there is none. */
    public static CustomObject findObject(String objectName, String presetName) {
        var engine = BTE.getEngine();
        if (engine == null) {
            LOG.error("OTG engine not available");
            return null;
        }

        return engine.getCustomObjectManager().getGlobalObjects().getObjectByName(
            objectName,
            presetName,
            engine.getBTERootFolder(),
            engine.getCustomObjectManager(),
            engine.getDimensionPresetLoader().getMaterialReader(),
            engine.getCustomObjectResourcesManager(),
            engine.getModLoadedChecker()
        );
    }

    /** Returns bounding info for camera fitting, or null on failure. */
    public static BOBounds loadObject(String objectName, String presetName, PreviewWorld world) {
        CustomObject object = findObject(objectName, presetName);
        if (object == null) {
            LOG.warn("Custom object '{}' not found in preset '{}'", objectName, presetName);
            return null;
        }
        return loadObject(object, presetName, world);
    }

    /** Returns bounding info for camera fitting, or null if the object has no blocks to show. */
    public static BOBounds loadObject(CustomObject object, String presetName, PreviewWorld world) {
        var engine = BTE.getEngine();
        String objectName = object.getName();
        CustomObjectConfigFile config = object instanceof StructuredCustomObject structured ? structured.getConfig()
            : object instanceof BO2 bo2 ? bo2 : null;
        if (config == null) {
            LOG.warn("Custom object '{}' is not a BO2/BO3/BO4 (type: {})", objectName, object.getClass().getSimpleName());
            return null;
        }

        BlockFunction<?>[] blocks = config.getBlockFunctions(
            presetName,
            engine.getBTERootFolder(),
            engine.getCustomObjectManager(),
            engine.getDimensionPresetLoader().getMaterialReader(),
            engine.getCustomObjectResourcesManager(),
            engine.getModLoadedChecker()
        );

        if (blocks == null || blocks.length == 0) {
            LOG.warn("Custom object '{}' has no blocks", objectName);
            return null;
        }

        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int placed = 0;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BlockFunction<?> block : blocks) {
            if (block.material == null || block.material.isBlank()) continue;
            if (!(block.material instanceof IBlockStateMaterial bsMat)) continue;

            BlockState state = bsMat.getState();
            if (state == null || state.isAir()) continue;

            pos.set(block.x, block.y, block.z);
            world.setBlockState(pos, state);
            placed++;

            minX = Math.min(minX, block.x);
            minY = Math.min(minY, block.y);
            minZ = Math.min(minZ, block.z);
            maxX = Math.max(maxX, block.x);
            maxY = Math.max(maxY, block.y);
            maxZ = Math.max(maxZ, block.z);
        }

        if (placed == 0) {
            LOG.warn("Custom object '{}' had 0 placeable blocks", objectName);
            return null;
        }

        LOG.info("Loaded BO '{}': {} blocks, bounds [{},{},{} -> {},{},{}]",
            objectName, placed, minX, minY, minZ, maxX, maxY, maxZ);

        Vector3f center = new Vector3f(
            (minX + maxX) / 2f, (minY + maxY) / 2f, (minZ + maxZ) / 2f
        );
        float radius = Math.max(Math.max(maxX - minX, maxY - minY), maxZ - minZ) / 2f + 2f;

        return new BOBounds(center, radius, placed, maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1);
    }
}
