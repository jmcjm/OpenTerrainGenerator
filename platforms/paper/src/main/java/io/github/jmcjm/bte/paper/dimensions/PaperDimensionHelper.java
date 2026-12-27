package io.github.jmcjm.bte.paper.dimensions;

import io.github.jmcjm.bte.shared.dimensions.BaseDimensionHelper;
import net.minecraft.server.MinecraftServer;

public class PaperDimensionHelper extends BaseDimensionHelper {

    private static final String UNSUPPORTED = "OTG on Paper cannot create or delete dimensions while the server runs. "
            + "List them under Dimensions in a WorldPreset YAML before the world is created, or add them with a datapack.";

    @Override
    public String runtimeDimensionsUnsupported() {
        return UNSUPPORTED;
    }

    @Override
    public void createDimensionRuntime(MinecraftServer server, String name, String presetName, long seed) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }

    @Override
    public void deleteDimensionRuntime(MinecraftServer server, String name) {
        throw new UnsupportedOperationException(UNSUPPORTED);
    }
}
