package io.github.jmcjm.bte.fabric.util;

import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import net.fabricmc.loader.api.FabricLoader;

public class FabricModLoadedChecker implements IModLoadedChecker {
    @Override
    public boolean isModLoaded(String mod) {
        return FabricLoader.getInstance().isModLoaded(mod);
    }
}
