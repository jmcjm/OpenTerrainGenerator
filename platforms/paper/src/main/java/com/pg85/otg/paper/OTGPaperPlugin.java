package com.pg85.otg.paper;

import com.pg85.otg.paper.dimensions.PaperDimensionHelper;
import com.pg85.otg.paper.portals.PaperPortals;
import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.dimensions.DimensionManager;
import com.pg85.otg.shared.dimensions.DimensionRespawn;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Location;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.event.world.WorldSaveEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** The part of OTG that follows the running server; {@link OTGBootstrap} has already registered the generator. */
public final class OTGPaperPlugin extends JavaPlugin implements Listener {
    private DimensionManager dimensionManager;
    private PaperPortals portals;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }
        this.dimensionManager = new DimensionManager(new PaperDimensionHelper());
        this.dimensionManager.initialize(MinecraftServer.getServer());
        OTGCommandRegistrar.setDimensionManager(this.dimensionManager);
        OTGLog.info("OTG Dimension Manager initialized");
        this.portals = new PaperPortals(this, MinecraftServer.getServer());
    }

    @EventHandler
    public void onWorldSave(WorldSaveEvent event) {
        save(((CraftWorld) event.getWorld()).getHandle());
    }

    // Paper disables plugins before it saves the worlds on shutdown, so OTG saves its own data here. Chunks still
    // generate at that point, and FinalStructureSave saves the structures they add.
    @Override
    public void onDisable() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            server.getAllLevels().forEach(this::save);
            FinalStructureSave.schedule(server);
        }
        if (this.portals != null) {
            this.portals.savePortalTimes();
            this.portals = null;
        }
        if (this.dimensionManager != null) {
            this.dimensionManager.shutdown();
            OTGCommandRegistrar.setDimensionManager(null);
            this.dimensionManager = null;
        }
    }

    private void save(ServerLevel level) {
        if (this.dimensionManager != null) {
            this.dimensionManager.persistGameRules(level.dimension());
        }
        if (level.getChunkSource().getGenerator() instanceof SharedOTGChunkGenerator generator) {
            OTGLog.info(LogCategory.STRUCTURE_PLOTTING, "Saving structure cache for world {}", generator.getPreset().getFolderName());
            generator.saveStructureCache();
        }
    }

    /** {@code RespawnInDimension}: a player without a respawn point of their own stays in the dimension they died in. */
    @EventHandler(priority = EventPriority.LOW)
    public void onRespawn(PlayerRespawnEvent event) {
        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        ServerLevel level = player.level();
        if (player.getRespawnConfig() != null || !DimensionRespawn.staysIn(level)) {
            return;
        }
        LevelData.RespawnData respawn = level.getRespawnData();
        Vec3 position = Vec3.atBottomCenterOf(player.adjustSpawnLocation(level, respawn.pos()));
        event.setRespawnLocation(new Location(level.getWorld(), position.x, position.y, position.z, respawn.yaw(), respawn.pitch()));
    }
}
