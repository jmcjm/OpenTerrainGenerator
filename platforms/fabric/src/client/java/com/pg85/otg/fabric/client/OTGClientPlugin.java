package com.pg85.otg.fabric.client;

import com.pg85.otg.shared.biome.colors.BiomeColorSync;
import com.pg85.otg.shared.biome.colors.BiomeColorsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class OTGClientPlugin implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(BiomeColorsPayload.TYPE, (payload, context) -> BiomeColorSync.receive(payload));
	}
}
