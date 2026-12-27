package io.github.jmcjm.bte.shared.dimensions;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.RegistrationInfo;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.settings.preset.DimensionSettings;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.registry.BTERegistryHelper;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.WorldData;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

/** Creates and removes dimensions while the server runs, on Fabric and NeoForge. */
public abstract class SharedDimensionHelper extends BaseDimensionHelper {

    protected abstract Map<ResourceKey<Level>, ServerLevel> getLevels(MinecraftServer server);

    protected abstract Executor getExecutor(MinecraftServer server);

    protected abstract LevelStorageSource.LevelStorageAccess getStorageSource(MinecraftServer server);

    protected abstract boolean isRegistryFrozen(MappedRegistry<?> registry);

    protected abstract void setRegistryFrozen(MappedRegistry<?> registry, boolean frozen);

    /** Tells other mods that the level goes away, as the loader does for every level when the server stops. */
    protected abstract void fireLevelUnload(MinecraftServer server, ServerLevel level);

    protected abstract LevelStem createBTELevelStem(
            String presetName, long seed,
            Holder<DimensionType> dimTypeHolder,
            Holder<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    );

    @Override
    public void createDimensionRuntime(MinecraftServer server, String name, String presetName, long seed) throws Exception {
        DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(presetName);
        if (preset == null) {
            throw new IllegalArgumentException("Preset not found: " + presetName);
        }

        DimensionSettings dimSettings = preset.getConfig().getDimensionSettings();

        ResourceKey<Level> levelKey = DimensionKeys.bte(name);
        // The type the dimension has after a restart, too. Only a preset added since the server started has none yet.
        ResourceKey<DimensionType> dimTypeKey = BTERegistryHelper.dimensionTypeKey(preset);

        if (server.getLevel(levelKey) != null) {
            BTELog.warn("Dimension {} already loaded", name);
            return;
        }

        Registry<DimensionType> dimTypeRegistry = server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE);
        boolean wasFrozen = false;
        if (dimTypeRegistry instanceof MappedRegistry<DimensionType> mappedRegistry) {
            wasFrozen = isRegistryFrozen(mappedRegistry);
            if (wasFrozen) {
                setRegistryFrozen(mappedRegistry, false);
            }
        }

        try {
            Holder<DimensionType> dimTypeHolder;
            if (dimTypeRegistry.containsKey(dimTypeKey)) {
                dimTypeHolder = dimTypeRegistry.getOrThrow(dimTypeKey);
                BTELog.info("Using existing dimension type: {}", dimTypeKey.identifier());
            } else {
                DimensionType dimensionType = createDimensionType(dimSettings, server);
                if (dimTypeRegistry instanceof MappedRegistry<DimensionType> mappedRegistry) {
                    mappedRegistry.register(dimTypeKey, dimensionType, RegistrationInfo.BUILT_IN);
                    BTELog.info("Registered new dimension type: {}", dimTypeKey.identifier());
                }
                dimTypeHolder = dimTypeRegistry.getOrThrow(dimTypeKey);
            }

            Registry<Biome> biomeRegistry = server.registryAccess().lookupOrThrow(Registries.BIOME);
            Registry<NoiseGeneratorSettings> noiseRegistry = server.registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS);
            Holder<NoiseGeneratorSettings> noiseHolder = noiseRegistry.getOrThrow(NoiseGeneratorSettings.OVERWORLD);

            LevelStem levelStem = createBTELevelStem(presetName, seed, dimTypeHolder, noiseHolder, biomeRegistry);

            WorldData worldData = server.getWorldData();
            DerivedLevelData derivedLevelData = new DerivedLevelData(worldData, worldData.overworldData());

            Executor executor = getExecutor(server);
            LevelStorageSource.LevelStorageAccess storageSource = getStorageSource(server);

            ServerLevel serverLevel = new ServerLevel(
                    server,
                    executor,
                    storageSource,
                    derivedLevelData,
                    levelKey,
                    levelStem,
                    ImmutableList.of(),
                    false
            );

            getLevels(server).put(levelKey, serverLevel);

            BTELog.info("Created dimension {} at runtime - no restart required!", name);

        } finally {
            if (wasFrozen && dimTypeRegistry instanceof MappedRegistry<DimensionType> mappedRegistry) {
                setRegistryFrozen(mappedRegistry, true);
            }
        }
    }

    private DimensionType createDimensionType(DimensionSettings settings, MinecraftServer server) {
        return BTERegistryHelper.getDimensionType(settings, server.registryAccess());
    }

    @Override
    public void deleteDimensionRuntime(MinecraftServer server, String name) throws Exception {
        ResourceKey<Level> dimKey = DimensionKeys.bte(name);

        ServerLevel level = server.getLevel(dimKey);
        if (level == null) {
            BTELog.info("Dimension {} not currently loaded", name);
            return;
        }

        for (ServerPlayer player : List.copyOf(level.players())) {
            teleportToOverworldSpawn(player);
        }

        level.save(null, true, false);
        fireLevelUnload(server, level);

        try {
            level.getChunkSource().close();
        } catch (IOException e) {
            BTELog.error("Error closing chunk source: {}", e.getMessage());
        }

        getLevels(server).remove(dimKey);

        BTELog.info("Dimension {} unloaded", name);
    }

}
