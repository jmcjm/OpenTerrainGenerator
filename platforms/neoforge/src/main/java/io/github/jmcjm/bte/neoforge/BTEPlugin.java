package io.github.jmcjm.bte.neoforge;

import io.github.jmcjm.bte.shared.biome.colors.BiomeColorSync;
import io.github.jmcjm.bte.shared.biome.colors.BiomeColorsPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.neoforge.events.NeoForgeEventHandler;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.neoforge.portals.NeoForgePortalBlocks;
import io.github.jmcjm.bte.neoforge.portals.BTEAttachments;
import io.github.jmcjm.bte.neoforge.portals.PortalIgnitionHandler;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.BTEVersion;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod("bte")
public class BTEPlugin {
    public BTEPlugin(IEventBus modBus) {
        BTELog.setLogger(new io.github.jmcjm.bte.shared.util.BTELogger());
        BTELog.info("BTE Engine starting, version {}", BTEVersion.NAME);
        BTEMaterialReader.set(new SharedMaterialReader());
        BTE.startEngine(new NeoForgeEngine());

        BTEAttachments.ATTACHMENT_TYPES.register(modBus);

        NeoForgePortalBlocks.register(modBus);
        NeoForgePortalBlocks.initSharedCallbacks();

        NeoForge.EVENT_BUS.register(NeoForgeEventHandler.class);
        NeoForge.EVENT_BUS.register(PortalIgnitionHandler.class);
        modBus.addListener(BTEPlugin::registerPayloads);

        BTELog.info("BTE Engine started");
    }

    // Optional: a vanilla client or a server without BTE has no such channel, and nobody is kicked for it.
    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(BiomeColorsPayload.TYPE, BiomeColorsPayload.CODEC,
            (payload, context) -> BiomeColorSync.receive(payload));
    }

    public static io.github.jmcjm.bte.shared.dimensions.DimensionManager getDimensionManager() {
        return NeoForgeEventHandler.getDimensionManager();
    }
}
