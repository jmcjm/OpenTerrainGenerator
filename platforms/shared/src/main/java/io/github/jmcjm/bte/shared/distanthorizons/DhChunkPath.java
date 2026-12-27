package io.github.jmcjm.bte.shared.distanthorizons;

import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.core.api.internal.SharedApi;
import com.seibel.distanthorizons.core.generation.DhWorldGenerator;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;

/**
 * Distant Horizons' own generator, which makes the finest level of detail from real chunk generation and takes over
 * when BTE's is switched off. The API has no way to ask for it, so this is the one place that uses classes outside the
 * API, all of which can change with any version.
 */
final class DhChunkPath {
    private DhChunkPath() {}

    /** Fails if this version of Distant Horizons no longer has what {@link #create} needs. */
    static void check() throws ReflectiveOperationException {
        DhWorldGenerator.class.getConstructor(IDhServerLevel.class);
        Class<?> world = SharedApi.class.getMethod("tryGetDhServerWorld").getReturnType();
        world.getMethod("getLevel", ILevelWrapper.class);
    }

    /** Only works once Distant Horizons has finished loading the level. */
    static IDhApiWorldGenerator create(IDhApiLevelWrapper wrapper) {
        IDhServerLevel level = (IDhServerLevel) SharedApi.tryGetDhServerWorld().getLevel((ILevelWrapper) wrapper);
        return new DhWorldGenerator(level);
    }
}
