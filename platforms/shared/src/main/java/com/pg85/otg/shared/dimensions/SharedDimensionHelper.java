package com.pg85.otg.shared.dimensions;

import com.google.common.collect.ImmutableList;
import net.minecraft.core.RegistrationInfo;
import com.pg85.otg.OTG;
import com.pg85.otg.config.settings.preset.DimensionSettings;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.registry.OTGRegistryHelper;
import com.pg85.otg.util.OTGLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.WorldData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

public abstract class SharedDimensionHelper implements PlatformDimensionHelper {

    // --- Abstract methods: platform-specific mixin access ---

    protected abstract Map<ResourceKey<Level>, ServerLevel> getLevels(MinecraftServer server);

    protected abstract Executor getExecutor(MinecraftServer server);

    protected abstract LevelStorageSource.LevelStorageAccess getStorageSource(MinecraftServer server);

    protected abstract boolean isRegistryFrozen(MappedRegistry<?> registry);

    protected abstract void setRegistryFrozen(MappedRegistry<?> registry, boolean frozen);

    protected abstract LevelStem createOTGLevelStem(
            String presetName, long seed,
            Holder<DimensionType> dimTypeHolder,
            Holder<NoiseGeneratorSettings> noiseSettings,
            Registry<Biome> biomeRegistry
    );

    // --- Shared implementation ---

    @Override
    public Path getWorldPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT);
    }

    @Override
    public Path getDatapackPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR);
    }

    @Override
    public void teleportToOverworldSpawn(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        BlockPos spawn = overworld.getRespawnData().pos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
    }

    @Override
    public void teleportToDimension(ServerPlayer player, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.otg(dimensionName);
        ServerLevel level = player.level().getServer().getLevel(dimKey);
        if (level != null) {
            BlockPos safeSpawn = PlatformDimensionHelper.findSafeSpawn(level);
            player.teleportTo(level, safeSpawn.getX() + 0.5, safeSpawn.getY(), safeSpawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        } else {
            OTGLog.warn("Cannot teleport to dimension {} - not loaded (server restart may be required)", dimensionName);
        }
    }

    @Override
    public List<ServerPlayer> getPlayersInDimension(MinecraftServer server, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.otg(dimensionName);
        ServerLevel level = server.getLevel(dimKey);
        if (level == null) {
            return List.of();
        }
        return level.players();
    }

    @Override
    public boolean isDimensionLoaded(MinecraftServer server, String dimensionName) {
        ResourceKey<Level> dimKey = DimensionKeys.otg(dimensionName);
        return server.getLevel(dimKey) != null;
    }

    @Override
    public void createDimensionRuntime(MinecraftServer server, String name, String presetName, long seed) throws Exception {
        DimensionPreset preset = OTG.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(presetName);
        if (preset == null) {
            throw new IllegalArgumentException("Preset not found: " + presetName);
        }

        DimensionSettings dimSettings = preset.getConfig().getDimensionSettings();

        ResourceKey<Level> levelKey = DimensionKeys.otg(name);
        Identifier dimLocation = levelKey.identifier();
        ResourceKey<DimensionType> dimTypeKey = ResourceKey.create(Registries.DIMENSION_TYPE, dimLocation);

        if (server.getLevel(levelKey) != null) {
            OTGLog.warn("Dimension {} already loaded", name);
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
                OTGLog.info("Using existing dimension type: {}", dimTypeKey.identifier());
            } else {
                DimensionType dimensionType = createDimensionType(dimSettings, server);
                if (dimTypeRegistry instanceof MappedRegistry<DimensionType> mappedRegistry) {
                    mappedRegistry.register(dimTypeKey, dimensionType, RegistrationInfo.BUILT_IN);
                    OTGLog.info("Registered new dimension type: {}", dimTypeKey.identifier());
                }
                dimTypeHolder = dimTypeRegistry.getOrThrow(dimTypeKey);
            }

            Registry<Biome> biomeRegistry = server.registryAccess().lookupOrThrow(Registries.BIOME);
            Registry<NoiseGeneratorSettings> noiseRegistry = server.registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS);
            Holder<NoiseGeneratorSettings> noiseHolder = noiseRegistry.getOrThrow(NoiseGeneratorSettings.OVERWORLD);

            LevelStem levelStem = createOTGLevelStem(presetName, seed, dimTypeHolder, noiseHolder, biomeRegistry);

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
                    false,
                    BiomeManager.obfuscateSeed(seed),
                    ImmutableList.of(),
                    false
            );

            getLevels(server).put(levelKey, serverLevel);

            OTGLog.info("Created dimension {} at runtime - no restart required!", name);

        } finally {
            if (wasFrozen && dimTypeRegistry instanceof MappedRegistry<DimensionType> mappedRegistry) {
                setRegistryFrozen(mappedRegistry, true);
            }
        }
    }

    private DimensionType createDimensionType(DimensionSettings settings, MinecraftServer server) {
        return OTGRegistryHelper.getDimensionType(settings, server.registryAccess());
    }

    @Override
    public void deleteDimensionRuntime(MinecraftServer server, String name) throws Exception {
        ResourceKey<Level> dimKey = DimensionKeys.otg(name);

        ServerLevel level = server.getLevel(dimKey);
        if (level == null) {
            OTGLog.info("Dimension {} not currently loaded", name);
            return;
        }

        for (ServerPlayer player : List.copyOf(level.players())) {
            teleportToOverworldSpawn(player);
        }

        level.save(null, true, false);

        try {
            level.getChunkSource().close();
        } catch (IOException e) {
            OTGLog.error("Error closing chunk source: {}", e.getMessage());
        }

        getLevels(server).remove(dimKey);

        OTGLog.info("Dimension {} unloaded", name);
    }

    @Override
    public void purgeWorldData(MinecraftServer server, String name) throws Exception {
        Path dimensionFolder = getWorldPath(server)
                .resolve("dimensions")
                .resolve(Constants.MOD_ID_SHORT)
                .resolve(name);

        if (Files.exists(dimensionFolder)) {
            Files.walk(dimensionFolder)
                    .sorted(Comparator.reverseOrder())
                    .forEach(path -> {
                        try {
                            Files.delete(path);
                        } catch (IOException e) {
                            OTGLog.error("Failed to delete {}: {}", path, e.getMessage());
                        }
                    });
            OTGLog.info("Purged world data for dimension {}", name);
        }
    }
}
