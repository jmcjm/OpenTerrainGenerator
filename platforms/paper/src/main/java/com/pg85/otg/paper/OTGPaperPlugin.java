package com.pg85.otg.paper;

import com.pg85.otg.paper.dimensions.PaperDimensionHelper;
import com.pg85.otg.paper.gen.SaplingListener;
import com.pg85.otg.paper.portals.DragonFightPortals;
import com.pg85.otg.paper.portals.PaperPortals;
import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.dimensions.DimensionManager;
import com.pg85.otg.shared.dimensions.DimensionRespawn;
import com.pg85.otg.shared.dimensions.FixedSpawnPoint;
import com.pg85.otg.shared.gen.SharedOTGChunkGenerator;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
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
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldSaveEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** The part of OTG that follows the running server; {@link OTGBootstrap} has already registered the generator. */
public final class OTGPaperPlugin extends JavaPlugin implements Listener {
    private DimensionManager dimensionManager;
    private PaperPortals portals;
    private final Set<ResourceKey<Level>> newLevels = new HashSet<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new DragonFightPortals(this), this);
        getServer().getPluginManager().registerEvents(new SaplingListener(), this);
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

    /** Paper announces a world before it searches for the spawn point of a new one, and again once that is done. */
    @EventHandler
    public void onWorldInit(WorldInitEvent event) {
        ServerLevel level = ((CraftWorld) event.getWorld()).getHandle();
        if (!level.serverLevelData.isInitialized()) {
            this.newLevels.add(level.dimension());
        }
    }

    /** {@code FixedSpawnPoint}: a new world gets the spawn point of its preset. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldLoad(WorldLoadEvent event) {
        ServerLevel level = ((CraftWorld) event.getWorld()).getHandle();
        if (!this.newLevels.remove(level.dimension())) {
            return;
        }
        LevelData.RespawnData spawn = FixedSpawnPoint.forNewWorld(level);
        if (spawn != null) {
            level.serverLevelData.setSpawn(spawn);
            level.getServer().updateEffectiveRespawnData();
        }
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
        loadRemainingClasses();
    }

    /**
     * Paper closes the plugin jar right after {@link #onDisable()}, but OTG is needed until the server exits: chunks
     * still generate, and Minecraft still searches the positions of the strongholds on its own threads. That work
     * cannot be cut short without wrong structures in the saved chunks. A class it needs for the first time could no
     * longer be loaded, such as the one Caffeine uses when a cache overflows, and Caffeine then tries again without end.
     */
    private void loadRemainingClasses() {
        try (JarFile jar = new JarFile(getFile())) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                if (!name.startsWith("com/pg85/") || !name.endsWith(".class")) {
                    continue;
                }
                try {
                    Class.forName(name.substring(0, name.length() - ".class".length()).replace('/', '.'), false, getClassLoader());
                } catch (ClassNotFoundException | LinkageError ignored) {
                    // A class that cannot be loaded now could not be loaded later either.
                }
            }
        } catch (IOException e) {
            OTGLog.warn("Could not read the classes of the plugin before Paper closes it: {}", e);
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
        // Every other reason, such as the exit portal of a dragon fight, leaves the dimension.
        if (event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.DEATH || player.getRespawnConfig() != null || !DimensionRespawn.staysIn(level)) {
            return;
        }
        LevelData.RespawnData respawn = FixedSpawnPoint.arrivalPoint(level);
        Vec3 position = Vec3.atBottomCenterOf(player.adjustSpawnLocation(level, respawn.pos()));
        event.setRespawnLocation(new Location(level.getWorld(), position.x, position.y, position.z, respawn.yaw(), respawn.pitch()));
    }
}
