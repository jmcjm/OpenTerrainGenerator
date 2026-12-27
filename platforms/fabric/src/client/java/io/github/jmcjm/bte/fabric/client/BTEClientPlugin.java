package io.github.jmcjm.bte.fabric.client;

import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorsPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class BTEClientPlugin implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(BiomeColorsPayload.TYPE, (payload, context) -> BiomeColorSync.receive(payload));
	}
}
