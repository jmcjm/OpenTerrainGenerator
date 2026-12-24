package com.pg85.otg.paper.commands;

import com.pg85.otg.OTG;
import com.pg85.otg.customobject.structures.CustomStructureCache;
import com.pg85.otg.paper.gen.PaperWorldGenRegion;
import com.pg85.otg.paper.gen.OTGPaperChunkGenerator;
import com.pg85.otg.paper.util.PaperNBTHelper;
import com.pg85.otg.shared.commands.CommandWorldAccessor;
import com.pg85.otg.shared.commands.WorldEditHelper;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.gen.LocalWorldGenRegion;
import com.pg85.otg.util.nbt.LocalNBTHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.bukkit.entity.Player;

public class PaperCommandWorldAccessor implements CommandWorldAccessor {
    @Override
    public LocalWorldGenRegion createCommandRegion(ServerLevel level, int chunkX, int chunkZ) {
        if (!(level.getChunkSource().getGenerator() instanceof OTGPaperChunkGenerator otgGen)) {
            return null;
        }
        var preset = otgGen.getPreset();
        var otgWorldInfo = otgGen.getOtgWorldInfo();
        var chunkAccess = level.getChunk(chunkX, chunkZ);
        return new PaperWorldGenRegion(
            preset.getFolderName(),
            OTG.getEngine().getPluginConfig(),
            preset.getConfig(),
            otgWorldInfo,
            level,
            chunkAccess,
            otgGen
        );
    }

    @Override
    public CustomStructureCache getStructureCache(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof OTGPaperChunkGenerator otgGen)) {
            return null;
        }
        return otgGen.getStructureCache(level.getServer().getWorldPath(LevelResource.ROOT));
    }

    @Override
    public String getPresetFolderName(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof OTGPaperChunkGenerator otgGen)) {
            return null;
        }
        return otgGen.getPreset().getFolderName();
    }

    @Override
    public LocalNBTHelper createNBTHelper() {
        return new PaperNBTHelper();
    }

    @Override
    public int[] getWorldEditSelection(ServerPlayer player) {
        if (!WorldEditHelper.isWorldEditAvailable()) {
            return null;
        }
        try {
            Object wePlayer = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter")
                    .getMethod("adapt", Player.class).invoke(null, player.getBukkitEntity());
            return WorldEditHelper.getSelection(wePlayer);
        } catch (ReflectiveOperationException e) {
            OTGLog.warn("Failed to reach WorldEdit's Bukkit adapter: {}", e.toString());
            return null;
        }
    }
}
