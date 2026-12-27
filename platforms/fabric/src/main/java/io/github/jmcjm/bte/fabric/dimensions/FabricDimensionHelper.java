package io.github.jmcjm.bte.fabric.dimensions;

import io.github.jmcjm.bte.fabric.biome.BTEFabricBiomeProvider;
import io.github.jmcjm.bte.fabric.gen.BTEFabricChunkGenerator;
import io.github.jmcjm.bte.shared.mixin.MappedRegistryAccessor;
import io.github.jmcjm.bte.shared.mixin.MinecraftServerAccessor;
import io.github.jmcjm.bte.shared.dimensions.SharedDimensionHelper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.util.Map;
import java.util.concurrent.Executor;

public class FabricDimensionHelper extends SharedDimensionHelper {

    @Override
    protected Map<ResourceKey<Level>, ServerLevel> getLevels(MinecraftServer server) {
        return ((MinecraftServerAccessor) server).getLevels();
    }

    @Override
    protected Executor getExecutor(MinecraftServer server) {
        return ((MinecraftServerAccessor) server).getExecutor();
    }

    @Override
    protected LevelStorageSource.LevelStorageAccess getStorageSource(MinecraftServer server) {
        return ((MinecraftServerAccessor) server).getStorageSource();
    }

    @Override
    protected boolean isRegistryFrozen(MappedRegistry<?> registry) {
        return ((MappedRegistryAccessor) registry).isFrozen();
    }

    @Override
    protected void setRegistryFrozen(MappedRegistry<?> registry, boolean frozen) {
        ((MappedRegistryAccessor) registry).setFrozen(frozen);
    }

    @Override
    protected void fireLevelUnload(MinecraftServer server, ServerLevel level) {
        ServerLevelEvents.UNLOAD.invoker().onLevelUnload(server, level);
    }

    @Override
    protected LevelStem createBTELevelStem(
            String presetName, long seed,
            Holder<DimensionType> dimTypeHolder,
            Holder<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    ) {
        BTEFabricChunkGenerator chunkGenerator = new BTEFabricChunkGenerator(
                new BTEFabricBiomeProvider(presetName, seed),
                noiseSettings,
                biomeRegistry,
                java.util.Optional.of(seed)
        );
        return new LevelStem(dimTypeHolder, chunkGenerator);
    }
}
