package io.github.jmcjm.bte.shared.dimensions;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.config.settings.preset.GameRuleSettings;
import io.github.jmcjm.bte.dimensions.DimensionDatapack;
import io.github.jmcjm.bte.dimensions.DimensionInfo;
import io.github.jmcjm.bte.dimensions.BTEWorldStorage;
import io.github.jmcjm.bte.loader.WorldPresetConfigLoader;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.gen.StructureCacheWarmer;
import io.github.jmcjm.bte.shared.gamerules.GameRuleApplier;
import io.github.jmcjm.bte.shared.gamerules.GameRuleManager;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.shared.portals.WorldPresetPortalResolver;
import io.github.jmcjm.bte.shared.registry.BTERegistryHelper;
import io.github.jmcjm.bte.shared.registry.WorldPresetRegistrar;
import io.github.jmcjm.bte.shared.rules.DimensionRulesManager;
import io.github.jmcjm.bte.shared.time.TimeGroups;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class DimensionManager {

    private final PlatformDimensionHelper helper;
    private BTEWorldStorage storage;
    private DimensionDatapack datapack;
    private MinecraftServer server;
    private @Nullable WorldPresetConfig activeWorldPresetConfig;
    private @Nullable Path activeWorldPresetConfigPath;
    /** For the DimensionRules and time groups: the active WorldPreset, or in a world without one the WorldPreset that its dimensions point to. */
    private @Nullable WorldPresetConfig dimensionRulesConfig;
    private Map<WorldPresetConfig.BTEDimension, ArrayList<LocalMaterialData>> activePortalBlocks = Map.of();
    private boolean levelsTicking;
    private final Queue<Runnable> afterLevelsTicked = new ArrayDeque<>();

    public DimensionManager(PlatformDimensionHelper helper) {
        this.helper = helper;
    }

    public void initialize(MinecraftServer server) {
        this.server = server;
        this.storage = new BTEWorldStorage(helper.getWorldPath(server));
        this.datapack = new DimensionDatapack(helper.getDatapackPath(server));
        this.storage.load(server.overworld().getSeed());

        for (DimensionInfo info : storage.getAllDimensions()) {
            DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(info.getPreset());
            if (preset != null) {
                try {
                    datapack.createDimensionFiles(info, dimensionType(preset));
                } catch (Exception e) {
                    BTELog.error("Failed to regenerate datapack for {}: {}", info.getName(), e.getMessage());
                }
            } else {
                BTELog.warn("The preset {} is not installed, so the dimension bte:{} of this world is not there. Its data is kept, and it returns with the preset",
                        info.getPreset(), info.getName());
            }
        }

        io.github.jmcjm.bte.shared.portals.SharedPortalRegistry.load(storage.getPortals());

        for (var entry : storage.getAllGameRules().entrySet()) {
            String dimKeyStr = entry.getKey();
            ResourceKey<Level> levelKey = parseDimensionKey(dimKeyStr);
            if (levelKey != null) {
                GameRuleManager.restore(levelKey, entry.getValue());
            }
        }
        if (!storage.getAllGameRules().isEmpty()) {
            BTELog.info("Restored GameRules for {} dimensions", storage.getAllGameRules().size());
        }

        List<WorldPresetConfig> worldPresetConfigs = WorldPresetConfigLoader.loadAll(
            BTE.getEngine().getBTERootFolder());

        detectWorldPreset(server, worldPresetConfigs);
        WorldPresetConfig recognised = storage.getWorldPreset() == null ? recogniseByDimensions(server, worldPresetConfigs) : null;
        // Only a world that starts for the first time takes over GameRules and portals. In an older one players
        // have set their own, and everything but the DimensionRules and time groups stays as it is.
        if (recognised != null && server.overworld().getGameTime() == 0) {
            storage.setWorldPreset(recognised.DisplayName);
            BTELog.info("Detected WorldPreset '{}' for this world by its dimensions", recognised.DisplayName);
        } else if (recognised != null) {
            BTELog.info("The dimensions of this world are those of the WorldPreset '{}'. Its DimensionRules and TimeGroups count here, its GameRules only in new worlds",
                    recognised.DisplayName);
        }

        // Cache active WorldPreset config for portal overrides and gating
        String activePresetName = storage.getWorldPreset();
        if (activePresetName != null) {
            this.activeWorldPresetConfig = worldPresetConfigs.stream()
                .filter(c -> activePresetName.equals(c.DisplayName))
                .findFirst().orElse(null);

            if (this.activeWorldPresetConfig != null) {
                this.activeWorldPresetConfigPath = findYamlPathByDisplayName(activePresetName);
                this.activePortalBlocks = WorldPresetPortalResolver.readPortalBlocks(
                    this.activeWorldPresetConfig, this.activeWorldPresetConfigPath,
                    BTE.getEngine().getDimensionPresetLoader().getMaterialReader());
            }
        }

        this.dimensionRulesConfig = this.activeWorldPresetConfig != null ? this.activeWorldPresetConfig : recognised;

        reportChangedSeeds(server);
        applyWorldPresetGameRules(server);

        // Fallback: Apply overworld GameRules from BTE preset if no WorldPreset was used
        if (storage.getGameRules("minecraft:overworld").isEmpty()) {
            applyOverworldGameRulesIfBTE(server);
        }

        DimensionRulesManager.load(server, this.dimensionRulesConfig);
        GameInternals.takeOverTimeRule(server);
        TimeGroups.load(server, this.dimensionRulesConfig);

        // Load structure data now, in the background: the first chunk decoration may be one the
        // server thread is blocked on.
        StructureCacheWarmer.warmAll(server);
    }

    /** A dimension keeps the seed its world was created with, so a Seed that says something else has no effect. */
    private void reportChangedSeeds(MinecraftServer server) {
        WorldPresetConfig config = this.activeWorldPresetConfig;
        if (config == null) return;
        Map<ResourceKey<Level>, WorldPresetConfig.BTEDimension> entries = new LinkedHashMap<>();
        if (config.Nether != null) entries.put(Level.NETHER, config.Nether);
        if (config.End != null) entries.put(Level.END, config.End);
        if (config.Dimensions != null) {
            for (WorldPresetConfig.BTEDimension entry : config.Dimensions) {
                if (entry.hasPreset()) {
                    entries.put(DimensionKeys.bte(DimensionNameUtils.normalizeName(entry.PresetFolderName)), entry);
                }
            }
        }
        entries.forEach((key, entry) -> {
            ServerLevel level = server.getLevel(key);
            if (level != null && level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator
                    && !generator.getDimensionSeed().equals(entry.ownSeed())) {
                BTELog.warn("Dimension {} keeps generating from {}, with which it was created. The WorldPreset now says {}, which counts for new worlds only",
                        key.identifier(), generator.getDimensionSeed().map(seed -> "the Seed " + seed).orElse("the seed of the world"),
                        entry.ownSeed().map(seed -> "Seed: " + seed).orElse("nothing"));
            }
        });
    }

    private static String dimensionType(DimensionPreset preset) {
        return BTERegistryHelper.dimensionTypeKey(preset).identifier().toString();
    }

    /** Called before Minecraft reads the datapacks of a world, see {@link DimensionDatapack#repairDimensionFiles}. */
    public static void repairDimensionFiles(Path worldPath, Path worldDatapacks) {
        try {
            new DimensionDatapack(worldDatapacks).repairDimensionFiles(BTEWorldStorage.readSeeds(worldPath), presetName -> {
                DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(presetName);
                return preset == null ? null : dimensionType(preset);
            });
        } catch (IOException | RuntimeException e) {
            BTELog.error("Failed to repair the dimension files in {}: {}", worldDatapacks, e.getMessage());
        }
    }

    /**
     * True while the server iterates over its levels to tick them. A dimension that an entity or a command block
     * creates or deletes then crashes the server: use {@link #runOutsideLevelTick}.
     */
    public boolean areLevelsTicking() {
        return levelsTicking;
    }

    /** Runs {@code action} now, or in the same tick once all levels have ticked. */
    public void runOutsideLevelTick(Runnable action) {
        if (levelsTicking) {
            afterLevelsTicked.add(action);
        } else {
            action.run();
        }
    }

    public void beforeLevelsTick() {
        DimensionRulesManager.beforeLevelsTick(server);
        TimeGroups.tick();
        levelsTicking = true;
    }

    public void afterLevelsTick() {
        levelsTicking = false;
        Runnable action;
        while ((action = afterLevelsTicked.poll()) != null) {
            action.run();
        }
        DimensionRulesManager.afterLevelsTick(server);
    }

    public CreateResult createDimension(String presetName) {
        String unsupported = helper.runtimeDimensionsUnsupported();
        if (unsupported != null) {
            return CreateResult.error(unsupported);
        }
        DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(presetName);
        if (preset == null) {
            return CreateResult.error("Unknown preset '" + presetName + "'. Use /bte preset list");
        }

        String normalizedName = DimensionNameUtils.normalizeName(presetName);

        if (storage.exists(normalizedName)) {
            return CreateResult.error("Dimension bte:" + normalizedName + " already exists");
        }
        // Such as a dimension of the WorldPreset: it has a seed already, and a datapack file would replace its generator.
        if (server.getLevel(DimensionKeys.bte(normalizedName)) != null) {
            return CreateResult.error("Dimension bte:" + normalizedName + " already exists");
        }

        long seed = new Random().nextLong();
        DimensionInfo info = DimensionInfo.create(presetName, seed);

        try {
            datapack.createDimensionFiles(info, dimensionType(preset));
            storage.addDimension(info);

            GameRuleSettings gameRuleSettings = preset.getConfig().getGameRuleSettings();
            WorldPresetConfig.GameRules dimConfigOverrides = loadDimensionConfigGameRules(presetName);
            GameRules gameRules = GameRuleApplier.createGameRules(gameRuleSettings, dimConfigOverrides, server);
            ResourceKey<Level> levelKey = DimensionKeys.bte(normalizedName);
            GameRuleManager.register(levelKey, gameRules);
            storeGameRules(levelKey, GameRuleApplier.toMap(gameRules));

            GameInternals.forgetOldTimes(server);
            helper.createDimensionRuntime(server, normalizedName, presetName, seed);
            DimensionRulesManager.load(server, dimensionRulesConfig);
            TimeGroups.load(server, dimensionRulesConfig);
            return CreateResult.success(info);
        } catch (Exception e) {
            BTELog.error("Failed to create dimension: {}", e.getMessage());
            try {
                datapack.deleteDimensionFiles(normalizedName);
                storage.removeDimension(normalizedName);
                GameRuleManager.unregister(DimensionKeys.bte(normalizedName));
                storage.removeGameRules("bte:" + normalizedName);
            } catch (Exception ignored) { BTELog.error("Failed to cleanup after failed dimension creation: {}", ignored.getMessage()); }
            return CreateResult.error("Failed to create dimension: " + e.getMessage());
        }
    }

    public DeleteResult deleteDimension(String name, boolean purge, boolean confirmed) {
        String unsupported = helper.runtimeDimensionsUnsupported();
        if (unsupported != null) {
            return DeleteResult.error(unsupported);
        }
        String normalizedName = DimensionNameUtils.normalizeName(name);

        Optional<DimensionInfo> dimOpt = storage.getDimension(normalizedName);
        if (dimOpt.isEmpty()) {
            return DeleteResult.error("Unknown dimension '" + name + "'. Use /bte dimension list");
        }

        if (normalizedName.equals("overworld") || normalizedName.equals("the_nether") || normalizedName.equals("the_end")) {
            return DeleteResult.error("Cannot delete vanilla dimensions");
        }

        if (purge && !confirmed) {
            return DeleteResult.needsConfirmation(normalizedName);
        }

        try {
            List<ServerPlayer> players = helper.getPlayersInDimension(server, normalizedName);
            int playerCount = players.size();

            if (helper.isDimensionLoaded(server, normalizedName)) {
                helper.deleteDimensionRuntime(server, normalizedName);
                DimensionRulesManager.load(server, dimensionRulesConfig);
                TimeGroups.load(server, dimensionRulesConfig);
            }

            datapack.deleteDimensionFiles(normalizedName);
            storage.removeDimension(normalizedName);
            GameRuleManager.unregister(DimensionKeys.bte(normalizedName));
            storage.removeGameRules("bte:" + normalizedName);
            io.github.jmcjm.bte.shared.portals.SharedPortalRegistry.removeLevel(DimensionKeys.bte(normalizedName));

            if (purge) {
                helper.purgeWorldData(server, normalizedName);
            }

            return DeleteResult.success(normalizedName, playerCount, purge);
        } catch (Exception e) {
            BTELog.error("Failed to delete dimension: {}", e.getMessage());
            return DeleteResult.error("Failed to delete dimension: " + e.getMessage());
        }
    }

    public List<DimensionInfo> listDimensions() {
        return storage.getAllDimensions();
    }

    public Optional<DimensionInfo> getDimensionInfo(String name) {
        return storage.getDimension(DimensionNameUtils.normalizeName(name));
    }

    public void teleportPlayer(ServerPlayer player, String dimensionName) {
        helper.teleportToDimension(player, DimensionNameUtils.normalizeName(dimensionName));
    }

    public boolean loadDimensionRuntime(String name) {
        String normalizedName = DimensionNameUtils.normalizeName(name);
        var info = storage.getDimension(normalizedName);
        if (info.isEmpty()) {
            return false;
        }

        try {
            helper.createDimensionRuntime(server, normalizedName, info.get().getPreset(), info.get().getSeed());
            DimensionRulesManager.load(server, dimensionRulesConfig);
            TimeGroups.load(server, dimensionRulesConfig);
            return true;
        } catch (Exception e) {
            BTELog.error("Failed to load dimension {} at runtime: {}", normalizedName, e.getMessage());
            return false;
        }
    }

    /**
     * Writes a dimension's in-memory GameRules to BTE storage if they differ from the stored copy.
     * /gamerule edits reach the BTE rules through LevelGameRulesMixin; persisting them makes such edits
     * survive a restart and keep overriding the preset and WorldPreset layers. Dimensions without BTE
     * custom rules are left alone.
     */
    public void persistGameRules(ResourceKey<Level> levelKey) {
        if (storage == null) return;
        GameRules rules = GameRuleManager.getGameRules(levelKey);
        if (rules == null) return;

        String storageKey = levelKey.identifier().toString();
        Map<String, Object> current = GameRuleApplier.toMap(rules);
        if (!current.equals(storage.getGameRules(storageKey).orElse(null))) {
            storeGameRules(levelKey, current);
            BTELog.info("Persisted changed GameRules for dimension {}", storageKey);
        }
    }

    private void storeGameRules(ResourceKey<Level> levelKey, Map<String, Object> rules) {
        storage.putGameRules(levelKey.identifier().toString(), rules);
        GameRuleManager.stored(levelKey, rules);
    }

    public void shutdown() {
        // The server saves its levels after the stopping event, when the rules are already cleared.
        for (ResourceKey<Level> levelKey : server.levelKeys()) {
            persistGameRules(levelKey);
        }
        GameRuleManager.clear();
        DimensionRulesManager.clear();
        TimeGroups.clear();
        io.github.jmcjm.bte.shared.portals.SharedPortalRegistry.clear();
    }

    public void persistPortals(java.util.Map<String, java.util.List<String>> portals) {
        if (storage != null) {
            storage.setPortals(portals);
        }
    }

    public @Nullable WorldPresetConfig getActiveWorldPresetConfig() {
        return activeWorldPresetConfig;
    }

    public @Nullable Path getActiveWorldPresetConfigPath() {
        return activeWorldPresetConfigPath;
    }

    /** The portal blocks a dimension entry of the active WorldPreset overrides, read when the WorldPreset loaded. */
    public @Nullable ArrayList<LocalMaterialData> getActivePortalBlocks(WorldPresetConfig.BTEDimension entry) {
        return activePortalBlocks.get(entry);
    }

    private @Nullable Path findYamlPathByDisplayName(String displayName) {
        Path worldPresetsDir = BTE.getEngine().getBTERootFolder()
            .resolve(io.github.jmcjm.bte.constants.Constants.WORLD_PRESETS_FOLDER);
        if (!Files.isDirectory(worldPresetsDir)) return null;
        try (Stream<Path> files = Files.list(worldPresetsDir)) {
            return files
                .filter(p -> {
                    String name = p.getFileName().toString();
                    return name.endsWith(".yaml") || name.endsWith(".yml");
                })
                .filter(p -> {
                    WorldPresetConfig c = WorldPresetConfigLoader.fromFile(p.toFile());
                    return c != null && displayName.equals(c.DisplayName);
                })
                .findFirst().orElse(null);
        } catch (IOException e) {
            BTELog.warn("Failed to list WorldPresets folder: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Heuristically detects which WorldPreset YAML created this world (MC has no callback for the
     * selection) by matching the BTE presets of the running overworld/nether/end against the configs
     * on disk. Only runs on first server start.
     *
     * Ties on the three vanilla slots are broken by custom dimensions: every bte:* level present must
     * be expected by the config, and the config with the fewest unexplained expectations wins (a config
     * may expect dimensions skipped at registration, e.g. a non-BTE entry whose WorldPreset wasn't
     * installed). Configs identical in slots and custom dimension keys stay ambiguous: first match wins.
     */
    private void detectWorldPreset(MinecraftServer server, List<WorldPresetConfig> configs) {
        if (storage.getWorldPreset() != null) return;
        if (configs.isEmpty()) return;

        String overworldPreset = getBTEPresetFolderName(server.overworld());
        ServerLevel netherLevel = server.getLevel(Level.NETHER);
        String netherPreset = netherLevel != null ? getBTEPresetFolderName(netherLevel) : null;
        ServerLevel endLevel = server.getLevel(Level.END);
        String endPreset = endLevel != null ? getBTEPresetFolderName(endLevel) : null;

        if (overworldPreset == null && netherPreset == null && endPreset == null) return;

        Set<String> presentCustomDims = new HashSet<>();
        for (ResourceKey<Level> levelKey : server.levelKeys()) {
            if (Constants.MOD_ID_SHORT.equals(levelKey.identifier().getNamespace())) {
                presentCustomDims.add(levelKey.identifier().getPath());
            }
        }

        WorldPresetConfig best = null;
        int bestSurplus = Integer.MAX_VALUE;
        for (WorldPresetConfig config : configs) {
            if (config.DisplayName == null) continue;
            if (!matchesDimensions(config, overworldPreset, netherPreset, endPreset)) continue;

            Set<String> expected = expectedCustomDimKeys(config);
            if (!expected.containsAll(presentCustomDims)) continue;

            int surplus = expected.size() - presentCustomDims.size();
            if (surplus < bestSurplus) {
                best = config;
                bestSurplus = surplus;
            }
        }

        if (best != null) {
            storage.setWorldPreset(best.DisplayName);
            BTELog.info("Detected WorldPreset '{}' for this world", best.DisplayName);
        }
    }

    /**
     * The WorldPreset of a world without a BTE preset in the overworld, nether and end, or null. Only its own dimensions
     * can tell, so they have to be those of exactly one WorldPreset. Dimensions made with a command tell nothing.
     */
    private @Nullable WorldPresetConfig recogniseByDimensions(MinecraftServer server, List<WorldPresetConfig> configs) {
        if (!isWithoutPresets(server)) return null;
        Set<String> dimensions = new HashSet<>();
        for (ResourceKey<Level> key : server.levelKeys()) {
            if (Constants.MOD_ID_SHORT.equals(key.identifier().getNamespace()) && !storage.exists(key.identifier().getPath())) {
                dimensions.add(key.identifier().getPath());
            }
        }
        List<WorldPresetConfig> found = withDimensions(configs, dimensions, entry -> isInstalled(server, entry));
        if (found.size() > 1) {
            BTELog.warn("The dimensions of this world are those of several WorldPresets: {}. BTE cannot tell which one it was made with, so it uses none",
                    found.stream().map(config -> config.DisplayName).toList());
        }
        return found.size() == 1 ? found.getFirst() : null;
    }

    private static boolean isWithoutPresets(MinecraftServer server) {
        return Stream.of(Level.OVERWORLD, Level.NETHER, Level.END).map(server::getLevel)
                .allMatch(level -> level == null || getBTEPresetFolderName(level) == null);
    }

    private static boolean isInstalled(MinecraftServer server, WorldPresetConfig.BTEDimension entry) {
        return entry.hasPreset()
                ? BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(entry.PresetFolderName) != null
                : WorldPresetRegistrar.isWorldType(entry.NonOTGWorldType, server.registryAccess());
    }

    /**
     * The WorldPresets without a BTE preset in the overworld, nether and end that have exactly these dimensions.
     *
     * @param isInstalled false for an entry that BTE leaves out when a world is created
     */
    static List<WorldPresetConfig> withDimensions(List<WorldPresetConfig> configs, Set<String> dimensions,
                                                  Predicate<WorldPresetConfig.BTEDimension> isInstalled) {
        if (dimensions.isEmpty()) return List.of();
        return configs.stream().filter(config -> config.DisplayName != null && config.Dimensions != null)
                .filter(config -> matchesDimensions(config, null, null, null))
                .filter(config -> dimensions.equals(customDimKeys(config.Dimensions.stream().filter(isInstalled).toList())))
                .toList();
    }

    /** Normalized bte:* level-key paths this config's custom Dimensions entries produce. */
    private static Set<String> expectedCustomDimKeys(WorldPresetConfig config) {
        return config.Dimensions == null ? Set.of() : customDimKeys(config.Dimensions);
    }

    private static Set<String> customDimKeys(List<WorldPresetConfig.BTEDimension> dimensions) {
        Set<String> keys = new HashSet<>();
        for (WorldPresetConfig.BTEDimension dim : dimensions) {
            String rawName = dim.hasPreset() ? dim.PresetFolderName : dim.DimensionName;
            if (rawName != null && !rawName.isBlank()) {
                keys.add(DimensionNameUtils.normalizeName(rawName));
            }
        }
        return keys;
    }

    private static boolean matchesDimensions(WorldPresetConfig config,
            String overworldPreset, String netherPreset, String endPreset) {
        // Non-BTE slot entries skip the comparison entirely: NonOTGWorldType can reference
        // any registered WorldPreset — including BTE-composed ones (bte:*) — so the running
        // generator may or may not be a BTE preset. The custom-dimension filter in
        // detectWorldPreset keeps otherwise-ambiguous configs apart.
        if (config.Overworld == null || !config.Overworld.isNonBTE()) {
            String configOverworld = (config.Overworld != null) ? config.Overworld.PresetFolderName : null;
            if (!Objects.equals(configOverworld, overworldPreset)) return false;
        }

        if (config.Nether == null || !config.Nether.isNonBTE()) {
            String configNether = (config.Nether != null) ? config.Nether.PresetFolderName : null;
            if (!Objects.equals(configNether, netherPreset)) return false;
        }

        if (config.End == null || !config.End.isNonBTE()) {
            String configEnd = (config.End != null) ? config.End.PresetFolderName : null;
            if (!Objects.equals(configEnd, endPreset)) return false;
        }

        return true;
    }

    private static @Nullable String getBTEPresetFolderName(ServerLevel level) {
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        if (gen instanceof SharedBTEChunkGenerator bteGen) {
            DimensionPreset preset = bteGen.getPreset();
            return preset != null ? preset.getFolderName() : null;
        }
        return null;
    }

    private void applyWorldPresetGameRules(MinecraftServer server) {
        WorldPresetConfig config = this.activeWorldPresetConfig;
        if (config == null) return;
        // The rules chosen when the world was created. They stay where neither the preset nor the WorldPreset sets one.
        Map<String, Object> chosen = isWithoutPresets(server) ? GameRuleApplier.toMap(server.overworld().getGameRules()) : Map.of();

        applyWorldPresetDimensionGameRules(config, config.Overworld, Level.OVERWORLD, "minecraft:overworld", chosen, server);

        if (config.Nether != null && (config.Nether.hasPreset() || config.Nether.isNonBTE())) {
            applyWorldPresetDimensionGameRules(config, config.Nether, Level.NETHER, "minecraft:the_nether", chosen, server);
        }

        if (config.End != null && (config.End.hasPreset() || config.End.isNonBTE())) {
            applyWorldPresetDimensionGameRules(config, config.End, Level.END, "minecraft:the_end", chosen, server);
        }

        if (config.Dimensions != null) {
            for (WorldPresetConfig.BTEDimension dim : config.Dimensions) {
                String rawName = dim.hasPreset() ? dim.PresetFolderName : dim.DimensionName;
                if (rawName == null) continue;
                String normalizedName = DimensionNameUtils.normalizeName(rawName);
                ResourceKey<Level> levelKey = DimensionKeys.bte(normalizedName);
                applyWorldPresetDimensionGameRules(config, dim, levelKey, "bte:" + normalizedName, chosen, server);
            }
        }
    }

    private void applyWorldPresetDimensionGameRules(
            WorldPresetConfig config,
            WorldPresetConfig.BTEDimension dimEntry,
            ResourceKey<Level> levelKey,
            String storageKey,
            Map<String, Object> chosen,
            MinecraftServer server
    ) {
        if (!storage.getGameRules(storageKey).isEmpty()) return;
        if (dimEntry == null || (!dimEntry.hasPreset() && !dimEntry.isNonBTE())) return;

        GameRuleSettings gameRuleSettings = null;
        if (dimEntry.hasPreset()) {
            DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader()
                .getDimensionPresetByFolderName(dimEntry.PresetFolderName);
            if (preset == null) return;
            gameRuleSettings = preset.getConfig().getGameRuleSettings();
        }

        GameRules rules = GameRuleApplier.createGameRules(
            GameRuleApplier.fromMap(chosen),
            gameRuleSettings,
            config.GameRules,         // world-level overrides
            dimEntry.GameRules,       // per-dimension overrides
            server);

        GameRuleManager.register(levelKey, rules);
        storeGameRules(levelKey, GameRuleApplier.toMap(rules));
        BTELog.info("Applied WorldPreset GameRules for dimension {}", storageKey);
    }

    private void applyOverworldGameRulesIfBTE(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        ChunkGenerator gen = overworld.getChunkSource().getGenerator();
        if (gen instanceof SharedBTEChunkGenerator bteGen) {
            DimensionPreset preset = bteGen.getPreset();
            if (preset == null) return;

            String presetName = preset.getFolderName();
            GameRuleSettings gameRuleSettings = preset.getConfig().getGameRuleSettings();
            if (!gameRuleSettings.isOverrideGameRules()) return;

            WorldPresetConfig.GameRules overrides = loadDimensionConfigGameRules(presetName);
            GameRules rules = GameRuleApplier.createGameRules(gameRuleSettings, overrides, server);
            GameRuleManager.register(Level.OVERWORLD, rules);
            storeGameRules(Level.OVERWORLD, GameRuleApplier.toMap(rules));
            BTELog.info("Applied GameRules for BTE overworld (preset: {})", presetName);
        }
    }

    private WorldPresetConfig.@Nullable GameRules loadDimensionConfigGameRules(String presetName) {
        // Legacy flow (applyOverworldGameRulesIfBTE) only: YAMLs are world-level configs, not per-preset,
        // so there is nothing to look up. WorldPreset-aware GameRules go through applyWorldPresetGameRules().
        return null;
    }

    private static @Nullable ResourceKey<Level> parseDimensionKey(String dimKeyStr) {
        int colonIdx = dimKeyStr.indexOf(':');
        if (colonIdx < 0) {
            BTELog.warn("Invalid dimension key in storage: {}", dimKeyStr);
            return null;
        }
        return ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION,
                Identifier.fromNamespaceAndPath(
                        dimKeyStr.substring(0, colonIdx),
                        dimKeyStr.substring(colonIdx + 1)));
    }

    public record CreateResult(boolean success, String error, DimensionInfo info) {
        public static CreateResult success(DimensionInfo info) {
            return new CreateResult(true, null, info);
        }
        public static CreateResult error(String message) {
            return new CreateResult(false, message, null);
        }
    }

    public record DeleteResult(boolean success, String error, String dimensionName,
                               int playersRelocated, boolean purged, boolean needsConfirmation) {
        public static DeleteResult success(String name, int players, boolean purged) {
            return new DeleteResult(true, null, name, players, purged, false);
        }
        public static DeleteResult error(String message) {
            return new DeleteResult(false, message, null, 0, false, false);
        }
        public static DeleteResult needsConfirmation(String name) {
            return new DeleteResult(false, null, name, 0, false, true);
        }
    }
}
