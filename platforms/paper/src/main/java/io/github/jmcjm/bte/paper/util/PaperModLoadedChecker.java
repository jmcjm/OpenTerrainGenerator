package io.github.jmcjm.bte.paper.util;

import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.papermc.paper.plugin.entrypoint.Entrypoint;
import io.papermc.paper.plugin.entrypoint.LaunchEntryPointHandler;
import io.papermc.paper.plugin.provider.PluginProvider;

/** Answers for plugins; presets are read before Bukkit's plugin manager exists, so this asks Paper's plugin loader. */
public class PaperModLoadedChecker implements IModLoadedChecker {
    @Override
    public boolean isModLoaded(String mod) {
        if (mod.equalsIgnoreCase("minecraft")) {
            return true;
        }
        for (PluginProvider<?> provider : LaunchEntryPointHandler.INSTANCE.get(Entrypoint.PLUGIN).getRegisteredProviders()) {
            if (provider.getMeta().getName().equalsIgnoreCase(mod)) {
                return true;
            }
        }
        return false;
    }
}
