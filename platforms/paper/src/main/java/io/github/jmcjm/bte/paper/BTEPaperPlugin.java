package io.github.jmcjm.bte.paper;

import io.github.jmcjm.bte.paper.dimensions.PaperDimensionHelper;
import io.github.jmcjm.bte.paper.gen.SaplingListener;
import io.github.jmcjm.bte.paper.portals.DragonFightPortals;
import io.github.jmcjm.bte.paper.portals.PaperPortals;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import io.github.jmcjm.bte.shared.dimensions.DimensionRespawn;
import io.github.jmcjm.bte.shared.dimensions.FixedSpawnPoint;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ServerClockManager;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** The part of BTE that follows the running server; {@link BTEBootstrap} has already registered the generator. */
public final class BTEPaperPlugin extends JavaPlugin implements Listener {
    private DimensionManager dimensionManager;
    private PaperPortals portals;
    private final Set<ResourceKey<Level>> newLevels = new HashSet<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new DragonFightPortals(this), this);
        getServer().getPluginManager().registerEvents(new SaplingListener(), this);
        getServer().getPluginManager().registerEvents(new PaperDimensionRules(this), this);
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (event.getType() != ServerLoadEvent.LoadType.STARTUP) {
            return;
        }
        this.dimensionManager = new DimensionManager(new PaperDimensionHelper());
        this.dimensionManager.initialize(MinecraftServer.getServer());
        BTECommandRegistrar.setDimensionManager(this.dimensionManager);
        BTELog.info("BTE Dimension Manager initialized");
        this.portals = new PaperPortals(this, MinecraftServer.getServer());
    }

    /** Paper announces a world before it searches for the spawn point of a new one, and again once that is done. */
    @EventHandler
    public void onWorldInit(WorldInitEvent event) {
        ServerLevel level = ((CraftWorld) event.getWorld()).getHandle();
        if (!level.serverLevelData.isInitialized()) {
            this.newLevels.add(level.dimension());
        }
        startWithTimeOfOverworld(level);
    }

    /** A BTE dimension that a datapack adds to an older world. Paper would start it at 0. */
    private static void startWithTimeOfOverworld(ServerLevel level) {
        Path data = level.getServer().storageSource.getDimensionPath(level.dimension()).resolve("data");
        if (level.dimension() == Level.OVERWORLD || !GameInternals.hasTimePerDimension()
                || !(level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator)
                || Files.exists(ServerClockManager.TYPE.id().withSuffix(".dat").resolveAgainst(data))) {
            return;
        }
        level.getServer().overworld().clockManager().packState().clocks()
                .forEach((definition, state) -> level.clockManager().getInstance(definition).loadFrom(state));
        level.clockManager().setDirty();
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

    // Paper disables plugins before it saves the worlds on shutdown, so BTE saves its own data here. Chunks still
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
            BTECommandRegistrar.setDimensionManager(null);
            this.dimensionManager = null;
        }
        loadRemainingClasses();
    }

    /**
     * Paper closes the plugin jar right after {@link #onDisable()}, but BTE is needed until the server exits: chunks
     * still generate, and Minecraft still searches the positions of the strongholds on its own threads. That work
     * cannot be cut short without wrong structures in the saved chunks. A class it needs for the first time could no
     * longer be loaded, such as the one Caffeine uses when a cache overflows, and Caffeine then tries again without end.
     */
    private void loadRemainingClasses() {
        try (JarFile jar = new JarFile(getFile())) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                if (!name.startsWith("io/github/jmcjm/bte/") || !name.endsWith(".class")) {
                    continue;
                }
                try {
                    Class.forName(name.substring(0, name.length() - ".class".length()).replace('/', '.'), false, getClassLoader());
                } catch (ClassNotFoundException | LinkageError ignored) {
                    // A class that cannot be loaded now could not be loaded later either.
                }
            }
        } catch (IOException e) {
            BTELog.warn("Could not read the classes of the plugin before Paper closes it: {}", e);
        }
    }

    private void save(ServerLevel level) {
        if (this.dimensionManager != null) {
            this.dimensionManager.persistGameRules(level.dimension());
        }
        if (level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator) {
            BTELog.info(LogCategory.STRUCTURE_PLOTTING, "Saving structure cache for world {}", generator.getPreset().getFolderName());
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
