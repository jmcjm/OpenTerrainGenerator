package io.github.jmcjm.bte.shared.commands;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** WorldEdit selection lookup via reflection: WorldEdit is optional and not on the compile classpath. */
public class WorldEditHelper {

    private static final String PACKAGE = "com.sk89q.worldedit.";

    public static boolean isWorldEditAvailable() {
        try {
            Class.forName(PACKAGE + "WorldEdit", false, WorldEditHelper.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * The selection of a player in the world they are in, as [minX, minY, minZ, maxX, maxY, maxZ], or null without one.
     *
     * @param adapterClassName WorldEdit's adapter class of the platform
     * @param playerClass      the player class of the platform, which the adapter takes
     * @throws ReflectiveOperationException if this version of WorldEdit has a different API, or failed itself
     */
    public static <P> int[] getSelection(String adapterClassName, Class<P> playerClass, P player) throws ReflectiveOperationException {
        Class<?> adapterClass = Class.forName(adapterClassName);
        Method adaptPlayer = findPlayerAdapter(adapterClass, playerClass);
        Object adapter = Modifier.isStatic(adaptPlayer.getModifiers()) ? null : findInstanceGetter(adapterClass).invoke(null);
        Object wePlayer = adaptPlayer.invoke(adapter, player);

        Object world = call("entity.Player", "getWorld", wePlayer);
        Object worldEdit = call("WorldEdit", "getInstance", null);
        Object sessionManager = call("WorldEdit", "getSessionManager", worldEdit);
        Object session = Class.forName(PACKAGE + "session.SessionManager")
            .getMethod("get", Class.forName(PACKAGE + "session.SessionOwner")).invoke(sessionManager, wePlayer);

        Object region;
        try {
            region = Class.forName(PACKAGE + "LocalSession")
                .getMethod("getSelection", Class.forName(PACKAGE + "world.World")).invoke(session, world);
        } catch (InvocationTargetException e) {
            // Nothing selected, only one corner set, or selected in another world
            if (Class.forName(PACKAGE + "IncompleteRegionException").isInstance(e.getCause())) return null;
            throw e;
        }

        Object min = call("regions.Region", "getMinimumPoint", region);
        Object max = call("regions.Region", "getMaximumPoint", region);
        return new int[]{
            coordinate(min, "x"), coordinate(min, "y"), coordinate(min, "z"),
            coordinate(max, "x"), coordinate(max, "y"), coordinate(max, "z")
        };
    }

    /**
     * The method that turns a player of the platform into one of WorldEdit. Found by its types, because WorldEdit
     * changes the name and form: static adaptPlayer up to Minecraft 1.21, get().fromNativePlayer from 26.1 on.
     */
    static Method findPlayerAdapter(Class<?> adapterClass, Class<?> playerClass) throws ReflectiveOperationException {
        Class<?> wePlayerClass = Class.forName(PACKAGE + "entity.Player");
        for (Method method : adapterClass.getMethods()) {
            if (method.getParameterCount() == 1 && method.getParameterTypes()[0] == playerClass
                && wePlayerClass.isAssignableFrom(method.getReturnType())) {
                return method;
            }
        }
        throw new NoSuchMethodException(adapterClass.getName() + " has no method that adapts a " + playerClass.getName());
    }

    static Method findInstanceGetter(Class<?> adapterClass) throws NoSuchMethodException {
        for (Method method : adapterClass.getMethods()) {
            if (Modifier.isStatic(method.getModifiers()) && method.getParameterCount() == 0
                && method.getReturnType() == adapterClass) {
                return method;
            }
        }
        throw new NoSuchMethodException(adapterClass.getName() + " has no static method that returns its instance");
    }

    private static Object call(String className, String method, Object target) throws ReflectiveOperationException {
        return Class.forName(PACKAGE + className).getMethod(method).invoke(target);
    }

    private static int coordinate(Object blockVector, String axis) throws ReflectiveOperationException {
        return (int) Class.forName(PACKAGE + "math.BlockVector3").getMethod(axis).invoke(blockVector);
    }
}
