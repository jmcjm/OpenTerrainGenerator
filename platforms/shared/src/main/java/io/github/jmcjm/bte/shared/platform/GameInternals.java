package io.github.jmcjm.bte.shared.platform;

import io.github.jmcjm.bte.shared.biome.BiomeClimateAccess;
import io.github.jmcjm.bte.shared.mixin.ChunkGeneratorAccessor;
import io.github.jmcjm.bte.shared.mixin.DragonFightAccessor;
import io.github.jmcjm.bte.shared.mixin.MappedRegistryAccessor;
import io.github.jmcjm.bte.shared.mixin.SpreadingPlacementAccessor;
import io.github.jmcjm.bte.shared.mixin.TimelineAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Util;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.FeatureSorter;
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
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.timeline.AttributeTrack;
import net.minecraft.world.timeline.Timeline;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Function;

/**
 * Every access to Minecraft that differs between the mod loaders and Paper: private members, which the mods
 * reach through mixin accessors and access wideners, and methods whose signature Paper changes.
 * This is the Fabric and NeoForge version; {@code platforms/paper} has a class of the same name that
 * replaces it, because a Paper plugin has neither mixins nor access wideners.
 */
public final class GameInternals {

    private GameInternals() {}

    /** The background executor, as in vanilla: the calling thread runs one task at a time, so working inline would serialise terrain generation. */
    public static Executor terrainExecutor() {
        return Util.backgroundExecutor().forName("buildTerrain");
    }

    /**
     * True when the world itself decorates this chunk and keeps it. Everybody else who calls the generator, for example
     * a mod that draws distant terrain or a tool with a temporary level, throws the chunk away.
     */
    public static boolean isChunkOfWorld(WorldGenLevel level, ChunkAccess chunk) {
        ServerLevel serverLevel = level.getLevel();
        return WorldChunkDecoration.isRunningFor(chunk)
                && serverLevel.getServer().getLevel(serverLevel.dimension()) == serverLevel;
    }

    /** Whether {@code entity} moves in the coming tick. */
    public static boolean ticksNext(Entity entity) {
        return true;
    }

    /** The dimension that the save of the player names, see {@link VisitingPlayer}. */
    public static @Nullable String visitedDimension(ServerPlayer player) {
        return ((VisitingPlayer) player).bte$visitedDimension();
    }

    public static void setVisitedDimension(ServerPlayer player, String dimension) {
        ((VisitingPlayer) player).bte$setVisitedDimension(dimension);
    }

    public static HolderGetter<NormalNoise> noises(RandomState randomState) {
        return randomState.noises;
    }

    public static List<FeatureSorter.StepFeatureData> featuresPerStep(ChunkGenerator generator) {
        return ((ChunkGeneratorAccessor) generator).bte$getFeaturesPerStep().get();
    }

    public static Function<Holder<Biome>, BiomeGenerationSettings> generationSettingsGetter(ChunkGenerator generator) {
        return ((ChunkGeneratorAccessor) generator).bte$getGenerationSettingsGetter();
    }

    /** Value of a holder that is registered but not bound yet, which is the state until the registry freezes. */
    @SuppressWarnings("unchecked")
    public static <T> @Nullable T unboundValue(Registry<T> registry, Holder.Reference<T> holder) {
        if (registry instanceof MappedRegistryAccessor accessor) {
            for (Map.Entry<Object, Holder.Reference<Object>> entry : accessor.bte$getByValue().entrySet()) {
                if ((Object) entry.getValue() == holder) {
                    return (T) entry.getKey();
                }
            }
        }
        return null;
    }

    public static Map<EnvironmentAttribute<?>, AttributeTrack<?, ?>> tracks(Timeline timeline) {
        return ((TimelineAccessor) timeline).bte$getTracks();
    }

    public static Biome.TemperatureModifier temperatureModifier(Biome biome) {
        return ((BiomeClimateAccess) (Object) biome).bte$getTemperatureModifier();
    }

    /** With the height and the temperature modifier of the biome. */
    public static float temperature(Biome biome, BlockPos pos, int seaLevel) {
        return ((BiomeClimateAccess) (Object) biome).bte$getTemperature(pos, seaLevel);
    }

    public static MaterialRuleContext materialRuleContext(RandomState randomState, DensityVolume volume, DensitySamplerSet samplers, ChunkAccess chunk) {
        return new MaterialRuleContext(randomState.materialSystem(), randomState, volume, samplers, chunk, null);
    }

    public static <T> void setGameRule(GameRules rules, GameRule<T> rule, T value, @Nullable MinecraftServer server) {
        rules.set(rule, value, server);
    }

    public static <T> Map<Identifier, List<T>> buildTags(TagLoader<T> loader, Map<Identifier, List<TagLoader.EntryWithSource>> files) {
        return loader.build(files);
    }

    /** The same placement with other rings. */
    public static ConcentricRingsStructurePlacement withRings(ConcentricRingsStructurePlacement placement, int distance, int spread, int count) {
        SpreadingPlacementAccessor fields = (SpreadingPlacementAccessor) placement;
        return new ConcentricRingsStructurePlacement(placement.locateOffset(), fields.bte$getFrequencyReductionMethod(), fields.bte$getFrequency(),
                fields.bte$getSalt(), fields.bte$getExclusionZone(), distance, spread, count, placement.preferredBiomes());
    }

    /** The middle of the exit portal of a dragon fight, or null before there is one. */
    public static @Nullable BlockPos exitPortal(EnderDragonFight fight) {
        return ((DragonFightAccessor) fight).bte$getExitPortalLocation();
    }

    /** The block entity of the block {@code state} that BTE has just placed at {@code pos}, or null. */
    public static @Nullable BlockEntity placedBlockEntity(WorldGenLevel level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos);
    }

    /** Seeds {@code random} for one placed feature of a decoration step, as vanilla does. */
    public static void setFeatureSeed(WorldgenRandom random, long decorationSeed, int featureIndex, int step,
                                      WorldGenLevel level, BlockPos origin, PlacedFeature feature) {
        random.setFeatureSeed(decorationSeed, featureIndex, step);
    }
}
