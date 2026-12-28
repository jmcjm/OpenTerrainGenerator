package io.github.jmcjm.bte.neoforge.events;

import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorsPayload;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import io.github.jmcjm.bte.neoforge.commands.NeoForgeCommandWorldAccessor;
import io.github.jmcjm.bte.neoforge.dimensions.NeoForgeDimensionHelper;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import io.github.jmcjm.bte.shared.distanthorizons.DistantHorizonsSupport;
import io.github.jmcjm.bte.neoforge.gen.BTENeoForgeChunkGenerator;
import io.github.jmcjm.bte.neoforge.portals.BTEAttachments;
import io.github.jmcjm.bte.neoforge.portals.BTEPlayerData;
import io.github.jmcjm.bte.shared.rules.PlayerVisits;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class NeoForgeEventHandler {
    private static DimensionManager dimensionManager;

    public static DimensionManager getDimensionManager() {
        return dimensionManager;
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        BTECommandRegistrar.register(event.getDispatcher(), new NeoForgeCommandWorldAccessor());
        BTELog.info("Registered BTE commands");
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        DistantHorizonsSupport.start();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        dimensionManager = new DimensionManager(new NeoForgeDimensionHelper());
        dimensionManager.initialize(event.getServer());
        BTECommandRegistrar.setDimensionManager(dimensionManager);
        BTELog.info("BTE Dimension Manager initialized");
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        if (dimensionManager != null) {
            dimensionManager.shutdown();
        }
        BiomeColorSync.clear();
        BTELog.info("Server stopping");
    }

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            if (dimensionManager != null) {
                dimensionManager.persistGameRules(serverLevel.dimension());
            }
            ChunkGenerator chunkGenerator = serverLevel.getChunkSource().getGenerator();
            if (chunkGenerator instanceof BTENeoForgeChunkGenerator bteGen) {
                BTELog.info(LogCategory.STRUCTURE_PLOTTING,
                    "Saving structure cache for world " + bteGen.getPreset().getFolderName());
                bteGen.saveStructureCache();
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.connection.hasChannel(BiomeColorsPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, BiomeColorSync.payload());
        }
    }

    @SubscribeEvent
    public static void onPlayerVisitStart(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) PlayerVisits.loggedIn(player);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) PlayerVisits.changedDimension(player);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) PlayerVisits.respawned(player, !event.isEndConquered());
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BTEPlayerData data = player.getData(BTEAttachments.BTE_PLAYER.get());
            data.tick();
        }
    }
}
