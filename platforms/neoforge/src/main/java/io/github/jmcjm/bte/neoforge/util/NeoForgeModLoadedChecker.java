package io.github.jmcjm.bte.neoforge.util;

import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import net.neoforged.fml.ModList;

public class NeoForgeModLoadedChecker implements IModLoadedChecker {
    @Override
    public boolean isModLoaded(String mod) {
        return ModList.get().isLoaded(mod);
    }
}
