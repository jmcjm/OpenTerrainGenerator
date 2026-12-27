package io.github.jmcjm.bte.fabric.commands;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.fabric.gen.FabricWorldGenRegion;
import io.github.jmcjm.bte.fabric.gen.BTEFabricChunkGenerator;
import io.github.jmcjm.bte.fabric.util.FabricNBTHelper;
import io.github.jmcjm.bte.shared.commands.CommandWorldAccessor;
import io.github.jmcjm.bte.shared.commands.WorldEditHelper;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.nbt.LocalNBTHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

public class FabricCommandWorldAccessor implements CommandWorldAccessor {
    @Override
    public LocalWorldGenRegion createCommandRegion(ServerLevel level, int chunkX, int chunkZ) {
        if (!(level.getChunkSource().getGenerator() instanceof BTEFabricChunkGenerator bteGen)) {
            return null;
        }
        var preset = bteGen.getPreset();
        var bteWorldInfo = bteGen.getBteWorldInfo();
        var chunkAccess = level.getChunk(chunkX, chunkZ);
        return new FabricWorldGenRegion(
            preset.getFolderName(),
            BTE.getEngine().getPluginConfig(),
            preset.getConfig(),
            bteWorldInfo,
            level,
            chunkAccess,
            bteGen
        );
    }

    @Override
    public CustomStructureCache getStructureCache(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof BTEFabricChunkGenerator bteGen)) {
            return null;
        }
        return bteGen.getStructureCache(level.getServer().getWorldPath(LevelResource.ROOT));
    }

    @Override
    public String getPresetFolderName(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof BTEFabricChunkGenerator bteGen)) {
            return null;
        }
        return bteGen.getPreset().getFolderName();
    }

    @Override
    public LocalNBTHelper createNBTHelper() {
        return new FabricNBTHelper();
    }

    @Override
    public int[] getWorldEditSelection(ServerPlayer player) throws ReflectiveOperationException {
        return WorldEditHelper.getSelection("com.sk89q.worldedit.fabric.FabricAdapter", ServerPlayer.class, player);
    }
}
