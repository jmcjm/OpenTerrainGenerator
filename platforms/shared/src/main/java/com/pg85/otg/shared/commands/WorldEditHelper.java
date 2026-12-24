package com.pg85.otg.shared.commands;

import com.pg85.otg.util.OTGLog;
import net.minecraft.server.level.ServerPlayer;

/** WorldEdit selection lookup via reflection, shared by Fabric and NeoForge with their own adapter class names. */
public class WorldEditHelper {

    public static boolean isWorldEditAvailable() {
        try {
            Class.forName("com.sk89q.worldedit.WorldEdit");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Tries each adapter class name in order; reflection avoids a compile-time WorldEdit dependency.
     * Returns [minX, minY, minZ, maxX, maxY, maxZ], or null without a selection or WorldEdit.
     */
    public static int[] getSelection(ServerPlayer player, String... adapterClassNames) {
        for (String adapterClassName : adapterClassNames) {
            int[] result = getSelectionReflective(player, adapterClassName);
            if (result != null) {
                return result;
            }
        }
        return null;
    }

    private static int[] getSelectionReflective(ServerPlayer player, String adapterClassName) {
        try {
            Class<?> adapterClass = Class.forName(adapterClassName);
            var adaptPlayerMethod = adapterClass.getMethod("adaptPlayer", ServerPlayer.class);
            return getSelection(adaptPlayerMethod.invoke(null, player));
        } catch (Exception e) {
            OTGLog.warn("Failed to get WorldEdit selection via {}: {}", adapterClassName, e.getMessage());
            return null;
        }
    }

    /**
     * The selection of a WorldEdit player object, which the platform's adapter created.
     * Returns [minX, minY, minZ, maxX, maxY, maxZ], or null without a selection.
     */
    public static int[] getSelection(Object wePlayer) {
        try {
            Object world = wePlayer.getClass().getMethod("getWorld").invoke(wePlayer);

            Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object worldEditInstance = worldEditClass.getMethod("getInstance").invoke(null);
            Object sessionManager = worldEditInstance.getClass().getMethod("getSessionManager").invoke(worldEditInstance);
            Object session = sessionManager.getClass().getMethod("get", Class.forName("com.sk89q.worldedit.session.SessionOwner"))
                .invoke(sessionManager, wePlayer);

            Object selection = session.getClass().getMethod("getSelection", Class.forName("com.sk89q.worldedit.world.World"))
                .invoke(session, world);
            if (selection == null) return null;

            Object min = selection.getClass().getMethod("getMinimumPoint").invoke(selection);
            Object max = selection.getClass().getMethod("getMaximumPoint").invoke(selection);

            Class<?> bv3Class = min.getClass();
            int minX = (int) bv3Class.getMethod("x").invoke(min);
            int minY = (int) bv3Class.getMethod("y").invoke(min);
            int minZ = (int) bv3Class.getMethod("z").invoke(min);
            int maxX = (int) bv3Class.getMethod("x").invoke(max);
            int maxY = (int) bv3Class.getMethod("y").invoke(max);
            int maxZ = (int) bv3Class.getMethod("z").invoke(max);

            return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
        } catch (Exception e) {
            OTGLog.warn("Failed to get the WorldEdit selection: {}", e.getMessage());
            return null;
        }
    }
}
