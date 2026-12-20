package com.pg85.otg.shared.gen;

import com.pg85.otg.OTG;
import com.pg85.otg.config.settings.preset.NoiseCaveSettings;
import com.pg85.otg.constants.settings.NoiseCaveAquifers;
import com.pg85.otg.constants.settings.SurfaceDepthReference;
import com.pg85.otg.constants.settings.UndergroundBiomePlacement;
import com.pg85.otg.config.biome.BiomeConfig;
import com.pg85.otg.config.settings.biome.UndergroundBiomeSettings;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.config.settings.preset.StructureSettings;
import com.pg85.otg.constants.settings.structure.CustomStructureType;
import com.pg85.otg.customobject.structures.CustomStructureCache;
import com.pg85.otg.gen.OTGChunkDecorator;
import com.pg85.otg.gen.OTGChunkGenerator;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IClimateSampler;
import com.pg85.otg.platform.noise.OTGNoiseRouterData;
import com.pg85.otg.platform.noise.OTGPositionFunction;
import com.pg85.otg.platform.noise.OTGSurfaceLevelFunction;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.biome.IOTGBiomeProvider;
import com.pg85.otg.shared.biome.SharedBiome;
import com.pg85.otg.shared.biome.SharedOTGBiomeProvider;
import com.pg85.otg.shared.biome.VanillaClimateSampler;
import com.pg85.otg.util.ChunkCoordinate;
import com.pg85.otg.gen.biome.UndergroundBiomeMap;
import com.pg85.otg.gen.noise.TerrainNoisePipeline;
import com.pg85.otg.util.gen.ChunkBuffer;
import com.pg85.otg.util.gen.JigsawStructureData;
import com.pg85.otg.util.gen.OTGWorldInfo;
import com.pg85.otg.util.helpers.MathHelper;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.config.settings.biome.SurfaceSettings;
import com.pg85.otg.shared.materials.SharedMaterialData;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.shorts.ShortList;
import lombok.Getter;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

@Getter
public abstract class SharedOTGChunkGenerator extends ChunkGenerator {
    protected abstract SharedWorldGenRegion createWorldGenRegion(
            String presetFolderName, WorldGenLevel worldGenLevel, ChunkAccess chunkAccess);

    protected abstract ChunkBuffer createChunkBuffer(ChunkAccess chunkAccess);

    protected abstract BiomeGenerationSettings getBiomeGenerationSettings(IBiome biome);

    public abstract Boolean checkHasVanillaStructureWithoutLoading(ServerLevel level, ChunkCoordinate chunkCoord);

    public abstract int getHighestBlockYInUnloadedChunk(int x, int z, boolean findSolid, boolean findLiquid, boolean ignoreLiquid, boolean ignoreSnow);

    public abstract LocalMaterialData getMaterialInUnloadedChunk(int x, int y, int z);

    protected final Holder<NoiseGeneratorSettings> settings;
    protected final IOTGBiomeProvider otgBiomeProvider;
    protected final OTGChunkGenerator internalGenerator;
    protected final DimensionPreset preset;
    protected Registry<Biome> biomeRegistry;
    protected Aquifer.FluidPicker globalFluidPicker = null;
    protected final OTGChunkDecorator chunkDecorator;
    protected volatile CustomStructureCache structureCache = null;
    private final Object structureCacheLock = new Object();
    protected Long seed = 0L;
    /** Climate noise for underground placement, built with the seed in {@link #setSeed}; null before. */
    private volatile IClimateSampler climateSampler;
    /** The preset's deep dark (VanillaBiome minecraft:deep_dark) is placed on vanilla's depth parameter. */
    private final boolean deepDarkOnVanillaDepth;
    protected ServerLevel serverLevel = null;
    protected final OTGWorldInfo otgWorldInfo;
    /** Noise cave state, published as one immutable object so readers never see a partly built state. */
    private record CaveState(RandomState randomState, OTGNoiseRouterData.CaveDensityComponents components) {}
    private volatile @Nullable CaveState caveState = null;
    /** Start of vanilla's spawn search; fixed by the seed, so found once. */
    private volatile @Nullable ChunkPos origin;
    private final Object originLock = new Object();
    // Biome features are fixed once the world is loaded, so the snow/ice skip is resolved once per biome.
    private final Map<Holder<Biome>, Boolean> skipOTGFreezing = new ConcurrentHashMap<>();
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
    /** Noise settings for the carver NoiseChunk: the aquifer reads OTG's terrain height. Built on first use. */
    private volatile @Nullable NoiseGeneratorSettings carverNoiseSettings;
    private final AtomicBoolean noiseCaveAquiferWarned = new AtomicBoolean();
    /** UndergroundMaterialRule of the preset's biomes. Built on first use, once a registry is reachable. */
    private volatile @Nullable BiomeMaterialRules biomeMaterialRules;
    private volatile @Nullable OreVeinPlacer oreVeinPlacer;
    /** Top of OTG's terrain at quart resolution, as the aquifer samples it. */
    private final com.pg85.otg.util.ThreadSafeLRUCache<Long, Integer> aquiferSurfaceCache =
            new com.pg85.otg.util.ThreadSafeLRUCache<>(16384);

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

