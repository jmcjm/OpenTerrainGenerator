package com.pg85.otg.neoforge;

import com.pg85.otg.shared.biome.colors.BiomeColorSync;
import com.pg85.otg.shared.biome.colors.BiomeColorsPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import com.pg85.otg.OTG;
import com.pg85.otg.neoforge.events.NeoForgeEventHandler;
import com.pg85.otg.shared.materials.SharedMaterialReader;
import com.pg85.otg.neoforge.portals.NeoForgePortalBlocks;
import com.pg85.otg.neoforge.portals.OTGAttachments;
import com.pg85.otg.neoforge.portals.PortalIgnitionHandler;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.OTGMaterialReader;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod("otg")
public class OTGPlugin {
    private static NeoForgeEventHandler eventHandler;

    public OTGPlugin(IEventBus modBus) {
        OTGLog.setLogger(new com.pg85.otg.shared.util.OTGLogger());
        OTGLog.info("OTG Engine starting");
        OTGMaterialReader.set(new SharedMaterialReader());
        OTG.startEngine(new NeoForgeEngine());

        OTGAttachments.ATTACHMENT_TYPES.register(modBus);

        NeoForgePortalBlocks.register(modBus);
        NeoForgePortalBlocks.initSharedCallbacks();

        NeoForge.EVENT_BUS.register(NeoForgeEventHandler.class);
        NeoForge.EVENT_BUS.register(PortalIgnitionHandler.class);
        modBus.addListener(OTGPlugin::registerPayloads);

        OTGLog.info("OTG Engine started");
    }

    // Optional: a vanilla client or a server without OTG has no such channel, and nobody is kicked for it.
    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(BiomeColorsPayload.TYPE, BiomeColorsPayload.CODEC,
            (payload, context) -> BiomeColorSync.receive(payload));
    }

    public static NeoForgeEventHandler getEventHandler() {
        return eventHandler;
    }

    public static com.pg85.otg.shared.dimensions.DimensionManager getDimensionManager() {
        return NeoForgeEventHandler.getDimensionManager();
    }
}
