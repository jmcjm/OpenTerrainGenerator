package io.github.jmcjm.bte.shared.distanthorizons;

import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.DhApiEventRegister;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiLevelLoadEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import net.minecraft.server.level.ServerLevel;

/** Gives every BTE dimension that Distant Horizons loads BTE's generator for distant terrain. */
final class LevelLoadListener extends DhApiLevelLoadEvent {
    private LevelLoadListener() {}

    static void register() {
        check(DhApiEventRegister.on(DhApiLevelLoadEvent.class, new LevelLoadListener()));
    }

    @Override
    public void onLevelLoad(DhApiEventParam<EventParam> event) {
        IDhApiLevelWrapper wrapper = event.value.levelWrapper;
        if (!(wrapper.getWrappedMcObject() instanceof ServerLevel level)
                || !(level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator)) {
            return;
        }
        String dimension = level.dimension().identifier().toString();
        try {
            DhChunkPath.check();
            check(DhApi.worldGenOverrides.registerWorldGeneratorOverride(wrapper, new BteLodGenerator(wrapper, level, generator, dimension)));
            BTELog.info(LogCategory.MAIN, "OTG draws the distant terrain of {} for Distant Horizons {}", dimension, DhApi.getModVersion());
        } catch (Exception | LinkageError e) {
            DistantHorizonsSupport.logOff(dimension, e);
        }
    }

    private static void check(DhApiResult<Void> result) {
        if (!result.success) {
            throw new IllegalStateException(result.message);
        }
    }
}
