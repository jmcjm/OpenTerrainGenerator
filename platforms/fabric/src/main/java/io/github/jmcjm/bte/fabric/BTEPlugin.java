package io.github.jmcjm.bte.fabric;

import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorsPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.fabric.commands.FabricCommandWorldAccessor;
import io.github.jmcjm.bte.fabric.dimensions.FabricDimensionHelper;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import io.github.jmcjm.bte.shared.distanthorizons.DistantHorizonsSupport;
import io.github.jmcjm.bte.fabric.portals.FabricPortalBlocks;
import io.github.jmcjm.bte.fabric.portals.PortalIgnitionHandler;
import io.github.jmcjm.bte.fabric.events.WorldSaveCallback;
import io.github.jmcjm.bte.fabric.gen.BTEFabricChunkGenerator;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.rules.PlayerVisits;
import io.github.jmcjm.bte.shared.util.BTELogger;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.BTEVersion;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.level.chunk.ChunkGenerator;

@SuppressWarnings("unused")
public class BTEPlugin implements ModInitializer {
	private static DimensionManager dimensionManager;

	public static DimensionManager getDimensionManager() {
		return dimensionManager;
	}

	@Override
	public void onInitialize() {
		BTELog.setLogger(new BTELogger());
		BTELog.info("BTE Engine starting, version {}", BTEVersion.NAME);
		BTEMaterialReader.set(new SharedMaterialReader());
		BTE.startEngine(new FabricEngine());

		registerWorldSave();
		registerCommands();
		registerServerEvents();
		registerPortals();
		registerPlayerVisits();
		registerBiomeColors();

		BTELog.info("BTE Engine started");
	}

	void registerWorldSave() {
		WorldSaveCallback.EVENT.register((serverLevel) -> {
			if (dimensionManager != null) {
				dimensionManager.persistGameRules(serverLevel.dimension());
			}
			ChunkGenerator chunkGenerator = serverLevel.getChunkSource().getGenerator();
			if (chunkGenerator instanceof BTEFabricChunkGenerator fabricChunkGenerator) {
				BTELog.info(LogCategory.STRUCTURE_PLOTTING, "Saving structure cache for world {}", fabricChunkGenerator.getPreset().getFolderName());
				fabricChunkGenerator.saveStructureCache();
			}
		});
	}

	void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			BTECommandRegistrar.register(dispatcher, new FabricCommandWorldAccessor());
			BTELog.info("Registered BTE commands");
		});
	}

	void registerServerEvents() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> DistantHorizonsSupport.start());

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			dimensionManager = new DimensionManager(new FabricDimensionHelper());
			dimensionManager.initialize(server);
			BTECommandRegistrar.setDimensionManager(dimensionManager);
			BTELog.info("BTE Dimension Manager initialized");
		});

		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (dimensionManager != null) {
				dimensionManager.shutdown();
			}
			BiomeColorSync.clear();
			BTELog.info("Server stopping");
		});
	}

	void registerPlayerVisits() {
		ServerPlayerEvents.JOIN.register(PlayerVisits::loggedIn);
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> PlayerVisits.changedDimension(player));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> PlayerVisits.respawned(newPlayer, !alive));
	}

	void registerBiomeColors() {
		PayloadTypeRegistry.clientboundPlay().register(BiomeColorsPayload.TYPE, BiomeColorsPayload.CODEC);
		// Only a client with BTE has the channel; a vanilla client gets nothing and keeps vanilla colours.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler, BiomeColorsPayload.TYPE)) {
				sender.sendPacket(BiomeColorSync.payload());
			}
		});
	}

	void registerPortals() {
		FabricPortalBlocks.register();
		PortalIgnitionHandler.register();
		BTELog.info("BTE Portal blocks and ignition handler registered");
	}
}
