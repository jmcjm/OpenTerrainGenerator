package io.github.jmcjm.bte.paper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.github.jmcjm.bte.shared.rules.DimensionRulesManager;
import net.minecraft.server.MinecraftServer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/** The {@code DimensionRules} on Paper, where events take the place of the mod's mixins. */
final class PaperDimensionRules implements Listener {

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        DimensionRulesManager.tick(MinecraftServer.getServer());
    }
}
