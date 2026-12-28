package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.settings.preset.NoiseCaveSettings;
import io.github.jmcjm.bte.constants.settings.NoiseCaveAquifers;
import io.github.jmcjm.bte.constants.settings.SurfaceDepthReference;
import io.github.jmcjm.bte.constants.settings.UndergroundBiomePlacement;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.UndergroundBiomeSettings;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.gen.BTEChunkDecorator;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IClimateSampler;
import io.github.jmcjm.bte.platform.noise.BTENoiseRouterData;
import io.github.jmcjm.bte.platform.noise.BTEPositionFunction;
import io.github.jmcjm.bte.platform.noise.BTESurfaceLevelFunction;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.biome.IBTEBiomeProvider;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import io.github.jmcjm.bte.shared.biome.VanillaClimateSampler;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.shared.platform.PlatformChunkGenerator;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeMap;
import io.github.jmcjm.bte.gen.noise.TerrainNoisePipeline;
import io.github.jmcjm.bte.gen.surface.FrozenSurfaceHelper;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.JigsawStructureData;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;
import io.github.jmcjm.bte.util.helpers.MathHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.shared.dimensions.FixedSpawnPoint;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import lombok.Getter;
import net.minecraft.ReportedException;
import net.minecraft.core.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.carver.CanyonWorldCarver;
import net.minecraft.world.level.levelgen.carver.CaveWorldCarver;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.densityfunction.DensityBufferPool;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.levelgen.material.MaterialRuleContext;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.RuleEvaluator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.NotNull;

import org.jspecify.annotations.Nullable;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

@Getter
public abstract class SharedBTEChunkGenerator extends PlatformChunkGenerator {
    protected abstract SharedWorldGenRegion createWorldGenRegion(
            String presetFolderName, WorldGenLevel worldGenLevel, ChunkAccess chunkAccess);

    protected abstract ChunkBuffer createChunkBuffer(ChunkAccess chunkAccess);

    protected abstract BiomeGenerationSettings getBiomeGenerationSettings(IBiome biome);

    public abstract Boolean checkHasVanillaStructureWithoutLoading(ServerLevel level, ChunkCoordinate chunkCoord);

    public abstract int getHighestBlockYInUnloadedChunk(ServerLevel level, int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow);

    public abstract LocalMaterialData getMaterialInUnloadedChunk(ServerLevel level, int x, int y, int z);

