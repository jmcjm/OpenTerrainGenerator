package io.github.jmcjm.bte.shared.commands;

import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.nbt.LocalNBTHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public interface CommandWorldAccessor {
    LocalWorldGenRegion createCommandRegion(ServerLevel level, int chunkX, int chunkZ);
    CustomStructureCache getStructureCache(ServerLevel level);
    LocalNBTHelper createNBTHelper();

    /** Null if the level does not use a BTE chunk generator. */
    String getPresetFolderName(ServerLevel level);

    /**
     * [minX, minY, minZ, maxX, maxY, maxZ], or null without a selection. Only call this with WorldEdit installed.
     *
     * @throws ReflectiveOperationException if the lookup itself failed
     */
    int[] getWorldEditSelection(ServerPlayer player) throws ReflectiveOperationException;
}