    protected SharedOTGChunkGenerator(
            IOTGBiomeProvider otgBiomeProvider,
            Holder<NoiseGeneratorSettings> settings,
            Registry<Biome> biomeRegistry
    ) {
        super((net.minecraft.world.level.biome.BiomeSource) otgBiomeProvider);
        this.otgBiomeProvider = otgBiomeProvider;
        this.settings = settings;
        int minY = settings.value().noiseSettings().minY();
        int maxY = settings.value().noiseSettings().height() + minY - 1;
        this.otgWorldInfo = new OTGWorldInfo(minY, maxY);
        this.internalGenerator = new OTGChunkGenerator(
                OTG.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(otgBiomeProvider.getPresetFolderName()),
                (com.pg85.otg.interfaces.ILayerSource) otgBiomeProvider,
                OTG.getEngine().getDimensionPresetLoader().getGlobalIdMapping(otgBiomeProvider.getPresetFolderName()),
                otgWorldInfo
        );
        this.preset = OTG.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName(otgBiomeProvider.getPresetFolderName());
        this.deepDarkOnVanillaDepth = deepDarkOnVanillaDepth(this.preset);
        this.biomeRegistry = biomeRegistry;
        this.chunkDecorator = new OTGChunkDecorator();
        // NoiseCaveAquifers: Vanilla floods caves to the water level of the biome above, as OTG's terrain fills
        // water to it; without it, or without an aquifer in the noise settings (NoiseCaveAquifersEnabled: false,
        // or legacy caves, where Vanilla has no effect), carvers keep the noise settings' sea level, 63.
        // The disabled aquifer still reads this picker, so the gate is the aquifer itself, not the preset flag.
        this.globalFluidPicker = this.preset.getConfig().getNoiseCaveSettings().getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla
                && settings.value().aquifers().isPresent()
                ? createBiomeFluidPicker(this.internalGenerator, settings.value())
                : createFluidPicker(settings.value(), settings.value().seaLevel());
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSetLookup, RandomState randomState, long seed) {
        if (this.seed == 0L) {
            this.setSeed(BiomeManager.obfuscateSeed(seed), randomState);
        }
        initCaveComponents(randomState);
        StructureSettings structures = this.preset.getConfig().getStructureSettings();
        HolderLookup<StructureSet> sets = VillagePlacement.withSpacing(structureSetLookup, structures.getVillageSpacing(), structures.getVillageSeparation());
        // Vanilla hands getOrigin to the state eagerly; asked lazily, an existing world, whose spawn is already
        // set, searches only if a dimension_origin structure set asks where to generate.
        ChunkGeneratorStructureState state = ChunkGeneratorStructureState.createForNormal(randomState, seed, ChunkPos.ZERO,
                this.getBiomeSource(), sets);
        return VillagePlacement.withSpacing(state, sets, this.getBiomeSource(), seed, () -> getOrigin(randomState));
    }

