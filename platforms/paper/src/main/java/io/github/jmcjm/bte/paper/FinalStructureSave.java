package io.github.jmcjm.bte.paper;

import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Saves the structure data once more at the end of a shutdown. On Paper chunks keep generating after the plugins are
 * disabled, until the server closes their level, and no event reaches a plugin after that. The data storage of the
 * server is saved after all levels are closed and asks each of its entries whether it is dirty. This entry uses the
 * question to save the structures, and never writes a file of its own.
 */
final class FinalStructureSave extends SavedData {
    private static final SavedDataType<FinalStructureSave> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "final_structure_save"),
            () -> new FinalStructureSave(null), MapCodec.unitCodec(() -> new FinalStructureSave(null)), DataFixTypes.NONE);

    private final MinecraftServer server;

    private FinalStructureSave(MinecraftServer server) {
        this.server = server;
    }

    static void schedule(MinecraftServer server) {
        server.getDataStorage().set(TYPE, new FinalStructureSave(server));
    }

    @Override
    public boolean isDirty() {
        for (ServerLevel level : this.server.getAllLevels()) {
            if (level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator) {
                try {
                    generator.saveStructureCache();
                } catch (RuntimeException | LinkageError e) {
                    BTELog.error("Could not save the structure data of {}: {}", level.dimension().identifier(), e);
                }
            }
        }
        return false;
    }
}