    protected final Holder<NoiseGeneratorSettings> settings;
    protected final IBTEBiomeProvider bteBiomeProvider;
    protected final BTEChunkGenerator internalGenerator;
    protected final DimensionPreset preset;
    protected Registry<Biome> biomeRegistry;
    protected Aquifer.FluidPicker globalFluidPicker = null;
    protected final BTEChunkDecorator chunkDecorator;
    protected volatile CustomStructureCache structureCache = null;
    private final Object structureCacheLock = new Object();
    protected Long seed = 0L;
    /**
     * Seed of this dimension, from the WorldPreset or from {@code /bte dimension create}; empty when it generates from
     * the seed of the world. It is saved with the world, so a Seed that is added to the YAML or changed later leaves
     * existing worlds as they are.
     */
    private final Optional<Long> dimensionSeed;
    /** Not "seed": the biome provider writes that key into the same object, and its value has no meaning. */
    protected static final MapCodec<Optional<Long>> DIMENSION_SEED_CODEC = Codec.LONG.optionalFieldOf("dimension_seed");
    /** Climate noise for underground placement, built with the seed in {@link #setSeed}; null before. */
    private volatile IClimateSampler climateSampler;
    /** The preset's deep dark (VanillaBiome minecraft:deep_dark) is placed on vanilla's depth parameter. */
    private final boolean deepDarkOnVanillaDepth;
    protected final BTEWorldInfo bteWorldInfo;
    /** Noise cave state, published as one immutable object so readers never see a partly built state. */
    private record CaveState(RandomState randomState, BTENoiseRouterData.CaveDensityComponents components) {}
    private volatile @Nullable CaveState caveState = null;
    /** Start of vanilla's spawn search; fixed by the seed, so found once. */
    private volatile @Nullable ChunkPos origin;
    private final Object originLock = new Object();
    // Biome features are fixed once the world is loaded, so the snow/ice skip is resolved once per biome.
    private final Map<Holder<Biome>, Boolean> skipBTEFreezing = new ConcurrentHashMap<>();
    private static final ResourceKey<PlacedFeature> END_SPIKE =
            ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace("end_spike"));
    // Without a list of spikes it takes those of the level, which the fight counts the crystals on.
    private static final EndSpikeFeature DRAGON_FIGHT_SPIKES = new EndSpikeFeature(List.of(), false, Optional.empty());
    private static final ResourceKey<PlacedFeature> FREEZE_TOP_LAYER =
            ResourceKey.create(Registries.PLACED_FEATURE, Identifier.withDefaultNamespace("freeze_top_layer"));

    private static final ResourceKey<WorldCarver> VANILLA_CAVE =
            ResourceKey.create(Registries.CARVER, Identifier.withDefaultNamespace("cave"));
    private static final ResourceKey<WorldCarver> VANILLA_CAVE_EXTRA_UNDERGROUND =
            ResourceKey.create(Registries.CARVER, Identifier.withDefaultNamespace("cave_extra_underground"));
    private static final ResourceKey<WorldCarver> VANILLA_CANYON =
            ResourceKey.create(Registries.CARVER, Identifier.withDefaultNamespace("canyon"));
    /* Indices in the carver list of every vanilla overworld biome (cave, cave_extra_underground, canyon). */
    private static final long VANILLA_CAVE_CARVER_INDEX = 0;
    private static final long VANILLA_CAVE_EXTRA_UNDERGROUND_CARVER_INDEX = 1;
    private static final long VANILLA_CANYON_CARVER_INDEX = 2;
    private final Map<ResourceKey<WorldCarver>, Holder<WorldCarver>> vanillaCarvers = new ConcurrentHashMap<>();
    /** Noise settings for the carver NoiseChunk: the aquifer reads BTE's terrain height. Built on first use. */
    private volatile @Nullable NoiseGeneratorSettings carverNoiseSettings;
    private final AtomicBoolean noiseCaveAquiferWarned = new AtomicBoolean();
    /** UndergroundMaterialRule of the preset's biomes. Built on first use, once a registry is reachable. */
    private volatile @Nullable BiomeMaterialRules biomeMaterialRules;
    private volatile @Nullable OreVeinPlacer oreVeinPlacer;
    /** Top of BTE's terrain at quart resolution, as the aquifer samples it. */
    private final io.github.jmcjm.bte.util.ThreadSafeLRUCache<Long, Integer> aquiferSurfaceCache =
            new io.github.jmcjm.bte.util.ThreadSafeLRUCache<>(16384);

    private final Set<String> loggedFailures = ConcurrentHashMap.newKeySet();

    private static final int TIMING_LOG_INTERVAL = 50;
    private final AtomicInteger fillNoiseCount = new AtomicInteger();
    private final AtomicLong fillNoiseTotalNs = new AtomicLong();
    private final AtomicLong populateNoiseTotalNs = new AtomicLong();
    private final AtomicLong carveWithNoiseTotalNs = new AtomicLong();
    private final AtomicInteger carversCount = new AtomicInteger();
    private final AtomicLong carversTotalNs = new AtomicLong();
    private final AtomicInteger structuresCount = new AtomicInteger();
    private final AtomicLong structuresTotalNs = new AtomicLong();
    private final AtomicInteger decorationCount = new AtomicInteger();
    private final AtomicLong decorationTotalNs = new AtomicLong();
    private final AtomicLong superDecorationTotalNs = new AtomicLong();

    protected SharedBTEChunkGenerator(
            IBTEBiomeProvider bteBiomeProvider,
            Holder<NoiseGeneratorSettings> settings,
            Registry<Biome> biomeRegistry,
            Optional<Long> dimensionSeed
    ) {
        this(bteBiomeProvider, settings, settings.value(), biomeRegistry, dimensionSeed);
    }

    /**
     * @param settingsValue the value of {@code settings}, for a platform that builds the generator while the
     *                      holder is still unbound
     */
    protected SharedBTEChunkGenerator(
            IBTEBiomeProvider bteBiomeProvider,
            Holder<NoiseGeneratorSettings> settings,
            NoiseGeneratorSettings settingsValue,
            Registry<Biome> biomeRegistry,
            Optional<Long> dimensionSeed
    ) {
        super((net.minecraft.world.level.biome.BiomeSource) bteBiomeProvider);
        this.dimensionSeed = dimensionSeed;
        this.bteBiomeProvider = bteBiomeProvider;
        this.settings = settings;
        int minY = settingsValue.noiseSettings().minY();
        int maxY = settingsValue.noiseSettings().height() + minY - 1;
        this.bteWorldInfo = new BTEWorldInfo(minY, maxY);
        this.internalGenerator = new BTEChunkGenerator(
                BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(bteBiomeProvider.getPresetFolderName()),
                (io.github.jmcjm.bte.interfaces.ILayerSource) bteBiomeProvider,
                BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(bteBiomeProvider.getPresetFolderName()),
                bteWorldInfo
        );
        this.preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(bteBiomeProvider.getPresetFolderName());
        this.deepDarkOnVanillaDepth = deepDarkOnVanillaDepth(this.preset);
        this.biomeRegistry = biomeRegistry;
        this.chunkDecorator = new BTEChunkDecorator();
        // NoiseCaveAquifers: Vanilla floods caves to the water level of the biome above, as BTE's terrain fills
        // water to it; without it, or without an aquifer in the noise settings (NoiseCaveAquifersEnabled: false,
        // or legacy caves, where Vanilla has no effect), carvers keep to the preset's WaterLevelMax. With None and
        // modern caves they take only the lava from it.
        // The disabled aquifer still reads this picker, so the gate is the aquifer itself, not the preset flag.
        this.globalFluidPicker = this.preset.getConfig().getNoiseCaveSettings().getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla
                && settingsValue.aquifers().isPresent()
                ? createBiomeFluidPicker(this.internalGenerator, settingsValue)
                : createFluidPicker(settingsValue, this.preset.getConfig().getTerrainSettings().getWaterLevelMax());
    }

    @Override
    protected HolderLookup<StructureSet> prepareStructureSets(HolderLookup<StructureSet> structureSetLookup, RandomState randomState, long seed) {
        if (this.seed == 0L) {
            this.setSeed(BiomeManager.obfuscateSeed(bteSeed(seed)), randomState);
        }
        initCaveComponents(randomState);
        return PresetStructureSets.withPlacements(structureSetLookup, this.preset.getConfig().getStructureSettings());
    }

    @Override
    public ChunkPos getOrigin(RandomState randomState) {
        BlockPos fixedSpawn = FixedSpawnPoint.position(this.preset);
        if (fixedSpawn != null) {
            return ChunkPos.containing(fixedSpawn);
        }
        ChunkPos found = this.origin;
        if (found != null) {
            return found;
        }
        if (this.seed == 0L) {
            return super.getOrigin(randomState);
        }
        synchronized (this.originLock) {
            if (this.origin == null) {
                long start = System.nanoTime();
                Set<ResourceKey<Biome>> oceans = LandSpawnOrigin.oceanBiomes(this.preset.getConfig().getGenerationSettings(),
                        BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.bteBiomeProvider.getPresetFolderName()));
                ChunkPos origin = LandSpawnOrigin.find((SharedBTEBiomeProvider) this.biomeSource, oceans);
                BTELog.info(LogCategory.MAIN, "Spawn search origin for {}: chunk {}, {}, {} ocean biomes excluded ({} ms)",
                        this.preset.getFolderName(), origin.x(), origin.z(), oceans.size(),
                        (System.nanoTime() - start) / 1_000_000);
                this.origin = origin;
            }
            return this.origin;
        }
    }

    /**
     * Sets the BTE seed once. Both underground resolvers (the biome source's and the generator's) get the
     * same climate sampler before either is built, so they place the same biomes. The surface height
     * estimators are installed here because vanilla asks for biomes (structure starts)
     * before any other step.
     */
    public void setSeed(long seed, RandomState randomState) {
        synchronized (this) {
            if (this.seed == 0L) {
                this.seed = seed;
                this.climateSampler = VanillaClimateSampler.create(GameInternals.noises(randomState), seed,
                        this.settings.value().useLegacyRandomSource(), randomState.verticalAnchors());
                bteBiomeProvider.setClimateSampler(this.climateSampler);
                internalGenerator.setClimateSampler(this.climateSampler);
                bteBiomeProvider.setSeed(seed);
                internalGenerator.setSeed(seed);
                installSurfaceHeightEstimators();
            }
        }
    }

    protected void initCaveComponents(RandomState randomState) {
        if (this.caveState != null) return;
        if (!this.preset.getConfig().getCarverSettings().isUseModernCaves()) return;
        synchronized (this) {
            if (this.caveState != null) return;
            NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
            NoiseSettings ns = this.settings.value().noiseSettings();

            boolean regionScaling = this.internalGenerator.hasUndergroundCaveScaling();
            BTENoiseRouterData.CaveDensityComponents components = BTENoiseRouterData.caveDensityComponentsForCarving(
                    GameInternals.noises(randomState), caveCfg,
                    this.preset.getFolderName(), ns.minY(), ns.height() + ns.minY(), regionScaling
            );

            // A RandomState of its own seeds the cave noises from the BTE seed.
            DensityFunction zero = DensityFunctions.zero();
            NoiseRouter caveRouter = new NoiseRouter(zero, zero, zero, zero, zero, zero, zero, components.combined());
            NoiseGeneratorSettings original = this.settings.value();
            RandomState caveRandomState = new RandomState(GameInternals.noises(randomState), this.seed, original.useLegacyRandomSource(),
                    caveRouter, randomState.verticalAnchors());
            this.caveState = new CaveState(caveRandomState, components);
            BTELog.info(LogCategory.MAIN, "Created cave-only RandomState (terrain-independent density, debug components resolved)");
        }
    }

    /**
     * Underground biome resolution needs the lowest ground nearby (the start offset and the depth fade) and the
     * solid-surface height (depth gates). These come from noise-column math, not shadow chunks: a shadow chunk per uncached
     * column would generate every chunk twice. Shadow generation stays where exact block columns matter.
     */
    private void installSurfaceHeightEstimators() {
        bteBiomeProvider.setSurfaceHeightEstimator(this::lowestGroundHeightCached);
        this.internalGenerator.setSurfaceHeightEstimator(this::lowestGroundHeightCached);
        int solidCeilingY = this.settings.value().noiseSettings().minY() + this.internalGenerator.getNoiseSizeY() * 8;
        bteBiomeProvider.setSolidSurfaceHeightEstimator(this::estimateSolidSurfaceHeightCached, solidCeilingY);
        this.internalGenerator.setSolidSurfaceHeightEstimator(this::estimateSolidSurfaceHeightCached, solidCeilingY);
    }

    @Override
    protected void decorateBiomes(WorldGenLevel worldGenLevel, ChunkAccess chunkAccess, StructureManager structureManager) {
        try {
            decorate(worldGenLevel, chunkAccess, structureManager);
        } catch (RuntimeException | Error e) {
            logFailure("decoration", chunkAccess.getPos(), e);
            throw e;
        }
    }

    private void decorate(WorldGenLevel worldGenLevel, ChunkAccess chunkAccess, StructureManager structureManager) {
        long t0 = System.nanoTime();
        TerrainFluidFlow.markAcrossBorders(worldGenLevel, chunkAccess, this.internalGenerator.getCachedBiomeProvider());
        if (!BTE.getEngine().getPluginConfig().getDecorationEnabled()) {
            return;
        }
        ChunkCoordinate chunkBeingDecorated = getChunkCoordinate(worldGenLevel, chunkAccess);
        SharedWorldGenRegion worldGenRegion = createWorldGenRegion(
                this.preset.getFolderName(), worldGenLevel, chunkAccess);
        IBiome biome = this.internalGenerator.getCachedBiomeProvider().getDecorationBiome(chunkBeingDecorated);

        // Vanilla's steps up to the last one with a structure piece in this chunk, BTE's resources, then the rest.
        long tSuper = System.nanoTime();
        SplitBiomeDecoration vanillaDecoration = new SplitBiomeDecoration(this, worldGenLevel, chunkAccess, structureManager, this::featureFailed);
        vanillaDecoration.placeSteps(0, vanillaDecoration.lastStructureStep());
        long superElapsed = System.nanoTime() - tSuper;
        UndergroundBiomeMap undergroundMap =
                this.internalGenerator.buildUndergroundBiomeMap(chunkBeingDecorated, this.bteWorldInfo);
        CustomStructureCache structures = structuresFor(worldGenLevel, chunkAccess);
        worldGenRegion.deferShapes();
        this.chunkDecorator.decorate(chunkBeingDecorated, worldGenRegion, biome.getBiomeSettings(), structures, undergroundMap);
        worldGenRegion.finishShapes();
        tSuper = System.nanoTime();
        vanillaDecoration.placeSteps(vanillaDecoration.lastStructureStep() + 1, vanillaDecoration.stepCount() - 1);
        superElapsed += System.nanoTime() - tSuper;
        superDecorationTotalNs.addAndGet(superElapsed);
        // Neighbouring chunks decorated before this one placed its structures can leave plants on its paths.
        StructurePathPlantCleaner.clearChunk(worldGenLevel, chunkAccess.getPos(), structureManager);

        // BTE's own snow/ice pass is skipped where vanilla's minecraft:freeze_top_layer ran above, or BTE's
        // temperature-based snow height would fight vanilla's one-layer rule. Vanilla decides once per chunk
        // by the biome at the chunk origin (minimum x and z, bottom of the world), so the same biome decides here.
        BlockPos decorationOrigin = SectionPos.of(chunkAccess.getPos(), worldGenLevel.getMinSectionY()).origin();
        if (!isFrozenByVanilla(worldGenLevel.registryAccess(), worldGenLevel.getBiome(decorationOrigin))) {
            worldGenRegion.deferShapes();
            this.chunkDecorator.doSnowAndIce(worldGenRegion, chunkBeingDecorated);
            worldGenRegion.finishShapes();
        }
        worldGenRegion.deferShapes();
        worldGenRegion.freezeDecoratedNeighbours(chunk -> columnFreezer(worldGenLevel, worldGenRegion, chunk));
        worldGenRegion.finishShapes();
        if (this.preset.getConfig().getDimensionSettings().isCreateDragonFight()) {
            placeDragonFightSpikes(worldGenLevel, chunkAccess.getPos(), worldGenLevel.getBiome(decorationOrigin));
        }
        long totalElapsed = System.nanoTime() - t0;
        decorationTotalNs.addAndGet(totalElapsed);
        int count = decorationCount.incrementAndGet();
        if (count % TIMING_LOG_INTERVAL == 0) {
            BTELog.info(LogCategory.PERFORMANCE, "decoration #{} avg={}ms (superDecorate avg={}ms)", count,
                    String.format("%.1f", decorationTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", superDecorationTotalNs.get() / 1_000_000.0 / count));
        }
    }

    protected CustomStructureCache structuresFor(WorldGenLevel level, ChunkAccess chunk) {
        CustomStructureCache structures = getStructureCache(level.getLevel().getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).getParent());
        return GameInternals.isChunkOfWorld(level, chunk) ? structures : structures.forThrowawayChunks();
    }

    /** A feature of the biome threw an exception; a world stops there with this report. */
    protected void featureFailed(String feature, ReportedException failure) {
        throw failure;
    }

    /** The obsidian pillars with the end crystals, for {@code CreateDragonFight}; the fight itself builds everything else. */
    private void placeDragonFightSpikes(WorldGenLevel worldGenLevel, ChunkPos chunk, Holder<Biome> originBiome) {
        if (!worldGenLevel.dimensionType().hasEnderDragonFight()) {
            return;
        }
        PlacedFeature vanillaSpikes = worldGenLevel.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getValue(END_SPIKE);
        if (vanillaSpikes != null && getBiomeGenerationSettings(originBiome).hasFeature(vanillaSpikes)) {
            return; // minecraft:the_end has placed them already
        }
        DRAGON_FIGHT_SPIKES.place(worldGenLevel, this, worldGenLevel.getRandom(), chunk.getWorldPosition());
    }

    /**
     * True when BTE's snow/ice pass has to leave a chunk alone whose decoration origin is in
     * {@code originBiome}: the biome gets vanilla's minecraft:freeze_top_layer (checked on its actual
     * generation settings, exactly like the feature's BiomeFilter), or it is a template biome, which
     * keeps vanilla's own decoration.
     */
    public boolean isFrozenByVanilla(RegistryAccess registryAccess, Holder<Biome> originBiome) {
        return this.skipBTEFreezing.computeIfAbsent(originBiome, biome -> {
            if (isTemplateBiome(biome)) {
                return true;
            }
            PlacedFeature freezeTopLayer = registryAccess.lookupOrThrow(Registries.PLACED_FEATURE)
                    .getValue(FREEZE_TOP_LAYER);
            return freezeTopLayer != null && getBiomeGenerationSettings(biome).hasFeature(freezeTopLayer);
        });
    }

    /** How the decoration of {@code chunk} has laid its snow and ice, for a single column; null if it lays none. */
    private SharedWorldGenRegion.@Nullable ColumnFreezer columnFreezer(WorldGenLevel level, SharedWorldGenRegion region, ChunkPos chunk) {
        Holder<Biome> originBiome = level.getBiome(SectionPos.of(chunk, level.getMinSectionY()).origin());
        if (!isFrozenByVanilla(level.registryAccess(), originBiome)) {
            return (x, z) -> FrozenSurfaceHelper.freezeColumn(region, x, z);
        }
        PlacedFeature freezeTopLayer = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).getValue(FREEZE_TOP_LAYER);
        if (freezeTopLayer == null || !getBiomeGenerationSettings(originBiome).hasFeature(freezeTopLayer)) {
            return null;
        }
        return (x, z) -> freezeColumnLikeVanilla(level, x, z);
    }

    /** One column of {@link net.minecraft.world.level.levelgen.feature.SnowAndFreezeFeature}, which only does whole chunks. */
    private static void freezeColumnLikeVanilla(WorldGenLevel level, int x, int z) {
        BlockPos top = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        BlockPos below = top.below();
        Biome biome = level.getBiome(top).value();
        if (biome.shouldFreeze(level, below, false)) {
            level.setBlock(below, Blocks.ICE.defaultBlockState(), 2);
        }
        if (biome.shouldSnow(level, top)) {
            level.setBlock(top, Blocks.SNOW.defaultBlockState(), 2);
            BlockState ground = level.getBlockState(below);
            if (ground.hasProperty(BlockStateProperties.SNOWY)) {
                level.setBlock(below, ground.setValue(BlockStateProperties.SNOWY, true), 2);
            }
        }
    }

    private boolean isTemplateBiome(Holder<Biome> biome) {
        IBiome[] presetBiomes = BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.bteBiomeProvider.getPresetFolderName());
        if (presetBiomes == null) {
            return false;
        }
        for (IBiome presetBiome : presetBiomes) {
            if (presetBiome instanceof SharedBiome sharedBiome
                    && biome.is(sharedBiome.getBiomeHolder().key())) {
                return presetBiome.getBiomeSettings().getIdentitySettings().isTemplateForBiome();
            }
        }
        return false;
    }

    public void saveStructureCache() {
        if (this.chunkDecorator.getIsSaveRequired() && this.structureCache != null) {
            this.structureCache.saveToDisk(chunkDecorator);
        }
    }

    public CustomStructureCache getStructureCache(Path worldSaveFolder) {
        // Decoration runs on many chunk gen threads at once. Without this lock they all see a
        // null cache and each build their own, loading every structure data region file in parallel.
        CustomStructureCache cache = this.structureCache;
        if (cache == null) {
            synchronized (this.structureCacheLock) {
                cache = this.structureCache;
                if (cache == null) {
                    cache = BTE.getEngine().createCustomStructureCache(
                            this.preset.getFolderName(),
                            worldSaveFolder,
                            this.seed,
                            CustomStructureType.BO4 == this.preset.getConfig().getResourceSettings().getCustomStructureType());
                    this.structureCache = cache;
                }
            }
        }
        return cache;
    }

    private static ChunkCoordinate getChunkCoordinate(WorldGenLevel worldGenLevel, ChunkAccess chunkAccess) {
        int worldX = chunkAccess.getPos().x() * Constants.CHUNK_SIZE;
        int worldZ = chunkAccess.getPos().z() * Constants.CHUNK_SIZE;

        WorldgenRandom worldgenRandom = new WorldgenRandom(worldGenLevel.getRandom());
        worldgenRandom.setDecorationSeed(worldGenLevel.getSeed(), worldX, worldZ);

        return ChunkCoordinate.fromBlockCoords(worldX, worldZ);
    }

    @Override
    public CompletableFuture<ChunkAccess> createStructures(
            HolderGetter.Provider registryAccess,
            ChunkGeneratorStructureState chunkGeneratorStructureState,
            StructureManager structureManager,
            ChunkAccess chunkAccess,
            StructureTemplateManager structureTemplateManager,
            ResourceKey<Level> level
    ) {
        // Structure starts run on the background executor; the time covers the call until that work completes.
        long t0 = System.nanoTime();
        Set<Structure> existing = PresetVillages.startsIn(chunkAccess);
        return super.createStructures(registryAccess, chunkGeneratorStructureState, structureManager, chunkAccess, structureTemplateManager, level)
                .thenApply(chunk -> {
                    PresetVillages.resize(chunk, existing, this::villageSizeAt, this, registryAccess, chunkGeneratorStructureState.randomState(),
                            structureTemplateManager, chunkGeneratorStructureState.getLevelSeed(), level);
                    return chunk;
                })
                .whenComplete((chunk, error) -> {
                    if (error != null) {
                        logFailure("structures", chunkAccess.getPos(), error);
                    }
                    long elapsed = System.nanoTime() - t0;
                    structuresTotalNs.addAndGet(elapsed);
                    int count = structuresCount.incrementAndGet();
                    if (count % TIMING_LOG_INTERVAL == 0) {
                        BTELog.info(LogCategory.PERFORMANCE, "createStructures #{} avg={}ms", count,
                                String.format("%.1f", structuresTotalNs.get() / 1_000_000.0 / count));
                    }
                });
    }

    private int villageSizeAt(BlockPos pos) {
        return this.internalGenerator.getCachedBiomeProvider()
                .getNoiseBiomeConfig(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getZ()), false)
                .getStructureSettings().getVillageSize();
    }

    /** Vanilla's overworld fluid picker: lava below Y -54, the default fluid up to {@code fluidLevel} above. */
    private static Aquifer.FluidPicker createFluidPicker(NoiseGeneratorSettings noiseGeneratorSettings, int fluidLevel) {
        Aquifer.FluidStatus fluidStatus = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        int i = fluidLevel;
        Aquifer.FluidStatus fluidStatus2 = new Aquifer.FluidStatus(i, noiseGeneratorSettings.defaultFluid());
        return (j, k, l) -> {
            if (k < Math.min(-54, i)) {
                return fluidStatus;
            }
            return fluidStatus2;
        };
    }

    /**
     * The fluid picker for {@code NoiseCaveAquifers: Vanilla}: vanilla's lava below Y -54, above that the
     * {@code WaterLevelMax} and water block ({@code WaterBlock} with {@code ReplacedBlocks} at that Y) of the
     * BTE biome at the quart column, so at a border the cave level can follow the neighbouring biome for up
     * to 3 blocks. {@code WaterLevelMin} is not applied: the aquifer's pockets take their fluid from this
     * too, and vanilla has them at any depth.
     */
    private static Aquifer.FluidPicker createBiomeFluidPicker(BTEChunkGenerator internalGenerator, NoiseGeneratorSettings noiseGeneratorSettings) {
        Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        BlockState defaultFluid = noiseGeneratorSettings.defaultFluid();
        ThreadLocal<BiomeFluidColumn> columns = ThreadLocal.withInitial(BiomeFluidColumn::new);
        return (x, y, z) -> {
            BiomeFluidColumn column = columns.get();
            int quartX = x >> 2;
            int quartZ = z >> 2;
            if (column.surface == null || column.quartX != quartX || column.quartZ != quartZ) {
                column.surface = internalGenerator.getCachedBiomeProvider().getNoiseBiome(quartX, quartZ)
                        .getBiomeSettings().getSurfaceSettings();
                column.quartX = quartX;
                column.quartZ = quartZ;
                column.water = null;
            }
            SurfaceSettings surface = column.surface;
            int level = surface.getWaterLevelMax();
            if (y < Math.min(-54, level)) {
                return lava;
            }
            LocalMaterialData water = surface.getWaterBlockReplaced(y);
            if (water != column.water) {
                BlockState state = water instanceof SharedMaterialData material ? material.getState() : null;
                column.water = water;
                column.status = new Aquifer.FluidStatus(level, state != null ? state : defaultFluid);
            }
            return column.status;
        };
    }

    /** Per-thread memo of {@link #createBiomeFluidPicker}: the aquifer asks for many blocks of one column in a row. */
    private static final class BiomeFluidColumn {
        private int quartX;
        private int quartZ;
        private @Nullable SurfaceSettings surface;
        private @Nullable LocalMaterialData water;
        private Aquifer.FluidStatus status;
    }

    /**
     * The pre-26.1 CARVERS step: BTE legacy carvers plus the vanilla carvers of template biomes,
     * or, with modern caves, only the vanilla carvers that noise caves do not replace: modded
     * carvers and, with RavinesEnabled, the vanilla canyon.
     */
    private void applyCarvers(ChunkAccess chunkAccess, Blender blender, RandomState randomState,
                              @Nullable WorldGenRegion carverBiomeRegion, StructureManager structureManager,
                              TerrainFluidFlow fluidFlow) {
        long t0 = System.nanoTime();
        if (this.preset.getConfig().getCarverSettings().isUseModernCaves()) {
            applyVanillaCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager, true, fluidFlow);
            long elapsed = System.nanoTime() - t0;
            carversTotalNs.addAndGet(elapsed);
            int count = carversCount.incrementAndGet();
            if (count % TIMING_LOG_INTERVAL == 0) {
                BTELog.info(LogCategory.PERFORMANCE, "applyCarvers(modern) #{} avg={}ms", count,
                        String.format("%.1f", carversTotalNs.get() / 1_000_000.0 / count));
            }
            return;
        }

        handleBTECarvers(bteSeed(randomState.seed()), chunkAccess);
        applyVanillaCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager, false, fluidFlow);
    }

    /**
     * Vanilla {@code NoiseBasedChunkGenerator.generateCarvers} semantics with a lazy NoiseChunk: BTE-built
     * biomes carry no carvers, so for most chunks nothing is carved and the NoiseChunk, needed only to
     * apply the carving mask, is never built.
     *
     * @param modernCaves noise caves replace the vanilla default carvers; the carver index stays
     *                    positional so surviving (modded) carvers keep their vanilla seeds.
     *                    The legacy path counts carved carvers only.
     */
    private void applyVanillaCarvers(ChunkAccess chunkAccess, Blender blender, RandomState randomState,
                                     @Nullable WorldGenRegion carverBiomeRegion, StructureManager structureManager, boolean modernCaves,
                                     TerrainFluidFlow fluidFlow) {
        NoiseBiomeResolver biomeResolver = this.getBiomeSource().createUncachedResolver(randomState);
        WorldgenRandom worldgenRandom = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        ChunkPos chunkPos = chunkAccess.getPos();
        VerticalAnchor.Context context = randomState.verticalAnchors();
        long carverSeed = bteSeed(randomState.seed());
        CarvingMask carvingMask = null;
        Holder<WorldCarver> vanillaCanyon = modernCaves && this.preset.getConfig().getCarverSettings().isRavinesEnabled()
                ? getVanillaCarver(structureManager, VANILLA_CANYON) : null;
        boolean vanillaCaveCarvers = modernCaves && this.preset.getConfig().getNoiseCaveSettings().isVanillaCarvers();
        Holder<WorldCarver> vanillaCave = vanillaCaveCarvers ? getVanillaCarver(structureManager, VANILLA_CAVE) : null;
        Holder<WorldCarver> vanillaCaveExtra = vanillaCaveCarvers
                ? getVanillaCarver(structureManager, VANILLA_CAVE_EXTRA_UNDERGROUND) : null;

        for (int j2 = -8; j2 <= 8; ++j2) {
            for (int k2 = -8; k2 <= 8; ++k2) {
                ChunkPos chunkPos2 = new ChunkPos(chunkPos.x() + j2, chunkPos.z() + k2);
                BiomeGenerationSettings biomeGenerationSettings = carverBiomeRegion != null
                        ? carverBiomeRegion.getChunk(chunkPos2.x(), chunkPos2.z()).carverBiome(() ->
                                this.getBiomeGenerationSettingsForCarver(biomeResolver, chunkPos2))
                        : this.getBiomeGenerationSettingsForCarver(biomeResolver, chunkPos2);
                int m = 0;
                boolean hasCanyon = false;
                boolean hasCave = false;
                for (Holder<WorldCarver> carver : biomeGenerationSettings.getCarvers()) {
                    // Noise caves or BTE's legacy carvers replace the vanilla default carvers that
                    // template biomes carry. Noise caves do not replace the vanilla canyon, so it is kept
                    // when ravines are enabled, and NoiseCaveVanillaCarvers keeps minecraft:cave.
                    boolean keep = (vanillaCanyon != null && carver.is(VANILLA_CANYON))
                            || (vanillaCave != null && carver.is(VANILLA_CAVE));
                    if (!carver.isBound() || (isDefaultCaveOrRavine(carver) && !keep)) {
                        if (modernCaves) {
                            ++m;
                        }
                        continue;
                    }
                    WorldCarver worldCarver = carver.value();
                    hasCanyon |= worldCarver instanceof CanyonWorldCarver;
                    hasCave |= worldCarver instanceof CaveWorldCarver;
                    carvingMask = carveFrom(worldCarver, carverSeed + (long) m, chunkAccess, chunkPos2, context, worldgenRandom,
                            carvingMask);
                    ++m;
                }
                // BTE-built biomes carry no carvers: run the vanilla canyon with the carver index it
                // has in every vanilla overworld biome, so canyons start where vanilla's do. A biome
                // with its own (e.g. modded) canyon-type carver keeps only that one.
                // NoiseCaveVanillaCarvers: the same for vanilla's two cave carvers, unless the biome has its own
                // cave-type carver (template biomes carry both).
                if (vanillaCave != null && !hasCave) {
                    carvingMask = carveFrom(vanillaCave.value(), carverSeed + VANILLA_CAVE_CARVER_INDEX, chunkAccess, chunkPos2,
                            context, worldgenRandom, carvingMask);
                    if (vanillaCaveExtra != null) {
                        carvingMask = carveFrom(vanillaCaveExtra.value(), carverSeed + VANILLA_CAVE_EXTRA_UNDERGROUND_CARVER_INDEX,
                                chunkAccess, chunkPos2, context, worldgenRandom, carvingMask);
                    }
                }
                if (vanillaCanyon != null && !hasCanyon) {
                    carvingMask = carveFrom(vanillaCanyon.value(), carverSeed + VANILLA_CANYON_CARVER_INDEX, chunkAccess, chunkPos2,
                            context, worldgenRandom, carvingMask);
                }
            }
        }

        if (carvingMask != null && !carvingMask.isEmpty()) {
            boolean dryCaves = modernCaves
                    && this.preset.getConfig().getNoiseCaveSettings().getNoiseCaveAquifers() == NoiseCaveAquifers.None;
            try (NoiseChunk noiseChunk = this.createNoiseChunk(chunkAccess, structureManager, blender, randomState)) {
                applyCarvingMask(chunkAccess, carvingMask, randomState, this.settings.value().materialRule().value(),
                        noiseChunk, blender.getCarvingFilter(), fluidFlow, dryCaves ? this.globalFluidPicker : null);
            }
        }
    }

    /** Vanilla carver seeding: one large-feature seed per carver index and start chunk. */
    private static CarvingMask carveFrom(WorldCarver worldCarver, long seed, ChunkAccess chunkAccess, ChunkPos startChunkPos,
                                         VerticalAnchor.Context context, WorldgenRandom worldgenRandom, @Nullable CarvingMask carvingMask) {
        worldgenRandom.setLargeFeatureSeed(seed, startChunkPos.x(), startChunkPos.z());
        if (worldCarver.isStartChunk(worldgenRandom)) {
            if (carvingMask == null) {
                carvingMask = createCarvingMask(chunkAccess, context);
            }
            worldCarver.carve(context, worldgenRandom, chunkAccess.getPos(), startChunkPos, carvingMask);
        }
        return carvingMask;
    }

    /** A vanilla carver by key, or null if it is not registered. */
    private @Nullable Holder<WorldCarver> getVanillaCarver(StructureManager structureManager, ResourceKey<WorldCarver> key) {
        Holder<WorldCarver> carver = this.vanillaCarvers.get(key);
        if (carver == null) {
            carver = structureManager.registryAccess().lookupOrThrow(Registries.CARVER).get(key).orElse(null);
            if (carver != null) {
                this.vanillaCarvers.put(key, carver);
            }
        }
        return carver;
    }

    private BiomeGenerationSettings getBiomeGenerationSettingsForCarver(NoiseBiomeResolver biomeResolver, ChunkPos chunkPos) {
        return this.getBiomeGenerationSettings(biomeResolver.getNoiseBiome(
                QuartPos.fromBlock(chunkPos.getMinBlockX()), 0, QuartPos.fromBlock(chunkPos.getMinBlockZ())));
    }

    /** Same bounds as vanilla: carvers stay out of the bottom layer and the top 7 blocks. */
    private static CarvingMask createCarvingMask(ChunkAccess chunkAccess, VerticalAnchor.Context context) {
        LevelHeightAccessor heightAccessor = chunkAccess.getHeightAccessorForGeneration();
        int protectedBlocksOnTop = chunkAccess.isUpgrading() ? 0 : 7;
        int minY = Math.max(context.minY(), heightAccessor.getMinY()) + 1;
        int maxY = Math.min(context.maxY(), heightAccessor.getMaxY()) - protectedBlocksOnTop;
        return new CarvingMask(minY, maxY);
    }

    /**
     * Applies a carving mask to a chunk whose terrain is already built. This is the 26.3
     * {@code NoiseBasedChunkGenerator.applyCarvingMask}: since 26.4 vanilla folds carving into
     * its own column fill, which BTE does not use because BTE fills the terrain itself.
     * The aquifer decides what a carved block becomes, and dirt under carved-away grass gets
     * the material rule's top material.
     *
     * @param dryCaves with {@code NoiseCaveAquifers: None}, the preset's fluid picker, which then replaces the aquifer:
     *                 carved rock becomes air, or lava below Y -54. A sea, river or lake is not carved, and fills what
     *                 is carved out of its bed straight below it. Null: the aquifer decides
     */
    static void applyCarvingMask(ChunkAccess chunk, CarvingMask mask, RandomState randomState, MaterialRule materialRule,
                                 NoiseChunk noiseChunk, CarvingMask.@Nullable Filter filter, TerrainFluidFlow fluidFlow,
                                 Aquifer.@Nullable FluidPicker dryCaves) {
        if (filter != null) {
            mask.applyFilter(filter);
        }
        ChunkPos chunkPos = chunk.getPos();
        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos helperPos = new BlockPos.MutableBlockPos();
        Aquifer aquifer = noiseChunk.aquifer();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                CarvingMask.Column column = mask.getColumn(x, z);
                int worldX = chunkPos.getBlockX(x);
                int worldZ = chunkPos.getBlockZ(z);
                // Grass is tracked per run of carved blocks, as the 26.3 mask visitor did.
                boolean hasGrass = false;
                for (int worldY = mask.maxY(); worldY >= mask.minY(); worldY--) {
                    if (!column.isCarved(worldY)) {
                        hasGrass = false;
                        continue;
                    }
                    blockPos.set(worldX, worldY, worldZ);
                    BlockState blockState = chunk.getBlockState(blockPos);
                    if (blockState.is(BlockTags.UNCARVABLE)) continue;
                    if (blockState.is(Blocks.GRASS_BLOCK) || blockState.is(Blocks.MYCELIUM)) {
                        hasGrass = true;
                    }
                    // The mask also runs through finished caves and the open air of valleys, where fluid would hang
                    // without support.
                    BlockState state;
                    if (blockState.isAir()) {
                        state = blockState;
                    } else if (dryCaves != null) {
                        if (blockState.liquid()) continue;
                        BlockState fluid = dryCaves.computeFluid(worldX, worldY, worldZ).at(worldY);
                        // By height too: the WaterBlock of the preset can be lava.
                        boolean deepLava = worldY < -54 && fluid.is(Blocks.LAVA);
                        BlockState above = chunk.getBlockState(helperPos.setWithOffset(blockPos, Direction.UP));
                        if (!deepLava && above.liquid()) {
                            chunk.setBlockState(blockPos, above);
                            fluidFlow.terrainFluidInCarvedBed(blockPos);
                            continue;
                        }
                        state = deepLava ? fluid : NoiseColumn.AIR;
                    } else {
                        state = aquifer.computeSubstance(worldX, worldY, worldZ, 0.0);
                    }
                    if (state == NoiseColumn.SOLID) continue;
                    chunk.setBlockState(blockPos, state);
                    if (!state.getFluidState().isEmpty()) {
                        fluidFlow.aquiferFluid(x, worldY, z);
                    } else if (!blockState.isAir()) {
                        fluidFlow.carvedDry(x, worldY, z);
                    }
                    if (dryCaves == null && aquifer.shouldScheduleFluidUpdate() && !state.getFluidState().isEmpty()) {
                        TerrainFluidFlow.markOnce(chunk, blockPos);
                    }
                    if (hasGrass) {
                        helperPos.setWithOffset(blockPos, Direction.DOWN);
                        if (chunk.getBlockState(helperPos).is(Blocks.DIRT)) {
                            BlockState topMaterial = topMaterial(materialRule, randomState, chunk, noiseChunk.cachingSamplers(),
                                    helperPos, !state.getFluidState().isEmpty());
                            if (topMaterial != null) {
                                chunk.setBlockState(helperPos, topMaterial);
                                if (!topMaterial.getFluidState().isEmpty()) {
                                    TerrainFluidFlow.markOnce(chunk, helperPos);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * The material rule's block for a surface block at {@code pos}: the 26.3
     * {@code MaterialSystem.topMaterial}, which 26.4 removed. Biomes come from the chunk.
     */
    private static @Nullable BlockState topMaterial(MaterialRule materialRule, RandomState randomState, ChunkAccess chunk,
                                                    DensitySamplerSet densitySamplers, BlockPos pos, boolean underFluid) {
        int blockX = pos.getX();
        int blockY = pos.getY();
        int blockZ = pos.getZ();
        DensityVolume volume = new DensityVolume(1, 1, 1, blockX, blockY, blockZ);
        MaterialRuleContext context = GameInternals.materialRuleContext(randomState, volume, densitySamplers, chunk);
        RuleEvaluator rule = materialRule.compile(context);
        int localX = SectionPos.sectionRelative(blockX);
        int localZ = SectionPos.sectionRelative(blockZ);
        int gradientX = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, Math.min(localX + 1, 15), localZ)
                - chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, Math.max(localX - 1, 0), localZ);
        int gradientZ = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, Math.min(localZ + 1, 15))
                - chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, localX, Math.max(localZ - 1, 0));
        context.updateXZ(blockX, blockZ, gradientX, gradientZ);
        context.updateY(1, 1, underFluid ? blockY + 1 : Integer.MIN_VALUE, blockY);
        return rule.tryApply(blockX, blockY, blockZ);
    }

    private static final List<String> DEFAULT_CAVES_AND_RAVINES = List.of(
            "minecraft:cave", "minecraft:underwater_cave", "minecraft:nether_cave",
            "minecraft:canyon", "minecraft:underwater_canyon");

    private static boolean isDefaultCaveOrRavine(Holder<WorldCarver> carver) {
        String key = carver.unwrapKey().map(k -> k.identifier().toString()).orElse("");
        return DEFAULT_CAVES_AND_RAVINES.contains(key);
    }

    /**
     * Whether the biome carries a carver that replaces BTE's legacy caves ({@code ravines == false})
     * or ravines ({@code ravines == true}). Only non-default carvers count, e.g. a cave mod's
     * carver: canyon-type ones replace BTE ravines, every other type replaces BTE caves. The
     * default vanilla carvers never disable BTE's, because BTE's carvers replace them.
     */
    private static boolean hasCustomCarverReplacing(Iterable<Holder<WorldCarver>> carvers, boolean ravines) {
        for (Holder<WorldCarver> carver : carvers) {
            if (carver.isBound() && !isDefaultCaveOrRavine(carver)
                    && (carver.value() instanceof CanyonWorldCarver) == ravines) {
                return true;
            }
        }
        return false;
    }

    /** The seed BTE generates this dimension from, in a world with the seed {@code worldSeed}. */
    public long bteSeed(long worldSeed) {
        return this.dimensionSeed.orElse(worldSeed);
    }

    private void handleBTECarvers(long seed, ChunkAccess chunkAccess) {
        IBiome biome = this.internalGenerator.getCachedBiomeProvider().getNoiseBiome(chunkAccess.getPos().x() << 2, chunkAccess.getPos().z() << 2);
        BiomeGenerationSettings biomegenerationsettings = getBiomeGenerationSettings(biome);
        Iterable<Holder<WorldCarver>> iterable = biomegenerationsettings.getCarvers();

        boolean cavesEnabled = this.preset.getConfig().getCarverSettings().isCavesEnabled()
                && !hasCustomCarverReplacing(iterable, false);
        boolean ravinesEnabled = this.preset.getConfig().getCarverSettings().isRavinesEnabled()
                && !hasCustomCarverReplacing(iterable, true);

        // The legacy carvers only use the mask to skip blocks they already carved in this pass,
        // so an empty one is created here.
        ChunkBuffer chunkBuffer = createChunkBuffer(chunkAccess);
        internalGenerator.carve(
                chunkBuffer,
                seed,
                new BitSet(),
                cavesEnabled,
                ravinesEnabled
        );
    }

    private NoiseChunk createNoiseChunk(ChunkAccess chunkAccess, StructureManager structureManager, Blender blender, RandomState randomState) {
        NoiseSettings noiseSettings = this.settings.value().noiseSettings().clampToHeightAccessor(chunkAccess.getHeightAccessorForGeneration());
        ChunkPos pos = chunkAccess.getPos();
        DensityVolume volume = new DensityVolume(16, noiseSettings.height(), 16, pos.getMinBlockX(), noiseSettings.minY(), pos.getMinBlockZ());
        ContextMap.Builder samplerFields = ContextMap.builder().set(Beardifier.CONTEXT_KEY, Beardifier.forStructuresInChunk(structureManager, pos));
        if (!blender.isEmpty()) {
            Blender.OutputBuffer blendBuffer = blender.blendOffsetAndFactor(volume);
            samplerFields.set(Blender.CONTEXT_KEY, blender)
                    .set(Blender.ALPHA_KEY, blendBuffer.createAlphaSampler())
                    .set(Blender.OFFSET_KEY, blendBuffer.createOffsetSampler());
        }
        // A NoiseChunk samples its final density over the whole volume when it is
        // built. BTE only needs the aquifer and the cached samplers here (the terrain is BTE's),
        // so a constant density keeps that pass trivial.
        return new NoiseChunk(randomState, volume, samplerFields.build(), DensityFunctions.constant(1.0F),
                this.getCarverNoiseSettings().aquifers().orElse(null), this.globalFluidPicker);
    }

    /**
     * A NoiseChunk for its aquifer only, for noise caves. The aquifer reads neither the structures
     * (beardifier) nor the blender: those enter the final density, which is constant here.
     */
    private NoiseChunk createAquiferNoiseChunk(ChunkAccess chunkAccess, RandomState randomState) {
        NoiseSettings noiseSettings = this.settings.value().noiseSettings().clampToHeightAccessor(chunkAccess.getHeightAccessorForGeneration());
        ChunkPos pos = chunkAccess.getPos();
        DensityVolume volume = new DensityVolume(16, noiseSettings.height(), 16, pos.getMinBlockX(), noiseSettings.minY(), pos.getMinBlockZ());
        return new NoiseChunk(randomState, volume, ContextMap.EMPTY, DensityFunctions.constant(1.0F),
                this.getCarverNoiseSettings().aquifers().orElse(null), this.globalFluidPicker);
    }

    private NoiseGeneratorSettings getCarverNoiseSettings() {
        NoiseGeneratorSettings carverSettings = this.carverNoiseSettings;
        if (carverSettings == null) {
            synchronized (this) {
                carverSettings = this.carverNoiseSettings;
                if (carverSettings == null) {
                    carverSettings = withBTETerrainAquifer(this.settings.value());
                    this.carverNoiseSettings = carverSettings;
                }
            }
        }
        return carverSettings;
    }

    /**
     * The vanilla aquifer estimates the terrain height from vanilla's overworld router
     * (preliminary_surface_level, and the depth in the deep dark exclusion), which has nothing
     * to do with BTE's terrain: carved blocks were flooded wherever vanilla's terrain is lower.
     * Both inputs are replaced by BTE's terrain height; the aquifer noises and the erosion part
     * of the exclusion stay vanilla's.
     *
     * <p>With {@code NoiseCaveAquifers: Vanilla} the deep dark exclusion takes the erosion and depth
     * the underground biome placement uses instead, see {@link #deepDarkExclusion}.</p>
     */
    private NoiseGeneratorSettings withBTETerrainAquifer(NoiseGeneratorSettings settings) {
        if (settings.aquifers().isEmpty()) {
            return settings;
        }
        Aquifer.Config aquifers = settings.aquifers().get();
        int minY = settings.noiseSettings().minY();
        int maxY = minY + settings.noiseSettings().height() - 1;
        DensityFunction surfaceLevel = new BTESurfaceLevelFunction(this::getAquiferSurfaceLevel, minY, maxY);
        // Vanilla depth is a y gradient of -1/128 per block plus a terrain offset that puts its
        // zero at the surface; here the zero is BTE's surface.
        DensityFunction blockY = DensityFunctions.yClampedGradient(-4064, 4064, -4064.0F, 4064.0F);
        DensityFunction depth = DensityFunctions.mul(DensityFunctions.add(surfaceLevel, DensityFunctions.mul(blockY,
                DensityFunctions.constant(-1.0F))), DensityFunctions.constant(1.0F / 128.0F));
        DensityFunction exclusion = this.preset.getConfig().getNoiseCaveSettings().getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla
                ? new BTEPositionFunction(this::deepDarkExclusion, -3.0F, 3.0F)
                : OverworldBiomeBuilder.deepDarkRegion(settings.noiseRouter().erosion(), depth);
        Aquifer.Config bteAquifers = new Aquifer.Config(
                aquifers.barrierNoise(),
                aquifers.fluidLevelFloodednessNoise(),
                aquifers.fluidLevelSpreadNoise(),
                aquifers.lavaNoise(),
                exclusion,
                surfaceLevel
        );
        return new NoiseGeneratorSettings(settings.noiseSettings(), settings.defaultFluid(),
                settings.noiseRouter(), settings.materialRule(), settings.spawnTarget(), settings.seaLevel(),
                settings.disableMobGeneration(), Optional.of(bteAquifers), settings.useLegacyRandomSource(),
                settings.debugFunctions());
    }

    /**
     * Vanilla's {@code OverworldBiomeBuilder.deepDarkRegion} (where the aquifer forms no pockets) on the
     * inputs of the {@code Climate} underground placement, at the quart-aligned column, so the deep dark
     * it places stays dry as in vanilla. The world's own erosion router is seeded differently and would
     * not line up with the biome. The depth is the one the preset's deep dark is placed on.
     */
    private double deepDarkExclusion(int blockX, int blockY, int blockZ) {
        IClimateSampler climate = this.climateSampler;
        if (climate == null) {
            return -1.0;
        }
        int columnX = blockX & ~3;
        int columnZ = blockZ & ~3;
        double erosion = climate.erosion(columnX, columnZ);
        double depth = this.deepDarkOnVanillaDepth
                ? climate.depth(columnX, blockY, columnZ)
                : (this.estimateSolidSurfaceHeightCached(columnX, columnZ) - blockY) / 128.0;
        return Math.min(-0.225 - erosion, Math.max(depth - 0.9, 0.0));
    }

    private static boolean deepDarkOnVanillaDepth(DimensionPreset preset) {
        if (preset.getConfig().getGenerationSettings().getUndergroundBiomePlacement() != UndergroundBiomePlacement.Climate) {
            return false;
        }
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            UndergroundBiomeSettings underground = config.getUndergroundSettings();
            if (underground != null && underground.isUndergroundBiome()
                    && "minecraft:deep_dark".equals(config.getIdentitySettings().getVanillaBiome())) {
                return underground.getSurfaceDepthReference() == SurfaceDepthReference.Vanilla;
            }
        }
        return false;
    }

    /**
     * Vanilla's preliminary_surface_level (find_top_surface, cell height 8) evaluated on BTE's
     * terrain density: the highest solid noise grid point of the column, ignoring water.
     * The aquifer samples quart corners, where BTE's interpolated density is the noise column
     * value itself, so one cached noise column per quart is exact.
     *
     * <p>With {@code NoiseCaveAquifers: Vanilla} and {@code NoiseCaveAquiferSurfaceDepth} above 0, the level is
     * lowered to the smooth reference: BTE's smooth column centre minus that many units of its smooth
     * density, on the same grid, never above the terrain top.</p>
     */
    private int getAquiferSurfaceLevel(int blockX, int blockZ) {
        int quartX = blockX >> 2;
        int quartZ = blockZ >> 2;
        Long key = quartCacheKey(quartX, quartZ);
        Integer cached = this.aquiferSurfaceCache.get(key);
        if (cached != null) {
            return cached;
        }
        int noiseSizeY = this.internalGenerator.getNoiseSizeY();
        double[] column = this.internalGenerator.getNoiseColumn(quartX, quartZ);
        int minY = this.settings.value().noiseSettings().minY();
        int level = minY;
        for (int noiseY = noiseSizeY - 1; noiseY >= 0; noiseY--) {
            if (column[noiseY] > 0.0) {
                level = minY + noiseY * 8;
                break;
            }
        }
        // NoiseCaveAquiferSurfaceDepth: vanilla's preliminary surface sits where its smooth terrain density
        // passes a threshold, well under the real terrain where that is flat; the same on BTE's smooth column.
        NoiseCaveSettings caveSettings = this.preset.getConfig().getNoiseCaveSettings();
        double surfaceDepth = caveSettings.getAquiferSurfaceDepth();
        if (surfaceDepth > 0.0 && caveSettings.getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla) {
            BTEChunkGenerator.SmoothColumn smooth = this.internalGenerator.getSmoothColumn(quartX, quartZ);
            if (smooth != null) {
                double reference = smooth.centerY() - surfaceDepth * smooth.blocksPerFalloffUnit();
                int gridLevel = minY + (int) Math.floor((reference - minY) / 8.0) * 8;
                level = Math.min(level, Math.max(minY, gridLevel));
            }
        }
        this.aquiferSurfaceCache.put(key, level);
        return level;
    }

    /**
     * Cache key for a quart column. The packed coordinates are multiplied by an odd constant, which is a
     * bijection on 64-bit values, so keys stay unique while {@link Long#hashCode()} no longer collapses to
     * {@code quartX ^ quartZ}. The cached functions are pure, so callers compute outside the cache and
     * store the result instead of blocking each other on a bin lock.
     */
    private static long quartCacheKey(int quartX, int quartZ) {
        return (((long) quartX << 32) | (quartZ & 0xFFFFFFFFL)) * 0x9E3779B97F4A7C15L;
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {
        ChunkPos chunkPos = worldGenRegion.getCenter();
        BlockPos sourcePos = chunkPos.getWorldPosition().atY(worldGenRegion.getMaxY());
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(worldGenRegion.getSeed(), chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(worldGenRegion, sourcePos, chunkPos, random);
    }

    @Override
    public int getGenDepth() {
        return this.settings.value().noiseSettings().height();
    }

    /**
     * Runs the former NOISE, SURFACE and CARVERS steps in order: BTE noise fill (surface included, then
     * noise caves), then carvers, on the executor the platform's chunk system expects.
     */
    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(
            ChunkAccess chunkAccess, Blender blender, RandomState randomState, StructureManager structureManager,
            @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes
    ) {
        return CompletableFuture.supplyAsync(
                () -> buildTerrainNow(chunkAccess, blender, randomState, structureManager, carverBiomeRegion, possibleBiomes),
                GameInternals.terrainExecutor()).whenComplete((chunk, error) -> {
                    if (error != null) {
                        logFailure("terrain", chunkAccess.getPos(), error);
                    }
                });
    }

    /** The game drops the exception of a failed chunk and reports only the chunks that miss it, as "Parent chunk missing". */
    private void logFailure(String step, ChunkPos chunk, Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ReportedException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        StackTraceElement[] trace = cause.getStackTrace();
        if (this.loggedFailures.add(cause.getClass().getName() + (trace.length == 0 ? "" : trace[0]))) {
            BTELog.error("Preset '" + this.preset.getFolderName() + "' cannot generate chunk " + chunk.x() + ", " + chunk.z() + " (" + step
                            + "). The same error in other chunks is not logged again.",
                    cause instanceof Exception exception ? exception : new RuntimeException(cause));
        }
    }

    private ChunkAccess buildTerrainNow(
            ChunkAccess chunkAccess, Blender blender, RandomState randomState, StructureManager structureManager,
            @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes
    ) {
        long t0 = System.nanoTime();
        ChunkCoordinate chunkCoord = ChunkCoordinate.fromChunkCoords(
                chunkAccess.getPos().x(), chunkAccess.getPos().z());

        ObjectList<JigsawStructureData> structures = new ObjectArrayList<>(10);
        ChunkPos pos = chunkAccess.getPos();
        // NoiseCaveBeardifier: structures that noise carving adapts the rock to stay out of the fill's kernel,
        // so the two do not both apply around them.
        boolean carveSideStructures = this.preset.getConfig().getCarverSettings().isUseModernCaves()
                && this.preset.getConfig().getNoiseCaveSettings().isBeardifier();
        for (StructureStart start : structureManager.startsForStructure(pos.x(), pos.z(),
                s -> s.terrainAdaptation() != TerrainAdjustment.NONE
                        && s.terrainAdaptation() != TerrainAdjustment.BURY
                        && !(carveSideStructures && isCarveSideAdaptation(s.terrainAdaptation())))) {
            // Only valid starts are stored, so no isValid() check.
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof PoolElementStructurePiece poolPiece
                        && poolPiece.getElement().getProjection() == StructureTemplatePool.Projection.RIGID
                        && piece.isCloseToChunk(pos, 12)) {
                    BoundingBox box = piece.getBoundingBox();
                    structures.add(new JigsawStructureData(
                            box.minX(), box.minY(), box.minZ(),
                            box.maxX(), poolPiece.getGroundLevelDelta(), box.maxZ(),
                            true, 0, 0, 0));
                }
            }
        }

        TerrainFluidFlow fluidFlow = new TerrainFluidFlow(chunkAccess);
        ChunkBuffer buffer = createChunkBuffer(chunkAccess);
        Random random = getRandomFromChunkCoord(chunkCoord);
        long tNoise = System.nanoTime();
        try {
            this.internalGenerator.populateNoise(bteWorldInfo, buffer,
                    buffer.getChunkCoordinate(), structures, random);
            long noiseElapsed = System.nanoTime() - tNoise;
            populateNoiseTotalNs.addAndGet(noiseElapsed);

            // The densities of the large ore veins are sampled once per chunk, here, for both the
            // material pass (veins win over the rules) and the placement. A null chunk means no vein
            // reaches into this chunk.
            boolean modernCaves = this.preset.getConfig().getCarverSettings().isUseModernCaves();
            OreVeinPlacer veinPlacer = getOreVeinPlacer();
            NoiseSettings veinNoiseSettings = this.settings.value().noiseSettings();
            OreVeinPlacer.Chunk oreVeins = veinPlacer.forChunk(randomState, chunkAccess.getPos().getMinBlockX(), chunkAccess.getPos().getMinBlockZ(),
                    veinNoiseSettings.minY(), veinNoiseSettings.minY() + veinNoiseSettings.height());

            applyBiomeMaterialRules(chunkAccess, randomState, structureManager, possibleBiomes, veinPlacer, oreVeins);

            if (modernCaves) {
                long tCarve = System.nanoTime();
                Beardifier beardifier = carveSideStructures
                        ? carveSideBeardifier(structureManager, pos, SharedBTEChunkGenerator::isCarveSideAdaptation) : null;
                // NoiseCaveVanillaEvaluation: beard_thin structures (villages) also join the final density their
                // caves are carved from, as in vanilla; they stay in the fill too, which raises their floors.
                NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
                Beardifier thinBeardifier = caveCfg.isVanillaEvaluation() && caveCfg.isCavesEnabled()
                        ? carveSideBeardifier(structureManager, pos, adjustment -> adjustment == TerrainAdjustment.BEARD_THIN) : null;
                carveWithNoise(randomState, chunkAccess, buffer, veinPlacer, oreVeins, beardifier, thinBeardifier, fluidFlow);
                long carveElapsed = System.nanoTime() - tCarve;
                carveWithNoiseTotalNs.addAndGet(carveElapsed);
            } else if (oreVeins != null) {
                placeOreVeins(chunkAccess, veinPlacer, oreVeins);
            }
        } finally {
            BTEChunkGenerator.CURRENT_CAVE_MAP.remove();
        }

        long totalElapsed = System.nanoTime() - t0;
        fillNoiseTotalNs.addAndGet(totalElapsed);
        int count = fillNoiseCount.incrementAndGet();
        if (count % TIMING_LOG_INTERVAL == 0) {
            BTELog.info(LogCategory.PERFORMANCE, "fillFromNoise #{} avg={}ms (populateNoise={}ms carveWithNoise={}ms)", count,
                    String.format("%.1f", fillNoiseTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", populateNoiseTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", carveWithNoiseTotalNs.get() / 1_000_000.0 / count));
        }

        applyCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager, fluidFlow);
        fluidFlow.markInsideChunk();

        return chunkAccess;
    }

    /**
     * Runs the biomes' UndergroundMaterialRule over the filled terrain, before noise caves are
     * carved. Ore veins take precedence.
     */
    private void applyBiomeMaterialRules(ChunkAccess chunkAccess, RandomState randomState, StructureManager structureManager,
                                         Set<Holder<Biome>> possibleBiomes, OreVeinPlacer veinPlacer, OreVeinPlacer.@Nullable Chunk oreVeins) {
        BiomeMaterialRules rules = this.biomeMaterialRules;
        if (rules == null) {
            rules = BiomeMaterialRules.create(
                    BTE.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.bteBiomeProvider.getPresetFolderName()), structureManager.registryAccess());
            this.biomeMaterialRules = rules;
        }
        if (rules.isEmpty()) {
            return;
        }
        rules.apply(chunkAccess, randomState, possibleBiomes, veinPlacer, oreVeins);
    }

    /** Terrain adaptations that {@code NoiseCaveBeardifier} applies in noise carving instead of the terrain fill. */
    private static boolean isCarveSideAdaptation(TerrainAdjustment adjustment) {
        return adjustment == TerrainAdjustment.BEARD_BOX || adjustment == TerrainAdjustment.ENCAPSULATE;
    }

    /**
     * Vanilla's {@code Beardifier.forStructuresInChunk}, limited to the structures whose adaptation noise
     * carving applies, or null when none is near the chunk.
     *
     * @param adaptations the terrain adaptations of the structures to take
     */
    private static @Nullable Beardifier carveSideBeardifier(StructureManager structureManager, ChunkPos chunkPos,
                                                            Predicate<TerrainAdjustment> adaptations) {
        List<StructureStart> starts = structureManager.startsForStructure(chunkPos.x(), chunkPos.z(),
                s -> adaptations.test(s.terrainAdaptation()));
        if (starts.isEmpty()) {
            return null;
        }
        int chunkMinX = chunkPos.getMinBlockX();
        int chunkMinZ = chunkPos.getMinBlockZ();
        List<Beardifier.Rigid> rigids = new ArrayList<>();
        List<JigsawJunction> junctions = new ArrayList<>();
        BoundingBox affected = null;
        for (StructureStart start : starts) {
            TerrainAdjustment adjustment = start.getStructure().terrainAdaptation();
            for (StructurePiece piece : start.getPieces()) {
                if (!piece.isCloseToChunk(chunkPos, Beardifier.BEARD_KERNEL_RADIUS)) {
                    continue;
                }
                if (piece instanceof PoolElementStructurePiece poolPiece) {
                    if (poolPiece.getElement().getProjection() == StructureTemplatePool.Projection.RIGID) {
                        rigids.add(new Beardifier.Rigid(poolPiece.getBoundingBox(), adjustment, poolPiece.getGroundLevelDelta()));
                        affected = encapsulate(affected, piece.getBoundingBox());
                    }
                    for (JigsawJunction junction : poolPiece.getJunctions()) {
                        int junctionX = junction.getSourceX();
                        int junctionZ = junction.getSourceZ();
                        if (junctionX > chunkMinX - 12 && junctionZ > chunkMinZ - 12
                                && junctionX < chunkMinX + 15 + 12 && junctionZ < chunkMinZ + 15 + 12) {
                            junctions.add(junction);
                            affected = encapsulate(affected, new BoundingBox(new BlockPos(junctionX, junction.getSourceGroundY(), junctionZ)));
                        }
                    }
                } else {
                    rigids.add(new Beardifier.Rigid(piece.getBoundingBox(), adjustment, 0));
                    affected = encapsulate(affected, piece.getBoundingBox());
                }
            }
        }
        return affected == null ? null : new Beardifier(List.copyOf(rigids), List.copyOf(junctions), affected.inflatedBy(24));
    }

    private static BoundingBox encapsulate(@Nullable BoundingBox box, BoundingBox other) {
        return box == null ? other : BoundingBox.encapsulating(box, other);
    }

    /**
     * @param beardifier     with {@code NoiseCaveBeardifier}, the structures noise carving adapts the rock to, added
     *                       per block to the final density as in vanilla; null when there are none
     * @param thinBeardifier with {@code NoiseCaveVanillaEvaluation}, the beard_thin structures, of which only the part
     *                       that keeps rock is added; null when there are none
     */
    private void carveWithNoise(RandomState randomState, ChunkAccess targetChunk,
                                ChunkBuffer terrainBuffer, OreVeinPlacer veinPlacer, OreVeinPlacer.@Nullable Chunk oreVeins,
                                @Nullable Beardifier beardifier, @Nullable Beardifier thinBeardifier, TerrainFluidFlow fluidFlow) {
        initCaveComponents(randomState);

        NoiseSettings noiseSettings = this.settings.value().noiseSettings();
        int minY = noiseSettings.minY();
        int maxY = minY + noiseSettings.height();

        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState debugCheese = Blocks.STAINED_GLASS.yellow().defaultBlockState();
        BlockState debugSpaghetti = Blocks.STAINED_GLASS.red().defaultBlockState();
        BlockState debugNoodle = Blocks.STAINED_GLASS.blue().defaultBlockState();
        boolean debugCaveTypes = this.preset.getConfig().getNoiseCaveSettings().isDebugCaveTypes();

        CaveState caveState = this.caveState;

        int carved = 0, skippedSolid = 0;
        boolean firstChunk = targetChunk.getPos().x() == 0 && targetChunk.getPos().z() == 0;

        int minX = targetChunk.getPos().getMinBlockX();
        int minZ = targetChunk.getPos().getMinBlockZ();

        NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();

        // Cave density is evaluated on a 4x8x4 cell-corner lattice and trilinearly interpolated
        // per block, as vanilla's NoiseChunk does. The lattice is one stepped volume, so the compiled
        // samplers fill it in bulk and the cache markers share work between the components.
        final int cellXZ = 4;
        final int cellY = 8;
        final int cornersXZ = Constants.CHUNK_SIZE / cellXZ + 1;
        final int cellsY = (maxY - minY + cellY - 1) / cellY;
        final int cornersY = cellsY + 1;
        DensityVolume cornerVolume = new DensityVolume(cornersXZ, cornersY, cornersXZ, minX, minY, minZ, cellXZ, cellY, cellXZ);

        boolean noiseCaves = caveCfg.isCavesEnabled();
        boolean debugComponents = debugCaveTypes && noiseCaves;
        NoiseCaveLattice lattice = noiseCaves
                ? sampleNoiseCaveLattice(caveState, cornerVolume, targetChunk.getPos().x() * 4, targetChunk.getPos().z() * 4,
                        new DensityVolume(Constants.CHUNK_SIZE, cellsY * cellY, Constants.CHUNK_SIZE, minX, minY, minZ))
                : null;

        // Vanilla places its large ore veins in the material pass, on the stone left after noise
        // caves. BTE never runs that pass, so the veins go into the blocks this loop keeps solid.
        int veinMinY = veinPlacer.minY();
        int veinMaxY = veinPlacer.maxY();

        // NoiseCaveAquifers: Vanilla fills carved blocks through the aquifer, as vanilla's column fill
        // does with its final density. Debug cave types keep their glass instead.
        NoiseChunk aquiferChunk = null;
        Aquifer aquifer = null;
        if (caveCfg.getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla && !debugComponents) {
            if (this.getCarverNoiseSettings().aquifers().isPresent()) {
                aquiferChunk = this.createAquiferNoiseChunk(targetChunk, randomState);
                aquifer = aquiferChunk.aquifer();
            } else if (this.noiseCaveAquiferWarned.compareAndSet(false, true)) {
                BTELog.warn(LogCategory.MAIN, "NoiseCaveAquifers: Vanilla needs NoiseCaveAquifersEnabled: true in preset {}; noise caves stay dry.",
                        this.preset.getFolderName());
            }
        }
        // The aquifer covers the chunk's generation height only: a chunk upgraded from before 1.18 generates
        // Y -64..-1, and its grid holds no cells above that. Blocks outside are carved as plain air.
        NoiseSettings aquiferBounds = noiseSettings.clampToHeightAccessor(targetChunk.getHeightAccessorForGeneration());
        int aquiferMinY = aquiferBounds.minY();
        int aquiferMaxY = aquiferMinY + aquiferBounds.height();
        int lowestTerrainFluidY = Integer.MAX_VALUE;

        // Without the aquifer, noise caves are plain air, so a cave opening under an ocean, river or lake would leave
        // unsupported water over a dry hole: those columns get no entrances and no noodle caves in the entrance zone.
        boolean dryCavesOnly = aquifer == null;

        try {
            for (int x = 0; x < Constants.CHUNK_SIZE; x++) {
                int worldX = minX + x;
                for (int z = 0; z < Constants.CHUNK_SIZE; z++) {
                    int worldZ = minZ + z;

                    // With the aquifer, caves open under water as in vanilla: the aquifer floods what lies under
                    // the sea, and terrain water over dry carved air is made to flow after the loop.
                    boolean underFluid = false;
                    if (dryCavesOnly) {
                        // The buffer's column height never reports below 0, so a lower top is found by walking down.
                        int surfaceY = terrainBuffer.getHighestBlockForColumn(x, z);
                        blockPos.set(worldX, surfaceY, worldZ);
                        while (surfaceY > minY && targetChunk.getBlockState(blockPos).isAir()) {
                            blockPos.set(worldX, --surfaceY, worldZ);
                        }
                        underFluid = targetChunk.getBlockState(blockPos).liquid();
                    }

                    for (int worldY = minY; worldY < maxY; worldY++) {
                        blockPos.set(worldX, worldY, worldZ);
                        BlockState existing = targetChunk.getBlockState(blockPos);
                        if (existing.liquid()) {
                            lowestTerrainFluidY = Math.min(lowestTerrainFluidY, worldY);
                            continue;
                        }
                        if (existing.isAir() || existing.is(Blocks.BEDROCK)) continue;

                        // The terrain term alone would cross zero inside the terrain; veins are still placed below.
                        double density = lattice == null ? 1.0 : lattice.density(x, worldY - minY, z, underFluid);

                        // Vanilla adds the beardifier to its final density per block, outside the interpolation.
                        double beard = beardifier != null ? beardifier.sampleValue(null, worldX, worldY, worldZ) : 0.0;
                        // Only the part that keeps rock: BTE's fill already cut the ground above the floors with its
                        // own kernel, and vanilla's negative part would cut it a second time. Kept rock stays kept,
                        // so the sample matters only where the block would be carved otherwise.
                        if (thinBeardifier != null && (density <= 0 || beard < 0)) {
                            beard += Math.max(thinBeardifier.sampleValue(null, worldX, worldY, worldZ), 0.0F);
                        }
                        boolean carve = beard == 0.0 ? density <= 0 : finalDensity(lattice, density) + beard <= 0;

                        // The aquifer may keep a carved block as rock (a barrier between two fluid levels).
                        BlockState carvedState = air;
                        if (carve && aquifer != null && worldY >= aquiferMinY && worldY < aquiferMaxY) {
                            carvedState = aquifer.computeSubstance(worldX, worldY, worldZ, finalDensity(lattice, density) + beard);
                        }

                        if (carve && carvedState != NoiseColumn.SOLID) {
                            if (aquifer != null) {
                                targetChunk.setBlockState(blockPos, carvedState);
                                if (carvedState.isAir()) {
                                    fluidFlow.carvedDry(x, worldY, z);
                                } else {
                                    fluidFlow.aquiferFluid(x, worldY, z);
                                    if (aquifer.shouldScheduleFluidUpdate()) {
                                        targetChunk.markPosForPostProcessing(blockPos);
                                    }
                                }
                            } else if (debugComponents) {
                                int ly = worldY - minY;
                                boolean entranceZone = lattice.terrain(x, ly, z) < NoiseCaveLattice.ENTRANCE_ZONE;
                                // Entrances belong to the spaghetti component; cheese does not carve in the entrance zone.
                                // On the scale the noodle is compared at, so the colour follows the decision.
                                double spaghettiD = lattice.caveScale(entranceZone ? 5.0 * lattice.entrances(x, ly, z) : lattice.spaghetti(x, ly, z));
                                double cheeseD = entranceZone ? Double.MAX_VALUE : lattice.caveScale(lattice.cheese(x, ly, z));
                                double noodleD = lattice.noodle(x, ly, z);

                                BlockState debugBlock;
                                if (cheeseD <= spaghettiD && cheeseD <= noodleD) {
                                    debugBlock = debugCheese;
                                } else if (spaghettiD <= cheeseD && spaghettiD <= noodleD) {
                                    debugBlock = debugSpaghetti;
                                } else {
                                    debugBlock = debugNoodle;
                                }
                                targetChunk.setBlockState(blockPos, debugBlock);
                            } else {
                                targetChunk.setBlockState(blockPos, air);
                            }
                            carved++;
                        } else {
                            skippedSolid++;
                            if (oreVeins != null && worldY >= veinMinY && worldY <= veinMaxY
                                    && (existing.is(Blocks.STONE) || existing.is(Blocks.DEEPSLATE))) {
                                BlockState veinBlock = oreVeins.blockAt(worldX, worldY, worldZ);
                                if (veinBlock != null) {
                                    targetChunk.setBlockState(blockPos, veinBlock);
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            if (aquiferChunk != null) {
                aquiferChunk.close();
            }
        }

        fluidFlow.setLowestTerrainFluidY(lowestTerrainFluidY);

        if (firstChunk) {
            BTELog.info(LogCategory.PERFORMANCE, "carveWithNoise chunk(0,0): carved={} skippedSolid={}", carved, skippedSolid);
        }
    }

    /**
     * Vanilla hands its aquifer and adds its beardifier to the final density, and the aquifer's rock barriers
     * compare against that scale; the density of a block is mapped to it. Without noise caves it is the solid 1.0.
     */
    private static double finalDensity(@Nullable NoiseCaveLattice lattice, double density) {
        return lattice == null ? NoiseCaveLattice.squeeze(density) : lattice.finalDensity(density);
    }

    /** The ore veins of a chunk without noise caves; {@link #carveWithNoise} places them itself. */
    private static void placeOreVeins(ChunkAccess chunk, OreVeinPlacer veinPlacer, OreVeinPlacer.Chunk oreVeins) {
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();
        int minY = Math.max(veinPlacer.minY(), chunk.getMinY());
        int maxY = Math.min(veinPlacer.maxY(), chunk.getMaxY());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockState existing = chunk.getBlockState(pos.set(x, y, z));
                    if (existing.is(Blocks.STONE) || existing.is(Blocks.DEEPSLATE)) {
                        BlockState vein = oreVeins.blockAt(x, y, z);
                        if (vein != null) {
                            chunk.setBlockState(pos, vein);
                        }
                    }
                }
            }
        }
    }

    private OreVeinPlacer getOreVeinPlacer() {
        OreVeinPlacer placer = this.oreVeinPlacer;
        if (placer == null) {
            placer = OreVeinPlacer.fromMaterialRule(this.settings.value().materialRule().value());
            this.oreVeinPlacer = placer;
        }
        return placer;
    }

    /**
     * The noise cave lattice over a corner volume whose first corner is BTE's noise column noiseX, noiseZ. With
     * {@code NoiseCaveVanillaEvaluation} the noodle caves are sampled at every block of blockVolume: their
     * sub-noises are interpolated separately and combined per block, as vanilla's are.
     */
    private NoiseCaveLattice sampleNoiseCaveLattice(CaveState caveState, DensityVolume cornerVolume, int noiseX, int noiseZ,
                                                    DensityVolume blockVolume) {
        NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
        BTENoiseRouterData.CaveDensityComponents components = caveState.components();
        RandomState caveRandomState = caveState.randomState();
        DensityBufferPool bufferPool = caveRandomState.acquireDensityBufferPool();
        try {
            SamplerContext samplerContext = SamplerContext.builder().useBufferArena(bufferPool).enableCaches().build();
            float[] spaghetti = sampleCaveFunction(caveRandomState, components.spaghetti(), samplerContext, cornerVolume);
            float[] cheese = sampleCaveFunction(caveRandomState, components.cheese(), samplerContext, cornerVolume);
            float[] noodle = sampleCaveFunction(caveRandomState, components.noodle(), samplerContext, cornerVolume);
            float[] entrances = sampleCaveFunction(caveRandomState, components.entrances(), samplerContext, cornerVolume);
            float[] pillars = sampleCaveFunction(caveRandomState, components.pillars(), samplerContext, cornerVolume);
            boolean vanilla = caveCfg.isVanillaEvaluation();
            float[] blockNoodle = vanilla ? sampleCaveFunction(caveRandomState, components.noodle(), samplerContext, blockVolume) : null;
            return new NoiseCaveLattice(cornerVolume, cornerVolume.stepBlockX(), cornerVolume.stepBlockY(),
                    terrainCorners(noiseX, noiseZ, cornerVolume), cheese, spaghetti, pillars, entrances, noodle,
                    caveCfg.getFinalDensityScale(), caveCfg.isBottomSlide(), vanilla, vanilla ? blockVolume : null, blockNoodle);
        } finally {
            caveRandomState.releaseDensityBufferPool(bufferPool);
        }
    }

    /** Samples one cave function on a volume (the corner lattice or blocks), copied out of the pooled buffer. */
    private float[] sampleCaveFunction(RandomState caveRandomState, DensityFunction function, SamplerContext samplerContext, DensityVolume cornerVolume) {
        try (ScopedDensityBuffer buffer = caveRandomState.getSampler(function).bind(samplerContext).sampleVolume(cornerVolume)) {
            float[] values = new float[cornerVolume.size()];
            for (int i = 0; i < values.length; i++) {
                values[i] = buffer.get(i);
            }
            return values;
        }
    }

    /**
     * BTE's terrain density at the cave lattice corners, in the units of vanilla's sloped_cheese. The lattice is
     * BTE's own noise grid, so the corners are the noise column values the terrain fill interpolated.
     */
    private float[] terrainCorners(int noiseX, int noiseZ, DensityVolume cornerVolume) {
        int cornersXZ = cornerVolume.sizeX();
        int cornersY = cornerVolume.sizeY();
        float[] terrain = new float[cornerVolume.size()];
        for (int cx = 0; cx < cornersXZ; cx++) {
            for (int cz = 0; cz < cornersXZ; cz++) {
                double[] column = this.internalGenerator.getNoiseColumn(noiseX + cx, noiseZ + cz);
                for (int cy = 0; cy < cornersY; cy++) {
                    terrain[cornerVolume.indexUnchecked(cx, cy, cz)] =
                            (float) (column[Math.min(cy, column.length - 1)] / TerrainNoisePipeline.LEGACY_NOISE_SCALE);
                }
            }
        }
        return terrain;
    }

    public @NotNull Random getRandomFromChunkCoord(ChunkCoordinate chunkCoord) {
        return new Random(this.seed + chunkCoord.getChunkX() * 341873128712L + chunkCoord.getChunkZ() * 132897987541L);
    }

    @Override
    public int getSeaLevel() {
        return settings.value().seaLevel();
    }

    /**
     * The Y the terrain is filled to with water: nowhere if WaterBlock is air, which {@link NoiseColumn} refuses as a
     * fluid. Not {@link #getSeaLevel()}: Minecraft counts the snow line from that, so it is 63 in every preset.
     */
    private int terrainWaterLevel() {
        return this.settings.value().defaultFluid().isAir() ? this.getMinY()
                : this.preset.getConfig().getTerrainSettings().getWaterLevelMax();
    }

    @Override
    public int getMinY() {
        return settings.value().noiseSettings().minY();
    }

    /**
     * Vanilla derives the base height ({@code getFirstFreeHeight}) from this column: the
     * top block for the WORLD_SURFACE heightmaps, the top solid block for the others.
     * With {@code NoiseCaveVanillaEvaluation} it holds the noise caves and their aquifer, as vanilla's
     * column holds its final density; carvers and structures stay out of it, as in vanilla.
     */
    @Override
    public NoiseColumn getBaseColumn(int i, int j, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
        int minY = this.settings.value().noiseSettings().minY();
        int height = this.internalGenerator.getNoiseSizeY() * 8;
        NoiseColumn column = new NoiseColumn(minY, height);
        int waterLevel = terrainWaterLevel();
        NoiseColumnCorners corners = noiseColumnCorners(i, j);
        boolean[] solid = new boolean[height];
        int topSolid = -1;
        for (int y = 0; y < height; y++) {
            solid[y] = interpolatedDensity(corners, y >> 3, (y & 7) / 8.0) > 0.0;
            if (solid[y]) {
                topSolid = y;
            }
        }
        NoiseCaveLattice caves = null;
        NoiseChunk aquiferChunk = null;
        NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
        if (caveCfg.isVanillaEvaluation() && caveCfg.isCavesEnabled()) {
            initCaveComponents(randomState);
            CaveState caveState = this.caveState;
            if (caveState != null) {
                int noiseX = Math.floorDiv(i, 4);
                int noiseZ = Math.floorDiv(j, 4);
                caves = sampleNoiseCaveLattice(caveState,
                        new DensityVolume(2, height / 8 + 1, 2, noiseX * 4, minY, noiseZ * 4, 4, 8, 4), noiseX, noiseZ,
                        new DensityVolume(1, height, 1, i, minY, j));
                if (caveCfg.getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla && this.getCarverNoiseSettings().aquifers().isPresent()) {
                    aquiferChunk = new NoiseChunk(randomState, new DensityVolume(1, height, 1, i, minY, j), ContextMap.EMPTY,
                            DensityFunctions.constant(1.0F), this.getCarverNoiseSettings().aquifers().get(), this.globalFluidPicker);
                }
            }
        }
        try {
            // As in carving: without the aquifer, a column under terrain water gets no surface caves.
            boolean underFluid = aquiferChunk == null && minY + topSolid + 1 < waterLevel;
            for (int y = 0; y < height; y++) {
                int blockY = minY + y;
                if (!solid[y]) {
                    if (blockY < waterLevel) {
                        column.setFluid(blockY, this.settings.value().defaultFluid());
                    }
                    continue;
                }
                double density = caves == null ? 1.0 : caves.density(i - Math.floorDiv(i, 4) * 4, y, j - Math.floorDiv(j, 4) * 4, underFluid);
                if (density > 0.0) {
                    column.setSolid(blockY);
                } else if (aquiferChunk != null) {
                    BlockState substance = aquiferChunk.aquifer().computeSubstance(i, blockY, j, caves.finalDensity(density));
                    if (substance == NoiseColumn.SOLID) {
                        column.setSolid(blockY);
                    } else if (!substance.isAir()) {
                        column.setFluid(blockY, substance);
                    }
                }
            }
        } finally {
            if (aquiferChunk != null) {
                aquiferChunk.close();
            }
        }
        return column;
    }

    @Override
    public void addDebugScreenInfo(BiConsumer<String, String> addFact, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
        int quartX = QuartPos.fromBlock(blockPos.getX());
        int quartY = QuartPos.fromBlock(blockPos.getY());
        int quartZ = QuartPos.fromBlock(blockPos.getZ());
        IBiome surfaceBiome = this.internalGenerator.getCachedBiomeProvider().getNoiseBiome(quartX, quartZ);
        addFact.accept("Preset", this.preset.getFolderName());
        addFact.accept("Biome", surfaceBiome.getBiomeSettings().getIdentitySettings().getDisplayName());
        addUndergroundDebugFacts(addFact, randomState, blockPos, quartX, quartY, quartZ);
        addFact.accept("BTE Debug", "{ " + bteWorldInfo.toString() + " }");
    }

    /** Underground placement facts for the debug screen; depth is also shown on vanilla's scale, {@code (surface - y) / 128}. */
    private void addUndergroundDebugFacts(BiConsumer<String, String> addFact, RandomState randomState, BlockPos blockPos,
                                          int quartX, int quartY, int quartZ) {
        Holder<Biome> biome = this.getBiomeSource().createUncachedResolver(randomState).getNoiseBiome(quartX, quartY, quartZ);
        addFact.accept("Biome 3D", biome.unwrapKey().map(key -> key.identifier().toString()).orElse("[unregistered]"));
        int surfaceY = this.estimateSolidSurfaceHeight(blockPos.getX(), blockPos.getZ());
        int depth = surfaceY - blockPos.getY();
        addFact.accept("Solid surface", "Y " + surfaceY + ", depth " + depth + " blocks, d "
                + String.format(Locale.ROOT, "%.3f", depth / 128.0));
        IClimateSampler climate = this.climateSampler;
        if (climate != null) {
            int columnX = QuartPos.toBlock(quartX);
            int columnZ = QuartPos.toBlock(quartZ);
            addFact.accept("Climate", String.format(Locale.ROOT, "T %.3f H %.3f C %.3f E %.3f W %.3f",
                    climate.temperature(columnX, columnZ), climate.humidity(columnX, columnZ),
                    climate.continentalness(columnX, columnZ), climate.erosion(columnX, columnZ),
                    climate.weirdness(columnX, columnZ)));
        }
    }

    /** Quart-resolution ground heights for {@code UndergroundBiomeStartOffset}. */
    private final io.github.jmcjm.bte.util.ThreadSafeLRUCache<Long, Integer> groundHeightCache =
            new io.github.jmcjm.bte.util.ThreadSafeLRUCache<>(16384);

    /**
     * The lowest solid surface near this quart column, water ignored: {@code UndergroundBiomeStartOffset} counts from
     * here. Minecraft blurs biome borders per block, so a biome reaches from 2 blocks before its quart's corner to
     * 5 blocks behind it, and on a slope the ground there can lie below that of the column itself.
     */
    private int lowestGroundHeightCached(int worldX, int worldZ) {
        int quartX = worldX >> 2;
        int quartZ = worldZ >> 2;
        Long key = quartCacheKey(quartX, quartZ);
        Integer cached = this.groundHeightCache.get(key);
        if (cached != null) {
            return cached;
        }
        int height = Integer.MAX_VALUE;
        for (int x = quartX - 1; x <= quartX + 2; x++) {
            for (int z = quartZ - 1; z <= quartZ + 2; z++) {
                height = Math.min(height, estimateSolidSurfaceHeightCached(x << 2, z << 2));
            }
        }
        this.groundHeightCache.put(key, height);
        return height;
    }

    /** Quart-resolution solid-surface heights for the underground depth gates. */
    private final io.github.jmcjm.bte.util.ThreadSafeLRUCache<Long, Integer> solidSurfaceEstimateCache =
            new io.github.jmcjm.bte.util.ThreadSafeLRUCache<>(16384);

    /**
     * {@link #estimateSolidSurfaceHeight} of the quart-aligned column containing this block column, so
     * the biome source and chunk generation always see the same value.
     */
    private int estimateSolidSurfaceHeightCached(int worldX, int worldZ) {
        int quartX = worldX >> 2;
        int quartZ = worldZ >> 2;
        Long key = quartCacheKey(quartX, quartZ);
        Integer cached = this.solidSurfaceEstimateCache.get(key);
        if (cached != null) {
            return cached;
        }
        int height = solidSurfaceHeight(this.internalGenerator.getNoiseColumn(quartX, quartZ));
        this.solidSurfaceEstimateCache.put(key, height);
        return height;
    }

    /**
     * The four terrain noise columns around one block column and the block's position between them.
     * {@code x0z0} and the other fields are indexed by noise Y, one entry per 8 blocks.
     */
    private record NoiseColumnCorners(double[] x0z0, double[] x0z1, double[] x1z0, double[] x1z1,
                                      double xLerp, double zLerp) {
    }

    private NoiseColumnCorners noiseColumnCorners(int x, int z) {
        int noiseX = Math.floorDiv(x, 4);
        int noiseZ = Math.floorDiv(z, 4);
        return new NoiseColumnCorners(
                this.internalGenerator.getNoiseColumn(noiseX, noiseZ),
                this.internalGenerator.getNoiseColumn(noiseX, noiseZ + 1),
                this.internalGenerator.getNoiseColumn(noiseX + 1, noiseZ),
                this.internalGenerator.getNoiseColumn(noiseX + 1, noiseZ + 1),
                Math.floorMod(x, 4) / 4.0, Math.floorMod(z, 4) / 4.0);
    }

    /**
     * Raw terrain density of one block, interpolated in the same order as the terrain fill in
     * {@code BTEChunkGenerator} (Y, then X, then Z), so its sign matches the placed terrain exactly.
     * The fill's later clamp and cubic shaping keep the sign, so {@code > 0} means solid.
     */
    private static double interpolatedDensity(NoiseColumnCorners c, int noiseY, double yLerp) {
        double x0z0 = MathHelper.lerp(yLerp, c.x0z0[noiseY], c.x0z0[noiseY + 1]);
        double x1z0 = MathHelper.lerp(yLerp, c.x1z0[noiseY], c.x1z0[noiseY + 1]);
        double x0z1 = MathHelper.lerp(yLerp, c.x0z1[noiseY], c.x0z1[noiseY + 1]);
        double x1z1 = MathHelper.lerp(yLerp, c.x1z1[noiseY], c.x1z1[noiseY + 1]);
        double z0 = MathHelper.lerp(c.xLerp, x0z0, x1z0);
        double z1 = MathHelper.lerp(c.xLerp, x0z1, x1z1);
        return MathHelper.lerp(c.zLerp, z0, z1);
    }

    /**
     * Solid-surface height of one block column from the terrain noise: one above the highest block
     * whose terrain density is solid, or the world's minimum Y; over an ocean this is the sea floor.
     * It does not see later passes (caves, carvers, structure terrain adaptation, features).
     */
    public int estimateSolidSurfaceHeight(int x, int z) {
        int minY = this.settings.value().noiseSettings().minY();
        NoiseColumnCorners corners = noiseColumnCorners(x, z);
        for (int noiseY = this.internalGenerator.getNoiseSizeY() - 1; noiseY >= 0; --noiseY) {
            for (int pieceY = 7; pieceY >= 0; --pieceY) {
                if (interpolatedDensity(corners, noiseY, pieceY / 8.0) > 0.0) {
                    return minY + noiseY * 8 + pieceY + 1;
                }
            }
        }
        return minY;
    }

    /** {@link #estimateSolidSurfaceHeight} at the corner of a quart, where the terrain density is the noise column itself. */
    private int solidSurfaceHeight(double[] noiseColumn) {
        int minY = this.settings.value().noiseSettings().minY();
        for (int noiseY = this.internalGenerator.getNoiseSizeY() - 1; noiseY >= 0; --noiseY) {
            for (int pieceY = 7; pieceY >= 0; --pieceY) {
                if (MathHelper.lerp(pieceY / 8.0, noiseColumn[noiseY], noiseColumn[noiseY + 1]) > 0.0) {
                    return minY + noiseY * 8 + pieceY + 1;
                }
            }
        }
        return minY;
    }

    public String getPortalColor() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalColor();
        }
        return "default";
    }

    public List<LocalMaterialData> getPortalBlocks() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalBlocks();
        }
        return new ArrayList<>();
    }

    public String getPortalMob() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalMob();
        }
        return "minecraft:zombified_piglin";
    }

    public String getPortalIgnitionSource() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalIgnitionSource();
        }
        return "minecraft:flint_and_steel";
    }

    public int getPortalMinWidth() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalMinWidth();
        }
        return 2;
    }

    public int getPortalMaxWidth() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalMaxWidth();
        }
        return 21;
    }

    public int getPortalMinHeight() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalMinHeight();
        }
        return 3;
    }

    public int getPortalMaxHeight() {
        if (preset != null && preset.getConfig() != null) {
            return preset.getConfig().getPortalSettings().getPortalMaxHeight();
        }
        return 21;
    }
}
