package io.github.jmcjm.bte.shared.platform;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.clock.ClockTimeMarker;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import io.papermc.paper.configuration.GlobalConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.timeline.AttributeTrack;
import net.minecraft.world.timeline.Timeline;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The Paper version of the class of this name in {@code platforms/shared}: private members are read through
 * method handles, the rest calls the methods as Paper declares them.
 */
public final class GameInternals {

    private static final NamespacedKey VISITED_DIMENSION = new NamespacedKey("bte", "visited_dimension");
    // As in Paper's ActivationRange.checkIfActive
    private static final int NEW_ENTITY_TICKS = 20 * 10;
    private static final int ITEM_TICK_INTERVAL = 4;
    private static final MethodHandle NOISES = getter(RandomState.class, "noises");
    private static final MethodHandle FEATURES_PER_STEP = getter(ChunkGenerator.class, "featuresPerStep");
    private static final MethodHandle LEVEL_HEIGHT = getter(ChunkAccess.class, "levelHeightAccessor");
    private static final MethodHandle PLACEMENT_REDUCTION = getter(AbstractSpreadingStructurePlacement.class, "frequencyReductionMethod");
    private static final MethodHandle PLACEMENT_FREQUENCY = getter(AbstractSpreadingStructurePlacement.class, "frequency");
    private static final MethodHandle PLACEMENT_SALT = getter(AbstractSpreadingStructurePlacement.class, "salt");
    private static final MethodHandle PLACEMENT_ZONE = getter(AbstractSpreadingStructurePlacement.class, "exclusionZone");
    private static final MethodHandle CLOCKS = getter(ServerClockManager.class, "clocks");
    private static final MethodHandle TIME_MARKERS = getter(ServerClockManager.ServerClockInstance.class, "timeMarkers");
    private static final MethodHandle BIND_HOLDER_VALUE;

