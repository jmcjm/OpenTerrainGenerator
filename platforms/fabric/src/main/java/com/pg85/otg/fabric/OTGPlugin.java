package com.pg85.otg.fabric;

import com.pg85.otg.shared.biome.colors.BiomeColorSync;
import com.pg85.otg.shared.biome.colors.BiomeColorsPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.pg85.otg.OTG;
import com.pg85.otg.fabric.commands.FabricCommandWorldAccessor;
import com.pg85.otg.fabric.dimensions.FabricDimensionHelper;
import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.dimensions.DimensionManager;
import com.pg85.otg.shared.distanthorizons.DistantHorizonsSupport;
import com.pg85.otg.fabric.portals.FabricPortalBlocks;
import com.pg85.otg.fabric.portals.PortalIgnitionHandler;
import com.pg85.otg.fabric.events.WorldSaveCallback;
import com.pg85.otg.fabric.gen.OTGFabricChunkGenerator;
import com.pg85.otg.shared.materials.SharedMaterialReader;
import com.pg85.otg.shared.util.OTGLogger;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.OTGMaterialReader;
import com.pg85.otg.util.logging.LogCategory;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.level.chunk.ChunkGenerator;

@SuppressWarnings("unused")
public class OTGPlugin implements ModInitializer {
	private static DimensionManager dimensionManager;

	public static DimensionManager getDimensionManager() {
		return dimensionManager;
	}

	@Override
	public void onInitialize() {
		OTGLog.setLogger(new OTGLogger());
		OTGLog.info("OTG Engine starting");
		OTGMaterialReader.set(new SharedMaterialReader());
		OTG.startEngine(new FabricEngine());

		registerWorldSave();
		registerCommands();
		registerServerEvents();
		registerPortals();
		registerBiomeColors();

		OTGLog.info("OTG Engine started");
	}

	void registerWorldSave() {
		WorldSaveCallback.EVENT.register((serverLevel) -> {
			if (dimensionManager != null) {
				dimensionManager.persistGameRules(serverLevel.dimension());
			}
			ChunkGenerator chunkGenerator = serverLevel.getChunkSource().getGenerator();
			if (chunkGenerator instanceof OTGFabricChunkGenerator fabricChunkGenerator) {
				OTGLog.info(LogCategory.STRUCTURE_PLOTTING, "Saving structure cache for world {}", fabricChunkGenerator.getPreset().getFolderName());
				fabricChunkGenerator.saveStructureCache();
			}
		});
	}

	void registerCommands() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			OTGCommandRegistrar.register(dispatcher, new FabricCommandWorldAccessor());
			OTGLog.info("Registered OTG commands");
		});
	}

	void registerServerEvents() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> DistantHorizonsSupport.start());

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			dimensionManager = new DimensionManager(new FabricDimensionHelper());
			dimensionManager.initialize(server);
			OTGCommandRegistrar.setDimensionManager(dimensionManager);
			OTGLog.info("OTG Dimension Manager initialized");
		});

		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			if (dimensionManager != null) {
				dimensionManager.shutdown();
			}
			BiomeColorSync.clear();
			OTGLog.info("Server stopping");
		});
	}

	void registerBiomeColors() {
		PayloadTypeRegistry.clientboundPlay().register(BiomeColorsPayload.TYPE, BiomeColorsPayload.CODEC);
		// Only a client with OTG has the channel; a vanilla client gets nothing and keeps vanilla colours.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (ServerPlayNetworking.canSend(handler, BiomeColorsPayload.TYPE)) {
				sender.sendPacket(BiomeColorSync.payload());
			}
		});
	}

	void registerPortals() {
		FabricPortalBlocks.register();
		PortalIgnitionHandler.register();
		OTGLog.info("OTG Portal blocks and ignition handler registered");
	}
}
