package com.pg85.otg.shared.distanthorizons;

import com.pg85.otg.OTG;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;

/**
 * Entry point of OTG's own distant terrain for Distant Horizons, and the only class of this package that the rest of
 * OTG may use. It names no class of Distant Horizons itself, so it loads without that mod.
 */
public final class DistantHorizonsSupport {
    private static final String MOD_ID = "distanthorizons";
    private static boolean started;

    private DistantHorizonsSupport() {}

    /** Called on every server start, before the first level is loaded. */
    public static synchronized void start() {
        if (started || !OTG.getEngine().getModLoadedChecker().isModLoaded(MOD_ID)) {
            return;
        }
        if (!OTG.getEngine().getPluginConfig().getDistantHorizonsTerrain()) {
            OTGLog.info(LogCategory.MAIN, "DistantHorizonsTerrain is false: Distant Horizons draws OTG dimensions by itself");
            return;
        }
        try {
            LevelLoadListener.register();
            started = true;
        } catch (Exception | LinkageError e) {
            logOff("all dimensions", e);
        }
    }

    /** The one line that says why Distant Horizons is on its own again. */
    static void logOff(String dimension, Throwable reason) {
        StackTraceElement[] trace = reason.getStackTrace();
        OTGLog.warn(LogCategory.MAIN, "OTG's distant terrain is off for {}, Distant Horizons goes on by itself: {} (at {})",
                dimension, reason.toString(), trace.length > 0 ? trace[0].toString() : "an unknown place");
    }
}