    static {
        try {
            BIND_HOLDER_VALUE = MethodHandles.privateLookupIn(Holder.Reference.class, MethodHandles.lookup())
                    .unreflect(Holder.Reference.class.getDeclaredMethod("bindValue", Object.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private GameInternals() {}

    private static MethodHandle getter(Class<?> owner, String field) {
        try {
            return MethodHandles.privateLookupIn(owner, MethodHandles.lookup()).unreflectGetter(owner.getDeclaredField(field));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** The calling thread: Paper generates on several worker threads, and each waits for the terrain it asked for. */
    public static Executor terrainExecutor() {
        return Runnable::run;
    }

    /** Always true: a plugin cannot see who asks for the decoration, and distant terrain plugins let the server generate. */
    public static boolean isChunkOfWorld(WorldGenLevel level, ChunkAccess chunk) {
        return true;
    }

    /** Whether {@code entity} moves in the coming tick: Paper leaves out entities far from every player. */
    public static boolean ticksNext(Entity entity) {
        return entity.defaultActivationState || entity.tickCount < NEW_ENTITY_TICKS || entity.activatedTick >= MinecraftServer.currentTick
                || entity instanceof ItemEntity && (entity.tickCount + 1 + entity.getId()) % ITEM_TICK_INTERVAL == 0;
    }

    /** The dimension that the save of the player names. */
    public static @Nullable String visitedDimension(ServerPlayer player) {
        return player.getBukkitEntity().getPersistentDataContainer().get(VISITED_DIMENSION, PersistentDataType.STRING);
    }

    public static void setVisitedDimension(ServerPlayer player, String dimension) {
        player.getBukkitEntity().getPersistentDataContainer().set(VISITED_DIMENSION, PersistentDataType.STRING, dimension);
    }

    @SuppressWarnings("unchecked")
    public static HolderGetter<NormalNoise> noises(RandomState randomState) {
        try {
            return (HolderGetter<NormalNoise>) NOISES.invoke(randomState);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    // The supplier sorts the features on its first call and reports a cycle between them, which has to come through.
    @SuppressWarnings("unchecked")
    public static List<FeatureSorter.StepFeatureData> featuresPerStep(ChunkGenerator generator) {
        Supplier<List<FeatureSorter.StepFeatureData>> features;
        try {
            features = (Supplier<List<FeatureSorter.StepFeatureData>>) FEATURES_PER_STEP.invoke(generator);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
        return features.get();
    }

    public static Function<Holder<Biome>, BiomeGenerationSettings> generationSettingsGetter(ChunkGenerator generator) {
        return generator.generationSettingsGetter;
    }

    /** Always null: the registries BTE fills on Paper bind a value when it is registered, so an unbound holder has none. */
    public static <T> @Nullable T unboundValue(Registry<T> registry, Holder.Reference<T> holder) {
        return null;
    }

    /** Gives a registered holder its value before its registry freezes. */
    public static <T> void bindHolderValue(Holder.Reference<T> holder, T value) {
        try {
            BIND_HOLDER_VALUE.invoke(holder, value);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    public static Map<EnvironmentAttribute<?>, AttributeTrack<?, ?>> tracks(Timeline timeline) {
        return timeline.tracks;
    }

    public static Biome.TemperatureModifier temperatureModifier(Biome biome) {
        return biome.climateSettings.temperatureModifier();
    }

    /** With the height and the temperature modifier of the biome. */
    public static float temperature(Biome biome, BlockPos pos, int seaLevel) {
        return biome.getTemperature(pos, seaLevel);
    }

    /** Paper's bedrock condition, part of the vanilla rules, reads the flat bedrock setting of the level. */
    public static MaterialRuleContext materialRuleContext(RandomState randomState, DensityVolume volume, DensitySamplerSet samplers, ChunkAccess chunk) {
        return new MaterialRuleContext(randomState.materialSystem(), randomState, volume, samplers, chunk, null, level(chunk));
    }

    /** The level a chunk is generated for; a chunk BTE made up for a height query takes the main level. */
    private static ServerLevel level(ChunkAccess chunk) {
        try {
            return (LevelHeightAccessor) LEVEL_HEIGHT.invokeExact(chunk) instanceof ServerLevel level ? level : MinecraftServer.getServer().overworld();
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** Paper's rules notify a level, not the server; BTE fills detached rules here, which no level uses yet. */
    public static <T> void setGameRule(GameRules rules, GameRule<T> rule, T value, @Nullable MinecraftServer server) {
        rules.set(rule, value, null);
    }

    /** As {@code /gamerule} in {@code level}. */
    public static <T> void setLevelGameRule(ServerLevel level, GameRule<T> rule, T value) {
        level.getGameRules().set(rule, value, level);
    }

    /** False when the owner of the server wants one time for all dimensions. */
    public static boolean hasTimePerDimension() {
        return !GlobalConfiguration.get().time.affectsAllWorlds;
    }

    /** Nothing to do: on Paper {@code advance_time} always counted per dimension. */
    public static void takeOverTimeRule(MinecraftServer server) {
    }

    /** Nothing to do: Paper makes no dimensions at runtime. */
    public static void forgetOldTimes(MinecraftServer server) {
    }

    /** The clocks of {@code level} alone. */
    public static ServerClockManager ownClocks(ServerLevel level) {
        return level.clockManager();
    }

    @SuppressWarnings("unchecked")
    public static Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance> clocks(ServerClockManager manager) {
        try {
            return (Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance>) CLOCKS.invoke(manager);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<ResourceKey<ClockTimeMarker>, ClockTimeMarker> timeMarkers(ServerClockManager.ServerClockInstance clock) {
        try {
            return (Map<ResourceKey<ClockTimeMarker>, ClockTimeMarker>) TIME_MARKERS.invoke(clock);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nothing to do: on Paper the clock manager of each level passes its rule on. */
    public static void followRulesOf(ServerClockManager.ServerClockInstance clock, ServerLevel level) {
    }

    /** With the time a plugin has set for this player. */
    public static void sendTime(ServerPlayer player) {
        player.connection.send(player.level().clockManager().createFullSyncPacket(player));
    }

    public static <T> Map<Identifier, List<T>> buildTags(TagLoader<T> loader, Map<Identifier, List<TagLoader.EntryWithSource>> files) {
        return loader.build(files, null);
    }

    /** The same placement with other rings. */
    @SuppressWarnings("unchecked")
    public static ConcentricRingsStructurePlacement withRings(ConcentricRingsStructurePlacement placement, int distance, int spread, int count) {
        try {
            return new ConcentricRingsStructurePlacement(placement.locateOffset(),
                    (AbstractSpreadingStructurePlacement.FrequencyReductionMethod) PLACEMENT_REDUCTION.invoke(placement),
                    (float) PLACEMENT_FREQUENCY.invoke(placement), (int) PLACEMENT_SALT.invoke(placement),
                    (Optional<AbstractSpreadingStructurePlacement.ExclusionZone>) PLACEMENT_ZONE.invoke(placement),
                    distance, spread, count, placement.preferredBiomes());
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** The middle of the exit portal of a dragon fight, or null before there is one. */
    public static @Nullable BlockPos exitPortal(EnderDragonFight fight) {
        return fight.exitPortalLocation;
    }

    /**
     * The block entity of the block {@code state} that BTE has just placed at {@code pos}, or null. While Paper only
     * records the blocks of a growing tree, the level has none, so it gets one among the recorded ones.
     */
    public static @Nullable BlockEntity placedBlockEntity(WorldGenLevel level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null && level instanceof Level recording && recording.captureTreeGeneration
                && state.getBlock() instanceof EntityBlock block) {
            blockEntity = block.newBlockEntity(pos, state);
            if (blockEntity != null) {
                recording.capturedBlockEntities.put(pos, blockEntity);
            }
        }
        return blockEntity;
    }

    /** Seeds {@code random} for one placed feature of a decoration step, with Paper's configurable feature seeds. */
    public static void setFeatureSeed(WorldgenRandom random, long decorationSeed, int featureIndex, int step,
                                      WorldGenLevel level, BlockPos origin, PlacedFeature feature) {
        long seed = decorationSeed;
        long configured = level.getMinecraftWorld().paperConfig().featureSeeds.features.getLong(feature.feature());
        if (configured != -1) {
            seed = random.setDecorationSeed(configured, origin.getX(), origin.getZ());
        }
        random.setFeatureSeed(seed, featureIndex, step);
    }
}
