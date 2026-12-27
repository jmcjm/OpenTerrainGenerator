package io.github.jmcjm.bte.fabric.portals;

import io.github.jmcjm.bte.shared.portals.SharedPortalIgnitionHandler;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

public class PortalIgnitionHandler {

    public static void register() {
        UseBlockCallback.EVENT.register(SharedPortalIgnitionHandler::onUseBlock);
    }
}