    @Override
    public ChunkPos getOrigin(RandomState randomState) {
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
                        OTG.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.preset.getFolderName()));
                ChunkPos origin = LandSpawnOrigin.find((SharedOTGBiomeProvider) this.biomeSource, oceans);
                OTGLog.info(LogCategory.MAIN, "Spawn search origin for {}: chunk {}, {}, {} ocean biomes excluded ({} ms)",
                        this.preset.getFolderName(), origin.x(), origin.z(), oceans.size(),
                        (System.nanoTime() - start) / 1_000_000);
                this.origin = origin;
            }
            return this.origin;
        }
    }

    /**
     * Sets the OTG seed once. Both underground resolvers (the biome source's and the generator's) get the
     * same climate sampler before either is built, so they place the same biomes. The surface height
     * estimators are installed here, not in {@link #setServerLevel}, because vanilla asks for biomes
     * (structure starts) before the level is handed over.
     */
    public void setSeed(long seed, RandomState randomState) {
        synchronized (this) {
            if (this.seed == 0L) {
                this.seed = seed;
                this.climateSampler = VanillaClimateSampler.create(randomState.noises, seed,
                        this.settings.value().useLegacyRandomSource(), randomState.verticalAnchors());
                otgBiomeProvider.setClimateSampler(this.climateSampler);
                internalGenerator.setClimateSampler(this.climateSampler);
                otgBiomeProvider.setSeed(seed);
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
            OTGNoiseRouterData.CaveDensityComponents components = OTGNoiseRouterData.caveDensityComponentsForCarving(
                    randomState.noises, caveCfg,
                    this.preset.getFolderName(), ns.minY(), ns.height() + ns.minY(), regionScaling
            );

            // A RandomState of its own seeds the cave noises from the OTG seed.
            DensityFunction zero = DensityFunctions.zero();
            NoiseRouter caveRouter = new NoiseRouter(zero, zero, zero, zero, zero, zero, zero, components.combined());
            NoiseGeneratorSettings original = this.settings.value();
            RandomState caveRandomState = new RandomState(randomState.noises, this.seed, original.useLegacyRandomSource(),
                    caveRouter, randomState.verticalAnchors());
            this.caveState = new CaveState(caveRandomState, components);
            OTGLog.info(LogCategory.MAIN, "Created cave-only RandomState (terrain-independent density, debug components resolved)");
        }
    }

    public void setServerLevel(ServerLevel serverLevel) {
        synchronized (this) {
            if (this.serverLevel == null) {
                this.serverLevel = serverLevel;
                if (this.biomeRegistry == null) {
                    this.biomeRegistry = serverLevel.registryAccess().lookupOrThrow(Registries.BIOME);
                }
            }
        }
    }

    /**
     * Underground biome resolution needs the surface height (the depth fade) and the solid-surface height
     * (depth gates). These come from noise-column math, not shadow chunks: a shadow chunk per uncached
     * column would generate every chunk twice. Shadow generation stays where exact block columns matter.
     */
    private void installSurfaceHeightEstimators() {
        otgBiomeProvider.setSurfaceHeightEstimator(this::estimateSurfaceHeightCached);
        this.internalGenerator.setSurfaceHeightEstimator(this::estimateSurfaceHeightCached);
        int solidCeilingY = this.settings.value().noiseSettings().minY() + this.internalGenerator.getNoiseSizeY() * 8;
        otgBiomeProvider.setSolidSurfaceHeightEstimator(this::estimateSolidSurfaceHeightCached, solidCeilingY);
        this.internalGenerator.setSolidSurfaceHeightEstimator(this::estimateSolidSurfaceHeightCached, solidCeilingY);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel worldGenLevel, ChunkAccess chunkAccess, StructureManager structureManager) {
        long t0 = System.nanoTime();
        if (!OTG.getEngine().getPluginConfig().getDecorationEnabled()) {
            return;
        }
        ChunkCoordinate chunkBeingDecorated = getChunkCoordinate(worldGenLevel, chunkAccess);
        SharedWorldGenRegion worldGenRegion = createWorldGenRegion(
                this.preset.getFolderName(), worldGenLevel, chunkAccess);
        IBiome biome = this.internalGenerator.getCachedBiomeProvider().getNoiseBiome(
                (chunkAccess.getPos().x() << 2) + 2, (chunkAccess.getPos().z() << 2) + 2);

        Path worldSaveFolder = worldGenLevel.getLevel().getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).getParent();

        // Vanilla's steps up to the last one with a structure piece in this chunk, OTG's resources, then the rest.
        long tSuper = System.nanoTime();
        SplitBiomeDecoration vanillaDecoration = new SplitBiomeDecoration(this, worldGenLevel, chunkAccess, structureManager);
        vanillaDecoration.placeSteps(0, vanillaDecoration.lastStructureStep());
        long superElapsed = System.nanoTime() - tSuper;
        UndergroundBiomeMap undergroundMap =
                this.internalGenerator.buildUndergroundBiomeMap(chunkBeingDecorated, this.otgWorldInfo);
        worldGenRegion.deferShapes();
        this.chunkDecorator.decorate(chunkBeingDecorated, worldGenRegion, biome.getBiomeSettings(), getStructureCache(worldSaveFolder), undergroundMap);
        worldGenRegion.finishShapes();
        tSuper = System.nanoTime();
        vanillaDecoration.placeSteps(vanillaDecoration.lastStructureStep() + 1, vanillaDecoration.stepCount() - 1);
        superElapsed += System.nanoTime() - tSuper;
        superDecorationTotalNs.addAndGet(superElapsed);
        // Neighbouring chunks decorated before this one placed its structures can leave plants on its paths.
        StructurePathPlantCleaner.clearChunk(worldGenLevel, chunkAccess.getPos(), structureManager);

        // OTG's own snow/ice pass is skipped where vanilla's minecraft:freeze_top_layer ran above, or OTG's
        // temperature-based snow height would fight vanilla's one-layer rule. Vanilla decides once per chunk
        // by the biome at the chunk origin (minimum x and z, bottom of the world), so the same biome decides here.
        BlockPos decorationOrigin = SectionPos.of(chunkAccess.getPos(), worldGenLevel.getMinSectionY()).origin();
        if (!skipOTGFreezing(worldGenLevel, worldGenLevel.getBiome(decorationOrigin))) {
            worldGenRegion.deferShapes();
            this.chunkDecorator.doSnowAndIce(worldGenRegion, chunkBeingDecorated);
            worldGenRegion.finishShapes();
        }
        long totalElapsed = System.nanoTime() - t0;
        decorationTotalNs.addAndGet(totalElapsed);
        int count = decorationCount.incrementAndGet();
        if (count % TIMING_LOG_INTERVAL == 0) {
            OTGLog.info(LogCategory.PERFORMANCE, "decoration #{} avg={}ms (superDecorate avg={}ms)", count,
                    String.format("%.1f", decorationTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", superDecorationTotalNs.get() / 1_000_000.0 / count));
        }
    }

    /**
     * True when OTG's snow/ice pass has to leave a chunk alone whose decoration origin is in
     * {@code originBiome}: the biome gets vanilla's minecraft:freeze_top_layer (checked on its actual
     * generation settings, exactly like the feature's BiomeFilter), or it is a template biome, which
     * keeps vanilla's own decoration.
     */
    private boolean skipOTGFreezing(WorldGenLevel worldGenLevel, Holder<Biome> originBiome) {
        return this.skipOTGFreezing.computeIfAbsent(originBiome, biome -> {
            if (isTemplateBiome(biome)) {
                return true;
            }
            PlacedFeature freezeTopLayer = worldGenLevel.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .getValue(FREEZE_TOP_LAYER);
            return freezeTopLayer != null && getBiomeGenerationSettings(biome).hasFeature(freezeTopLayer);
        });
    }

    private boolean isTemplateBiome(Holder<Biome> biome) {
        IBiome[] presetBiomes = OTG.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.preset.getFolderName());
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
                    cache = OTG.getEngine().createCustomStructureCache(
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
        return super.createStructures(registryAccess, chunkGeneratorStructureState, structureManager, chunkAccess, structureTemplateManager, level)
                .whenComplete((chunk, error) -> {
                    long elapsed = System.nanoTime() - t0;
                    structuresTotalNs.addAndGet(elapsed);
                    int count = structuresCount.incrementAndGet();
                    if (count % TIMING_LOG_INTERVAL == 0) {
                        OTGLog.info(LogCategory.PERFORMANCE, "createStructures #{} avg={}ms", count,
                                String.format("%.1f", structuresTotalNs.get() / 1_000_000.0 / count));
                    }
                });
    }

    @Override
    public void createReferences(
            WorldGenLevel worldGenRegion,
            StructureManager structureManager,
            ChunkAccess chunkAccess
    ) {
        if (this.serverLevel == null) {
            this.setServerLevel(worldGenRegion.getLevel());
        }
        super.createReferences(worldGenRegion, structureManager, chunkAccess);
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
     * OTG biome at the quart column, so at a border the cave level can follow the neighbouring biome for up
     * to 3 blocks. {@code WaterLevelMin} is not applied: the aquifer's pockets take their fluid from this
     * too, and vanilla has them at any depth.
     */
    private static Aquifer.FluidPicker createBiomeFluidPicker(OTGChunkGenerator internalGenerator, NoiseGeneratorSettings noiseGeneratorSettings) {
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
     * The pre-26.1 CARVERS step: OTG legacy carvers plus the vanilla carvers of template biomes,
     * or, with modern caves, only the vanilla carvers that noise caves do not replace: modded
     * carvers and, with RavinesEnabled, the vanilla canyon.
     */
    private void applyCarvers(ChunkAccess chunkAccess, Blender blender, RandomState randomState,
                              @Nullable WorldGenRegion carverBiomeRegion, StructureManager structureManager) {
        long t0 = System.nanoTime();
        if (this.preset.getConfig().getCarverSettings().isUseModernCaves()) {
            applyVanillaCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager, true);
            long elapsed = System.nanoTime() - t0;
            carversTotalNs.addAndGet(elapsed);
            int count = carversCount.incrementAndGet();
            if (count % TIMING_LOG_INTERVAL == 0) {
                OTGLog.info(LogCategory.PERFORMANCE, "applyCarvers(modern) #{} avg={}ms", count,
                        String.format("%.1f", carversTotalNs.get() / 1_000_000.0 / count));
            }
            return;
        }

        handleOTGCarvers(randomState.seed(), chunkAccess);
        applyVanillaCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager, false);
    }

    /**
     * Vanilla {@code NoiseBasedChunkGenerator.generateCarvers} semantics with a lazy NoiseChunk: OTG-built
     * biomes carry no carvers, so for most chunks nothing is carved and the NoiseChunk, needed only to
     * apply the carving mask, is never built.
     *
     * @param modernCaves noise caves replace the vanilla default carvers; the carver index stays
     *                    positional so surviving (modded) carvers keep their vanilla seeds.
     *                    The legacy path counts carved carvers only.
     */
    private void applyVanillaCarvers(ChunkAccess chunkAccess, Blender blender, RandomState randomState,
                                     @Nullable WorldGenRegion carverBiomeRegion, StructureManager structureManager, boolean modernCaves) {
        NoiseBiomeResolver biomeResolver = this.getBiomeSource().createUncachedResolver(randomState);
        WorldgenRandom worldgenRandom = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        ChunkPos chunkPos = chunkAccess.getPos();
        VerticalAnchor.Context context = randomState.verticalAnchors();
        CarvingMask carvingMask = null;
        Holder<WorldCarver> vanillaCanyon = modernCaves && this.preset.getConfig().getCarverSettings().isRavinesEnabled()
                ? getVanillaCarver(carverBiomeRegion, VANILLA_CANYON) : null;
        boolean vanillaCaveCarvers = modernCaves && this.preset.getConfig().getNoiseCaveSettings().isVanillaCarvers();
        Holder<WorldCarver> vanillaCave = vanillaCaveCarvers ? getVanillaCarver(carverBiomeRegion, VANILLA_CAVE) : null;
        Holder<WorldCarver> vanillaCaveExtra = vanillaCaveCarvers
                ? getVanillaCarver(carverBiomeRegion, VANILLA_CAVE_EXTRA_UNDERGROUND) : null;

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
                    // Noise caves or OTG's legacy carvers replace the vanilla default carvers that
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
                    carvingMask = carveFrom(worldCarver, randomState.seed() + (long) m, chunkAccess, chunkPos2, context, worldgenRandom,
                            carvingMask);
                    ++m;
                }
                // OTG-built biomes carry no carvers: run the vanilla canyon with the carver index it
                // has in every vanilla overworld biome, so canyons start where vanilla's do. A biome
                // with its own (e.g. modded) canyon-type carver keeps only that one.
                // NoiseCaveVanillaCarvers: the same for vanilla's two cave carvers, unless the biome has its own
                // cave-type carver (template biomes carry both).
                if (vanillaCave != null && !hasCave) {
                    carvingMask = carveFrom(vanillaCave.value(), randomState.seed() + VANILLA_CAVE_CARVER_INDEX, chunkAccess, chunkPos2,
                            context, worldgenRandom, carvingMask);
                    if (vanillaCaveExtra != null) {
                        carvingMask = carveFrom(vanillaCaveExtra.value(), randomState.seed() + VANILLA_CAVE_EXTRA_UNDERGROUND_CARVER_INDEX,
                                chunkAccess, chunkPos2, context, worldgenRandom, carvingMask);
                    }
                }
                if (vanillaCanyon != null && !hasCanyon) {
                    carvingMask = carveFrom(vanillaCanyon.value(), randomState.seed() + VANILLA_CANYON_CARVER_INDEX, chunkAccess, chunkPos2,
                            context, worldgenRandom, carvingMask);
                }
            }
        }

        if (carvingMask != null && !carvingMask.isEmpty()) {
            try (NoiseChunk noiseChunk = this.createNoiseChunk(chunkAccess, structureManager, blender, randomState)) {
                applyCarvingMask(chunkAccess, carvingMask, randomState, this.settings.value().materialRule().value(),
                        noiseChunk, blender.getCarvingFilter());
            }
        }
    }

    /**
     * Marks a position for post-processing unless it already is: the chunk's list keeps duplicates, and
     * carving masks often cross noise caves whose aquifer already marked the same fluid.
     */
    private static void markForPostProcessingOnce(ChunkAccess chunk, BlockPos pos) {
        int section = chunk.getSectionIndex(pos.getY());
        ShortList[] lists = chunk.getPostProcessing();
        if (section >= 0 && section < lists.length && lists[section] != null
                && lists[section].contains(ProtoChunk.packOffsetCoordinates(pos))) {
            return;
        }
        chunk.markPosForPostProcessing(pos);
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

    /** A vanilla carver by key, or null if no registry is reachable or it is not registered. */
    private @Nullable Holder<WorldCarver> getVanillaCarver(@Nullable WorldGenRegion carverBiomeRegion, ResourceKey<WorldCarver> key) {
        Holder<WorldCarver> carver = this.vanillaCarvers.get(key);
        if (carver == null) {
            RegistryAccess registryAccess = carverBiomeRegion != null ? carverBiomeRegion.registryAccess()
                    : this.serverLevel != null ? this.serverLevel.registryAccess() : null;
            if (registryAccess == null) {
                return null;
            }
            carver = registryAccess.lookupOrThrow(Registries.CARVER).get(key).orElse(null);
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
     * its own column fill, which OTG does not use because OTG fills the terrain itself.
     * The aquifer decides what a carved block becomes, and dirt under carved-away grass gets
     * the material rule's top material.
     */
    private static void applyCarvingMask(ChunkAccess chunk, CarvingMask mask, RandomState randomState, MaterialRule materialRule,
                                         NoiseChunk noiseChunk, CarvingMask.@Nullable Filter filter) {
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
                    BlockState state = aquifer.computeSubstance(worldX, worldY, worldZ, 0.0);
                    if (state == NoiseColumn.SOLID) continue;
                    chunk.setBlockState(blockPos, state);
                    if (aquifer.shouldScheduleFluidUpdate() && !state.getFluidState().isEmpty()) {
                        markForPostProcessingOnce(chunk, blockPos);
                    }
                    if (hasGrass) {
                        helperPos.setWithOffset(blockPos, Direction.DOWN);
                        if (chunk.getBlockState(helperPos).is(Blocks.DIRT)) {
                            BlockState topMaterial = topMaterial(materialRule, randomState, chunk, noiseChunk.cachingSamplers(),
                                    helperPos, !state.getFluidState().isEmpty());
                            if (topMaterial != null) {
                                chunk.setBlockState(helperPos, topMaterial);
                                if (!topMaterial.getFluidState().isEmpty()) {
                                    markForPostProcessingOnce(chunk, helperPos);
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
        MaterialRuleContext context = new MaterialRuleContext(randomState.materialSystem(), randomState, volume, densitySamplers, chunk, null);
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
     * Whether the biome carries a carver that replaces OTG's legacy caves ({@code ravines == false})
     * or ravines ({@code ravines == true}). Only non-default carvers count, e.g. a cave mod's
     * carver: canyon-type ones replace OTG ravines, every other type replaces OTG caves. The
     * default vanilla carvers never disable OTG's, because OTG's carvers replace them.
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

    private void handleOTGCarvers(long seed, ChunkAccess chunkAccess) {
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
        // built. OTG only needs the aquifer and the cached samplers here (the terrain is OTG's),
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
                    carverSettings = withOTGTerrainAquifer(this.settings.value());
                    this.carverNoiseSettings = carverSettings;
                }
            }
        }
        return carverSettings;
    }

    /**
     * The vanilla aquifer estimates the terrain height from vanilla's overworld router
     * (preliminary_surface_level, and the depth in the deep dark exclusion), which has nothing
     * to do with OTG's terrain: carved blocks were flooded wherever vanilla's terrain is lower.
     * Both inputs are replaced by OTG's terrain height; the aquifer noises and the erosion part
     * of the exclusion stay vanilla's.
     *
     * <p>With {@code NoiseCaveAquifers: Vanilla} the deep dark exclusion takes the erosion and depth
     * the underground biome placement uses instead, see {@link #deepDarkExclusion}.</p>
     */
    private NoiseGeneratorSettings withOTGTerrainAquifer(NoiseGeneratorSettings settings) {
        if (settings.aquifers().isEmpty()) {
            return settings;
        }
        Aquifer.Config aquifers = settings.aquifers().get();
        int minY = settings.noiseSettings().minY();
        int maxY = minY + settings.noiseSettings().height() - 1;
        DensityFunction surfaceLevel = new OTGSurfaceLevelFunction(this::getAquiferSurfaceLevel, minY, maxY);
        // Vanilla depth is a y gradient of -1/128 per block plus a terrain offset that puts its
        // zero at the surface; here the zero is OTG's surface.
        DensityFunction blockY = DensityFunctions.yClampedGradient(-4064, 4064, -4064.0F, 4064.0F);
        DensityFunction depth = DensityFunctions.mul(DensityFunctions.add(surfaceLevel, DensityFunctions.mul(blockY,
                DensityFunctions.constant(-1.0F))), DensityFunctions.constant(1.0F / 128.0F));
        DensityFunction exclusion = this.preset.getConfig().getNoiseCaveSettings().getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla
                ? new OTGPositionFunction(this::deepDarkExclusion, -3.0F, 3.0F)
                : OverworldBiomeBuilder.deepDarkRegion(settings.noiseRouter().erosion(), depth);
        Aquifer.Config otgAquifers = new Aquifer.Config(
                aquifers.barrierNoise(),
                aquifers.fluidLevelFloodednessNoise(),
                aquifers.fluidLevelSpreadNoise(),
                aquifers.lavaNoise(),
                exclusion,
                surfaceLevel
        );
        return new NoiseGeneratorSettings(settings.noiseSettings(), settings.defaultFluid(),
                settings.noiseRouter(), settings.materialRule(), settings.spawnTarget(), settings.seaLevel(),
                settings.disableMobGeneration(), Optional.of(otgAquifers), settings.useLegacyRandomSource(),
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
     * Vanilla's preliminary_surface_level (find_top_surface, cell height 8) evaluated on OTG's
     * terrain density: the highest solid noise grid point of the column, ignoring water.
     * The aquifer samples quart corners, where OTG's interpolated density is the noise column
     * value itself, so one cached noise column per quart is exact.
     *
     * <p>With {@code NoiseCaveAquifers: Vanilla} and {@code NoiseCaveAquiferSurfaceDepth} above 0, the level is
     * lowered to the smooth reference: OTG's smooth column centre minus that many units of its smooth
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
        double[] column = new double[noiseSizeY + 1];
        this.internalGenerator.getNoiseColumn(column, quartX, quartZ);
        int minY = this.settings.value().noiseSettings().minY();
        int level = minY;
        for (int noiseY = noiseSizeY - 1; noiseY >= 0; noiseY--) {
            if (column[noiseY] > 0.0) {
                level = minY + noiseY * 8;
                break;
            }
        }
        // NoiseCaveAquiferSurfaceDepth: vanilla's preliminary surface sits where its smooth terrain density
        // passes a threshold, well under the real terrain where that is flat; the same on OTG's smooth column.
        NoiseCaveSettings caveSettings = this.preset.getConfig().getNoiseCaveSettings();
        double surfaceDepth = caveSettings.getAquiferSurfaceDepth();
        if (surfaceDepth > 0.0 && caveSettings.getNoiseCaveAquifers() == NoiseCaveAquifers.Vanilla) {
            OTGChunkGenerator.SmoothColumn smooth = this.internalGenerator.getSmoothColumn(quartX, quartZ);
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
     * Runs the former NOISE, SURFACE and CARVERS steps in order: OTG noise fill (surface included, then
     * noise caves), then carvers. The work runs on the background executor, as in vanilla: the calling
     * thread runs one task at a time, so working inline would serialise terrain generation.
     */
    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(
            ChunkAccess chunkAccess, Blender blender, RandomState randomState, StructureManager structureManager,
            @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes
    ) {
        return CompletableFuture.supplyAsync(
                () -> buildTerrainNow(chunkAccess, blender, randomState, structureManager, carverBiomeRegion, possibleBiomes),
                Util.backgroundExecutor().forName("buildTerrain"));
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

        ChunkBuffer buffer = createChunkBuffer(chunkAccess);
        Random random = getRandomFromChunkCoord(chunkCoord);
        long tNoise = System.nanoTime();
        try {
            this.internalGenerator.populateNoise(otgWorldInfo, buffer,
                    buffer.getChunkCoordinate(), structures, random);
            long noiseElapsed = System.nanoTime() - tNoise;
            populateNoiseTotalNs.addAndGet(noiseElapsed);

            // Large ore veins are placed only with modern caves. Their densities are sampled once per
            // chunk, here, for both the material pass (veins win over the rules) and carving (veins
            // go into the blocks it keeps solid). A null placer means veins are not placed at all; a
            // null chunk means none reaches into this chunk.
            boolean modernCaves = this.preset.getConfig().getCarverSettings().isUseModernCaves();
            OreVeinPlacer veinPlacer = modernCaves ? getOreVeinPlacer() : null;
            NoiseSettings veinNoiseSettings = this.settings.value().noiseSettings();
            OreVeinPlacer.Chunk oreVeins = veinPlacer == null ? null
                    : veinPlacer.forChunk(randomState, chunkAccess.getPos().getMinBlockX(), chunkAccess.getPos().getMinBlockZ(),
                            veinNoiseSettings.minY(), veinNoiseSettings.minY() + veinNoiseSettings.height());

            applyBiomeMaterialRules(chunkAccess, randomState, carverBiomeRegion, possibleBiomes, veinPlacer, oreVeins);

            if (modernCaves) {
                long tCarve = System.nanoTime();
                Beardifier beardifier = carveSideStructures
                        ? carveSideBeardifier(structureManager, pos, SharedOTGChunkGenerator::isCarveSideAdaptation) : null;
                // NoiseCaveVanillaEvaluation: beard_thin structures (villages) also join the final density their
                // caves are carved from, as in vanilla; they stay in the fill too, which raises their floors.
                NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
                Beardifier thinBeardifier = caveCfg.isVanillaEvaluation() && caveCfg.isCavesEnabled()
                        ? carveSideBeardifier(structureManager, pos, adjustment -> adjustment == TerrainAdjustment.BEARD_THIN) : null;
                carveWithNoise(randomState, chunkAccess, buffer, veinPlacer, oreVeins, beardifier, thinBeardifier);
                long carveElapsed = System.nanoTime() - tCarve;
                carveWithNoiseTotalNs.addAndGet(carveElapsed);
            }
        } finally {
            OTGChunkGenerator.CURRENT_CAVE_MAP.remove();
        }

        long totalElapsed = System.nanoTime() - t0;
        fillNoiseTotalNs.addAndGet(totalElapsed);
        int count = fillNoiseCount.incrementAndGet();
        if (count % TIMING_LOG_INTERVAL == 0) {
            OTGLog.info(LogCategory.PERFORMANCE, "fillFromNoise #{} avg={}ms (populateNoise={}ms carveWithNoise={}ms)", count,
                    String.format("%.1f", fillNoiseTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", populateNoiseTotalNs.get() / 1_000_000.0 / count),
                    String.format("%.1f", carveWithNoiseTotalNs.get() / 1_000_000.0 / count));
        }

        applyCarvers(chunkAccess, blender, randomState, carverBiomeRegion, structureManager);

        return chunkAccess;
    }

    /**
     * Runs the biomes' UndergroundMaterialRule over the filled terrain, before noise caves are
     * carved. Ore veins are only placed with modern caves, so only then do they take precedence.
     */
    private void applyBiomeMaterialRules(ChunkAccess chunkAccess, RandomState randomState, @Nullable WorldGenRegion carverBiomeRegion,
                                         Set<Holder<Biome>> possibleBiomes, @Nullable OreVeinPlacer veinPlacer, OreVeinPlacer.@Nullable Chunk oreVeins) {
        BiomeMaterialRules rules = this.biomeMaterialRules;
        if (rules == null) {
            RegistryAccess registryAccess = carverBiomeRegion != null ? carverBiomeRegion.registryAccess()
                    : this.serverLevel != null ? this.serverLevel.registryAccess() : null;
            if (registryAccess == null) {
                return;
            }
            rules = BiomeMaterialRules.create(
                    OTG.getEngine().getDimensionPresetLoader().getGlobalIdMapping(this.preset.getFolderName()), registryAccess);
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
                                @Nullable Beardifier beardifier, @Nullable Beardifier thinBeardifier) {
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
        // caves. OTG never runs that pass, so the veins go into the blocks this loop keeps solid.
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
                OTGLog.warn(LogCategory.MAIN, "NoiseCaveAquifers: Vanilla needs NoiseCaveAquifersEnabled: true in preset {}; noise caves stay dry.",
                        this.preset.getFolderName());
            }
        }
        // Carved air written by the aquifer pass, packed as local x, z and y - minY, so that
        // terrain fluids next to it (oceans, lakes) can be made to flow in instead of floating.
        int[] carvedAir = aquifer != null ? new int[1024] : null;
        int carvedAirCount = 0;
        // Positions marked for post-processing, packed the same way: a fluid block is marked at most once
        // (the chunk's list does not deduplicate), and fluid the aquifer placed is never marked again by the
        // terrain-fluid pass, which vanilla does not do either.
        BitSet postProcessed = aquifer != null ? new BitSet() : null;
        BitSet aquiferFluid = aquifer != null ? new BitSet() : null;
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
                        // Only the part that keeps rock: OTG's fill already cut the ground above the floors with its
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
                                    if (carvedAirCount == carvedAir.length) {
                                        carvedAir = Arrays.copyOf(carvedAir, carvedAirCount * 2);
                                    }
                                    carvedAir[carvedAirCount++] = (worldY - minY) << 8 | z << 4 | x;
                                } else {
                                    int packed = (worldY - minY) << 8 | z << 4 | x;
                                    aquiferFluid.set(packed);
                                    if (aquifer.shouldScheduleFluidUpdate()) {
                                        postProcessed.set(packed);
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

        if (aquifer != null && lowestTerrainFluidY != Integer.MAX_VALUE) {
            letTerrainFluidsFlow(targetChunk, carvedAir, carvedAirCount, minX, minY, minZ, lowestTerrainFluidY,
                    postProcessed, aquiferFluid);
        }

        if (firstChunk) {
            OTGLog.info(LogCategory.PERFORMANCE, "carveWithNoise chunk(0,0): carved={} skippedSolid={}", carved, skippedSolid);
        }
    }

    /**
     * Vanilla hands its aquifer and adds its beardifier to the final density, and the aquifer's rock barriers
     * compare against that scale; the density of a block is mapped to it. Without noise caves it is the solid 1.0.
     */
    private static double finalDensity(@Nullable NoiseCaveLattice lattice, double density) {
        return lattice == null ? NoiseCaveLattice.squeeze(density) : lattice.finalDensity(density);
    }

    /**
     * Terrain fluids (oceans, rivers, lakes) are placed by OTG's terrain fill, not by the aquifer, so
     * nothing schedules them to flow. Where the aquifer left a carved block dry beside or under one, the
     * fluid is marked for post-processing, which makes it flow into the cave when the chunk is promoted
     * (vanilla's own aquifer marks its fluid in the same way where two fluid levels meet). Only
     * neighbours inside this chunk are visible here.
     *
     * @param marked       positions already marked, updated here; each is marked at most once
     * @param aquiferFluid fluid the aquifer placed, left to the aquifer's own marking
     */
    private static void letTerrainFluidsFlow(ChunkAccess chunk, int[] carvedAir, int count, int minX, int minY, int minZ,
                                             int lowestTerrainFluidY, BitSet marked, BitSet aquiferFluid) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        FluidMarker marker = new FluidMarker(chunk, pos, marked, aquiferFluid, minX, minY, minZ);
        for (int i = 0; i < count; i++) {
            int packed = carvedAir[i];
            int x = packed & 15;
            int z = (packed >> 4) & 15;
            int y = (packed >> 8) + minY;
            if (y + 1 < lowestTerrainFluidY) {
                continue;
            }
            marker.mark(x, y + 1, z);
            if (x > 0) marker.mark(x - 1, y, z);
            if (x < 15) marker.mark(x + 1, y, z);
            if (z > 0) marker.mark(x, y, z - 1);
            if (z < 15) marker.mark(x, y, z + 1);
        }
    }

    private record FluidMarker(ChunkAccess chunk, BlockPos.MutableBlockPos pos, BitSet marked, BitSet aquiferFluid,
                               int minX, int minY, int minZ) {
        /** Marks the fluid at local x, z and world y for post-processing, once, unless the aquifer placed it. */
        void mark(int x, int y, int z) {
            int packed = (y - this.minY) << 8 | z << 4 | x;
            if (this.marked.get(packed) || this.aquiferFluid.get(packed)) {
                return;
            }
            this.pos.set(this.minX + x, y, this.minZ + z);
            if (!this.chunk.getBlockState(this.pos).getFluidState().isEmpty()) {
                this.marked.set(packed);
                // The material rule pass may already have marked fluid it placed.
                markForPostProcessingOnce(this.chunk, this.pos);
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
     * The noise cave lattice over a corner volume whose first corner is OTG's noise column noiseX, noiseZ. With
     * {@code NoiseCaveVanillaEvaluation} the noodle caves are sampled at every block of blockVolume: their
     * sub-noises are interpolated separately and combined per block, as vanilla's are.
     */
    private NoiseCaveLattice sampleNoiseCaveLattice(CaveState caveState, DensityVolume cornerVolume, int noiseX, int noiseZ,
                                                    DensityVolume blockVolume) {
        NoiseCaveSettings caveCfg = this.preset.getConfig().getNoiseCaveSettings();
        OTGNoiseRouterData.CaveDensityComponents components = caveState.components();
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
     * OTG's terrain density at the cave lattice corners, in the units of vanilla's sloped_cheese. The lattice is
     * OTG's own noise grid, so the corners are the noise column values the terrain fill interpolated.
     */
    private float[] terrainCorners(int noiseX, int noiseZ, DensityVolume cornerVolume) {
        int cornersXZ = cornerVolume.sizeX();
        int cornersY = cornerVolume.sizeY();
        double[] column = new double[this.internalGenerator.getNoiseSizeY() + 1];
        float[] terrain = new float[cornerVolume.size()];
        for (int cx = 0; cx < cornersXZ; cx++) {
            for (int cz = 0; cz < cornersXZ; cz++) {
                this.internalGenerator.getNoiseColumn(column, noiseX + cx, noiseZ + cz);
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
            boolean underFluid = aquiferChunk == null && minY + topSolid + 1 < this.getSeaLevel();
            for (int y = 0; y < height; y++) {
                int blockY = minY + y;
                if (!solid[y]) {
                    if (blockY < this.getSeaLevel()) {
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
        addFact.accept("OTG Debug", "{ " + otgWorldInfo.toString() + " }");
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

    /** Quart-resolution surface height estimates for underground biome resolution. */
    private final com.pg85.otg.util.ThreadSafeLRUCache<Long, Integer> surfaceEstimateCache =
            new com.pg85.otg.util.ThreadSafeLRUCache<>(16384);

    /**
     * Approximate surface height (highest non-air, so ocean surface over water) from noise-column math.
     * Cached at quart resolution: underground biome placement samples quart-aligned coords, so chunk
     * borders stay seam-consistent.
     */
    private int estimateSurfaceHeightCached(int worldX, int worldZ) {
        int quartX = worldX >> 2;
        int quartZ = worldZ >> 2;
        Long key = quartCacheKey(quartX, quartZ);
        Integer cached = this.surfaceEstimateCache.get(key);
        if (cached != null) {
            return cached;
        }
        int height = sampleTopNonAirLegacy(quartX << 2, quartZ << 2);
        this.surfaceEstimateCache.put(key, height);
        return height;
    }

    /** Quart-resolution solid-surface heights for the underground depth gates. */
    private final com.pg85.otg.util.ThreadSafeLRUCache<Long, Integer> solidSurfaceEstimateCache =
            new com.pg85.otg.util.ThreadSafeLRUCache<>(16384);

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
        int height = estimateSolidSurfaceHeight(quartX << 2, quartZ << 2);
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
        int size = this.internalGenerator.getNoiseSizeY() + 1;
        double[] x0z0 = new double[size];
        double[] x0z1 = new double[size];
        double[] x1z0 = new double[size];
        double[] x1z1 = new double[size];
        this.internalGenerator.getNoiseColumn(x0z0, noiseX, noiseZ);
        this.internalGenerator.getNoiseColumn(x0z1, noiseX, noiseZ + 1);
        this.internalGenerator.getNoiseColumn(x1z0, noiseX + 1, noiseZ);
        this.internalGenerator.getNoiseColumn(x1z1, noiseX + 1, noiseZ + 1);
        return new NoiseColumnCorners(x0z0, x0z1, x1z0, x1z1,
                Math.floorMod(x, 4) / 4.0, Math.floorMod(z, 4) / 4.0);
    }

    /**
     * Raw terrain density of one block, interpolated in the same order as the terrain fill in
     * {@code OTGChunkGenerator} (Y, then X, then Z), so its sign matches the placed terrain exactly.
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
     * {@code Noise3D} underground placement keeps {@link #estimateSurfaceHeightCached} so existing
     * worlds generate unchanged.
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

    /**
     * Walks OTG's terrain density down one column and returns one above the first block that is
     * not air (the top block, ocean water included), or the minimum Y.
     *
     * <p>Deliberately kept as it was for the {@code Noise3D} underground placement, which depends on
     * it through {@link #estimateSurfaceHeightCached}: it passes the corners to {@code lerp3} in
     * X, Z, Y order instead of X, Y, Z, so Y is not interpolated within a noise cell and the result
     * leans towards the column at z + 1. Fixing it would move underground biomes in existing
     * worlds. New code uses {@link #estimateSolidSurfaceHeight}.</p>
     */
    private int sampleTopNonAirLegacy(int x, int z) {
        int minY = this.settings.value().noiseSettings().minY();
        int xStart = Math.floorDiv(x, 4);
        int zStart = Math.floorDiv(z, 4);
        int xProgress = Math.floorMod(x, 4);
        int zProgress = Math.floorMod(z, 4);
        double xLerp = (double) xProgress / 4.0;
        double zLerp = (double) zProgress / 4.0;
        double[][] noiseData = new double[4][this.internalGenerator.getNoiseSizeY() + 1];

        for (int i = 0; i < noiseData.length; i++) {
            noiseData[i] = new double[this.internalGenerator.getNoiseSizeY() + 1];
        }

        this.internalGenerator.getNoiseColumn(noiseData[0], xStart, zStart);
        this.internalGenerator.getNoiseColumn(noiseData[1], xStart, zStart + 1);
        this.internalGenerator.getNoiseColumn(noiseData[2], xStart + 1, zStart);
        this.internalGenerator.getNoiseColumn(noiseData[3], xStart + 1, zStart + 1);

        for (int noiseY = this.internalGenerator.getNoiseSizeY() - 1; noiseY >= 0; --noiseY) {
            double val000 = noiseData[0][noiseY];
            double val010 = noiseData[1][noiseY];
            double val100 = noiseData[2][noiseY];
            double val110 = noiseData[3][noiseY];
            double val001 = noiseData[0][noiseY + 1];
            double val011 = noiseData[1][noiseY + 1];
            double val101 = noiseData[2][noiseY + 1];
            double val111 = noiseData[3][noiseY + 1];

            for (int pieceY = 7; pieceY >= 0; --pieceY) {
                double yLerp = (double) pieceY / 8.0;
                double density = MathHelper.lerp3(xLerp, yLerp, zLerp, val000, val100, val010, val110, val001, val101, val011, val111);

                int y = (noiseY * 8) + pieceY;

                int blockY = y + minY;
                boolean solid = density > 0.0D;
                boolean fluid = !solid && blockY < this.getSeaLevel();
                if (solid || fluid) {
                    return blockY + 1;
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
