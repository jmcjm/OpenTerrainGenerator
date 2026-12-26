package com.pg85.otg.shared.platform;

import com.pg85.otg.shared.biome.BiomeClimateAccess;
import com.pg85.otg.shared.mixin.ChunkGeneratorAccessor;
import com.pg85.otg.shared.mixin.DragonFightAccessor;
import com.pg85.otg.shared.mixin.MappedRegistryAccessor;
import com.pg85.otg.shared.mixin.SpreadingPlacementAccessor;
import com.pg85.otg.shared.mixin.TimelineAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Util;
import net.minecraft.world.attribute.EnvironmentAttribute;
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

    public static HolderGetter<NormalNoise> noises(RandomState randomState) {
        return randomState.noises;
    }

    public static List<FeatureSorter.StepFeatureData> featuresPerStep(ChunkGenerator generator) {
        return ((ChunkGeneratorAccessor) generator).otg$getFeaturesPerStep().get();
    }

    public static Function<Holder<Biome>, BiomeGenerationSettings> generationSettingsGetter(ChunkGenerator generator) {
        return ((ChunkGeneratorAccessor) generator).otg$getGenerationSettingsGetter();
    }

    /** Value of a holder that is registered but not bound yet, which is the state until the registry freezes. */
    @SuppressWarnings("unchecked")
    public static <T> @Nullable T unboundValue(Registry<T> registry, Holder.Reference<T> holder) {
        if (registry instanceof MappedRegistryAccessor accessor) {
            for (Map.Entry<Object, Holder.Reference<Object>> entry : accessor.otg$getByValue().entrySet()) {
                if ((Object) entry.getValue() == holder) {
                    return (T) entry.getKey();
                }
            }
        }
        return null;
    }

    public static Map<EnvironmentAttribute<?>, AttributeTrack<?, ?>> tracks(Timeline timeline) {
        return ((TimelineAccessor) timeline).otg$getTracks();
    }

    public static Biome.TemperatureModifier temperatureModifier(Biome biome) {
        return ((BiomeClimateAccess) (Object) biome).otg$getTemperatureModifier();
    }

    /** With the height and the temperature modifier of the biome. */
    public static float temperature(Biome biome, BlockPos pos, int seaLevel) {
        return ((BiomeClimateAccess) (Object) biome).otg$getTemperature(pos, seaLevel);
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
        return new ConcentricRingsStructurePlacement(placement.locateOffset(), fields.otg$getFrequencyReductionMethod(), fields.otg$getFrequency(),
                fields.otg$getSalt(), fields.otg$getExclusionZone(), distance, spread, count, placement.preferredBiomes());
    }

    /** The middle of the exit portal of a dragon fight, or null before there is one. */
    public static @Nullable BlockPos exitPortal(EnderDragonFight fight) {
        return ((DragonFightAccessor) fight).otg$getExitPortalLocation();
    }

    /** The block entity of the block {@code state} that OTG has just placed at {@code pos}, or null. */
    public static @Nullable BlockEntity placedBlockEntity(WorldGenLevel level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos);
    }

    /** Seeds {@code random} for one placed feature of a decoration step, as vanilla does. */
    public static void setFeatureSeed(WorldgenRandom random, long decorationSeed, int featureIndex, int step,
                                      WorldGenLevel level, BlockPos origin, PlacedFeature feature) {
        random.setFeatureSeed(decorationSeed, featureIndex, step);
    }
}
