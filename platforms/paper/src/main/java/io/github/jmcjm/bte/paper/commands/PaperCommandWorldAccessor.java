package io.github.jmcjm.bte.paper.commands;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.paper.gen.PaperWorldGenRegion;
import io.github.jmcjm.bte.paper.gen.BTEPaperChunkGenerator;
import io.github.jmcjm.bte.paper.util.PaperNBTHelper;
import io.github.jmcjm.bte.shared.commands.CommandWorldAccessor;
import io.github.jmcjm.bte.shared.commands.WorldEditHelper;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.nbt.LocalNBTHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.bukkit.entity.Player;

public class PaperCommandWorldAccessor implements CommandWorldAccessor {
    @Override
    public LocalWorldGenRegion createCommandRegion(ServerLevel level, int chunkX, int chunkZ) {
        if (!(level.getChunkSource().getGenerator() instanceof BTEPaperChunkGenerator bteGen)) {
            return null;
        }
        var preset = bteGen.getPreset();
        var bteWorldInfo = bteGen.getBteWorldInfo();
        var chunkAccess = level.getChunk(chunkX, chunkZ);
        return new PaperWorldGenRegion(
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
        if (!(level.getChunkSource().getGenerator() instanceof BTEPaperChunkGenerator bteGen)) {
            return null;
        }
        return bteGen.getStructureCache(level.getServer().getWorldPath(LevelResource.ROOT));
    }

    @Override
    public String getPresetFolderName(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof BTEPaperChunkGenerator bteGen)) {
            return null;
        }
        return bteGen.getPreset().getFolderName();
    }

    @Override
    public LocalNBTHelper createNBTHelper() {
        return new PaperNBTHelper();
    }

    @Override
    public int[] getWorldEditSelection(ServerPlayer player) throws ReflectiveOperationException {
        return WorldEditHelper.getSelection("com.sk89q.worldedit.bukkit.BukkitAdapter", Player.class, player.getBukkitEntity());
    }
}
