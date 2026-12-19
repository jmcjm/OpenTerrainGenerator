package com.pg85.otg.shared.registry;

import com.pg85.otg.OTG;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.config.settings.preset.*;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.loader.WorldPresetConfigLoader;
import com.pg85.otg.platform.noise.OTGNoiseParamRegistry;
import com.pg85.otg.platform.noise.OTGNoiseRouterBuilder;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.shared.mixin.MappedRegistryAccessor;
import com.pg85.otg.shared.mixin.RegistryLoadTaskAccessor;
import com.pg85.otg.shared.mixin.TimelineAccessor;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.minecraft.OTGDimensionType;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.material.VanillaMaterialRules;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.timeline.AttributeTrack;
import net.minecraft.world.timeline.Timeline;
import net.minecraft.world.timeline.Timelines;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import com.pg85.otg.shared.i18n.OTGTranslations;

import java.util.*;
import java.util.function.Function;
import java.util.function.LongFunction;

/**
 * Shared utility methods extracted from platform-specific RegistryLoaderMixin classes.
 * All methods are static and platform-agnostic.
 */
public final class OTGRegistryHelper {

    private OTGRegistryHelper() {}

    // --- Functional interfaces for platform-specific operations ---

    @FunctionalInterface
    public interface ChunkGeneratorFactory {
        ChunkGenerator create(String presetFolder, Holder<NoiseGeneratorSettings> noiseRef, Registry<Biome> biomeReg);
    }

    // --- Registry lookup ---

    /**
     * The registries of one {@code RegistryDataLoader.load} batch, plus the lookups their
     * elements are decoded against (static registries with their pending tags, and the
     * batch's own registries).
     */
    public static final class LoadContext {
        private final Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> registries;
        private final HolderGetter.Provider lookups;

        private LoadContext(Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> registries, HolderGetter.Provider lookups) {
            this.registries = registries;
            this.lookups = lookups;
        }

        @SuppressWarnings("unchecked")
        public <T> @Nullable WritableRegistry<T> registry(ResourceKey<? extends Registry<T>> key) {
            return (WritableRegistry<T>) this.registries.get(key);
        }

        public <T> HolderGetter<T> lookup(ResourceKey<? extends Registry<? extends T>> key) {
            return this.lookups.<T>lookup(key)
                    .orElseThrow(() -> new IllegalStateException("No registry lookup for " + key.identifier()));
        }
    }

    // RegistryDataLoader hands the same load-task list to createContext() and, once every
    // task has loaded, to the completion lambda OTG hooks. The list is the key that carries
    // the decoding context across; weak keys drop it when a load fails before completion.
    private static final Map<List<?>, HolderGetter.Provider> LOAD_CONTEXTS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** Called from the platform RegistryLoaderMixin when RegistryDataLoader builds its decoding context. */
    public static void rememberLoadContext(List<?> loadTasks, HolderGetter.Provider lookups) {
        LOAD_CONTEXTS.put(loadTasks, lookups);
    }

    public static <T> @Nullable WritableRegistry<T> getRegistry(LoadContext context, ResourceKey<? extends Registry<T>> key) {
        return context.registry(key);
    }

    public static <T> WritableRegistry<T> getRegistryOrThrow(LoadContext context, ResourceKey<? extends Registry<T>> key) {
        WritableRegistry<T> registry = getRegistry(context, key);
        if (registry == null) {
            throw new RuntimeException("Could not find registry for key " + key.identifier());
        }
        return registry;
    }

    /**
     * Registration lookup whose {@code get} only finds entries that are actually registered.
     * A plain registration lookup creates a forward reference for any key, which turns a
     * missing entry into an "unbound values" crash when the registry freezes.
     * {@link Registry#get(ResourceKey)} only reads the registry, and on NeoForge it also
     * resolves registry aliases of renamed entries, which {@code containsKey} does not.
     */
    static <T> HolderGetter<T> registeredLookup(WritableRegistry<T> registry) {
        HolderGetter<T> lookup = registry.createRegistrationLookup();
        return new HolderGetter<>() {
            @Override
            public Optional<Holder.Reference<T>> get(ResourceKey<T> key) {
                return registry.get(key);
            }

            @Override
            public Optional<HolderSet.Named<T>> get(TagKey<T> tag) {
                return lookup.get(tag);
            }
        };
    }

    /**
     * Value of a registry entry, also while the registry is still loading. Holders only get
     * their values bound when the registry freezes, so before that the value is looked up
     * through the registry's value-to-holder map.
     */
    @SuppressWarnings("unchecked")
    public static <T> @Nullable T valueOf(Registry<T> registry, ResourceKey<T> key) {
        Optional<Holder.Reference<T>> holder = registry.get(key);
        if (holder.isEmpty()) {
            return null;
        }
        if (holder.get().isBound()) {
            return holder.get().value();
        }
        if (registry instanceof MappedRegistryAccessor accessor) {
            for (Map.Entry<Object, Holder.Reference<Object>> entry : accessor.otg$getByValue().entrySet()) {
                if (entry.getValue() == holder.get()) {
                    return (T) entry.getKey();
                }
            }
        }
        return null;
    }

    // --- Noise ---

    public static @NotNull NoiseRouter getZeroNoiseRouter() {
        return new NoiseRouter(
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero(),
                DensityFunctions.zero()
        );
    }

    // --- Dimension types ---

    private static ResourceKey<Timeline> fixedTimeTimelineKey(long fixedTime) {
        return ResourceKey.create(Registries.TIMELINE, Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "fixed_time/" + fixedTime));
    }

    /**
     * Builds the DimensionType of an OTG dimension created at runtime (registries frozen).
     * A FixedTime only applies if its timeline was registered at world load, which is the
     * case for every preset that was loaded then.
     */
    public static @NotNull DimensionType getDimensionType(DimensionSettings settings, RegistryAccess registryAccess) {
        Registry<Timeline> timelines = registryAccess.lookupOrThrow(Registries.TIMELINE);
        return getDimensionType(
                settings,
                registryAccess.lookupOrThrow(Registries.DIMENSION_TYPE),
                registryAccess.lookupOrThrow(Registries.BLOCK),
                fixedTime -> timelines.get(fixedTimeTimelineKey(fixedTime)).<Holder<Timeline>>map(holder -> holder));
    }

    /**
     * 26.3 moved most dimension type flags into environment attributes, a skybox, a cardinal
     * light type and timelines. Those parts come from the vanilla dimension type named by
     * EffectsLocation (the same id selected the client-side dimension effects on 1.21.1);
     * OTG's own flags are then written over the copied attributes.
     */
    private static @NotNull DimensionType getDimensionType(
            DimensionSettings settings,
            Registry<DimensionType> dimensionTypes,
            HolderGetter<Block> blocks,
            LongFunction<Optional<Holder<Timeline>>> fixedTimeTimeline
    ) {
        DimensionType template = getTemplateDimensionType(settings, dimensionTypes);

        boolean ultraWarm = settings.isUltraWarm();
        boolean bedWorks = settings.isBedWorks();
        EnvironmentAttributeMap attributes = EnvironmentAttributeMap.builder()
                .putAll(template.attributes())
                .set(EnvironmentAttributes.WATER_EVAPORATES, ultraWarm)
                .set(EnvironmentAttributes.FAST_LAVA, ultraWarm)
                .set(EnvironmentAttributes.DEFAULT_DRIPSTONE_PARTICLE, ultraWarm ? ParticleTypes.DRIPPING_DRIPSTONE_LAVA : ParticleTypes.DRIPPING_DRIPSTONE_WATER)
                .set(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, settings.isNatural())
                .set(EnvironmentAttributes.BED_RULE, bedWorks ? BedRule.CAN_SLEEP_WHEN_DARK : BedRule.DESTROY_ON_USE)
                .set(EnvironmentAttributes.STRAW_BED_RULE, bedWorks ? BedRule.DESTROY_ON_LEAVE : BedRule.DESTROY_ON_USE)
                .set(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS, settings.isRespawnAnchorWorks())
                .set(EnvironmentAttributes.PIGLINS_ZOMBIFY, !settings.isPiglinSafe())
                .set(EnvironmentAttributes.CAN_START_RAID, settings.isHasRaids())
                .build();

        HolderSet<Timeline> timelines = template.timelines();
        if (settings.getFixedTime().isPresent()) {
            timelines = withFixedTime(timelines, settings.getFixedTime().getAsLong(), fixedTimeTimeline);
        }

        return new DimensionType(
                settings.getFixedTime().isPresent(),
                settings.isHasSkyLight(),
                settings.isHasCeiling(),
                false,
                settings.getCoordinateScale(),
                settings.getMinY(),
                settings.getHeight(),
                settings.getLogicalHeight(),
                infiniburnTag(blocks, settings.getInfiniburn()),
                (float) settings.getAmbientLight(),
                new DimensionType.MonsterSettings(
                        UniformInt.of(
                                settings.getMonsterSpawnLightVariationMin(),
                                settings.getMonsterSpawnLightVariationMax()
                        ),
                        settings.getMonsterSpawnLightLimit()
                ),
                template.skybox(),
                template.cardinalLightType(),
                attributes,
                timelines,
                template.defaultClock()
        );
    }

    /** The block tag named by Infiniburn; an unknown or malformed tag is reported and replaced by vanilla's overworld tag. */
    private static HolderSet<Block> infiniburnTag(HolderGetter<Block> blocks, String infiniburn) {
        Identifier id = Identifier.tryParse(infiniburn.startsWith("#") ? infiniburn.substring(1) : infiniburn);
        Optional<HolderSet.Named<Block>> tag = id == null ? Optional.empty() : blocks.get(TagKey.create(Registries.BLOCK, id));
        if (tag.isPresent()) {
            return tag.get();
        }
        OTGLog.warn("Infiniburn {} is not a known block tag, using {}", infiniburn, BlockTags.INFINIBURN_OVERWORLD.location());
        return blocks.getOrThrow(BlockTags.INFINIBURN_OVERWORLD);
    }

    private static DimensionType getTemplateDimensionType(DimensionSettings settings, Registry<DimensionType> dimensionTypes) {
        Identifier effects = Identifier.tryParse(settings.getEffectsLocation().toLowerCase(Locale.ROOT));
        if (effects != null) {
            DimensionType template = valueOf(dimensionTypes, ResourceKey.create(Registries.DIMENSION_TYPE, effects));
            if (template != null) {
                return template;
            }
        }
        OTGLog.warn("EffectsLocation {} does not name a dimension type, using minecraft:overworld", settings.getEffectsLocation());
        DimensionType overworld = valueOf(dimensionTypes, BuiltinDimensionTypes.OVERWORLD);
        if (overworld == null) {
            throw new IllegalStateException("Dimension type minecraft:overworld is missing");
        }
        return overworld;
    }

    /**
     * Replaces the day timeline with the frozen otg:fixed_time/&lt;time&gt; timeline. On 1.21.1
     * FixedTime froze the time of day (sun position, sky light and colours, day/night mob
     * behaviour) while moon phases and villager schedules kept following the level clock,
     * which is exactly the split between minecraft:day and the other overworld timelines.
     */
    private static HolderSet<Timeline> withFixedTime(HolderSet<Timeline> timelines, long fixedTime, LongFunction<Optional<Holder<Timeline>>> fixedTimeTimeline) {
        if (timelines.stream().noneMatch(timeline -> timeline.is(Timelines.OVERWORLD_DAY))) {
            // Skyboxes without a day timeline (nether, end) have nothing time-of-day based to freeze
            return timelines;
        }
        Optional<Holder<Timeline>> frozen = fixedTimeTimeline.apply(fixedTime);
        if (frozen.isEmpty()) {
            OTGLog.warn("No timeline registered for FixedTime {}, time of day will pass normally", fixedTime);
            return timelines;
        }
        List<Holder<Timeline>> result = new ArrayList<>();
        timelines.stream().filter(timeline -> !timeline.is(Timelines.OVERWORLD_DAY)).forEach(result::add);
        result.add(frozen.get());
        return HolderSet.direct(result);
    }

    /**
     * Registers otg:fixed_time/&lt;time&gt;: every track of the vanilla day timeline, sampled at
     * the fixed time and turned into a constant. It has no time markers, so it does not clash
     * with the day timeline's markers on the same clock.
     */
    private static void registerFixedTimeTimeline(WritableRegistry<Timeline> timelines, long fixedTime) {
        ResourceKey<Timeline> key = fixedTimeTimelineKey(fixedTime);
        if (timelines.containsKey(key)) {
            return;
        }
        Timeline day = valueOf(timelines, Timelines.OVERWORLD_DAY);
        if (day == null) {
            OTGLog.warn("Timeline minecraft:day is missing, FixedTime {} cannot be applied", fixedTime);
            return;
        }
        Timeline.Builder builder = Timeline.builder(day.clock());
        Optional<Integer> periodTicks = day.periodTicks();
        ((TimelineAccessor) day).otg$getTracks().forEach((attribute, track) -> freezeTrack(builder, attribute, track, periodTicks, fixedTime));
        timelines.register(key, builder.build(), RegistrationInfo.BUILT_IN);
        OTGLog.info("Registered timeline: {}", key.identifier());
    }

    @SuppressWarnings("unchecked")
    private static <V, A> void freezeTrack(Timeline.Builder builder, EnvironmentAttribute<V> attribute, AttributeTrack<?, ?> rawTrack, Optional<Integer> periodTicks, long ticks) {
        AttributeTrack<V, A> track = (AttributeTrack<V, A>) rawTrack;
        A value = track.argumentTrack().bakeSampler(periodTicks, track.modifier().argumentKeyframeLerp(attribute)).sample(ticks);
        builder.addModifierTrack(attribute, track.modifier(), keyframes -> keyframes.addKeyframe(0, value));
    }

    public static @NotNull HashMap<DimensionPreset, ResourceKey<DimensionType>> registerDimensionTypes(LoadContext context) {
        var map = new HashMap<DimensionPreset, ResourceKey<DimensionType>>();
        WritableRegistry<DimensionType> dimensionTypes = getRegistryOrThrow(context, Registries.DIMENSION_TYPE);
        WritableRegistry<Timeline> timelines = getRegistryOrThrow(context, Registries.TIMELINE);
        HolderGetter<Block> blocks = context.lookup(Registries.BLOCK);
        HolderGetter<Timeline> timelineLookup = timelines.createRegistrationLookup();
        for (DimensionPreset preset : OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets()) {
            OTGDimensionType otgDimensionType = preset.getConfig().getDimensionSettings().getDimensionType();
            ResourceKey<DimensionType> dimensionKey = switch (otgDimensionType) {
                case OVERWORLD -> BuiltinDimensionTypes.OVERWORLD;
                case NETHER -> BuiltinDimensionTypes.NETHER;
                case END -> BuiltinDimensionTypes.END;
                case OTG -> {
                    Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, preset.getRegistryName().toLowerCase(Locale.ROOT));
                    ResourceKey<DimensionType> dimensionTypeKey = ResourceKey.create(Registries.DIMENSION_TYPE, id);
                    if (dimensionTypes.containsKey(dimensionTypeKey)) {
                        OTGLog.warn("Dimension type {} already registered; skipping duplicate", dimensionTypeKey.identifier());
                        yield dimensionTypeKey;
                    }
                    DimensionSettings settings = preset.getConfig().getDimensionSettings();
                    if (settings.getFixedTime().isPresent()) {
                        registerFixedTimeTimeline(timelines, settings.getFixedTime().getAsLong());
                    }
                    DimensionType dimensionType = getDimensionType(settings, dimensionTypes, blocks,
                            fixedTime -> timelines.containsKey(fixedTimeTimelineKey(fixedTime))
                                    ? Optional.<Holder<Timeline>>of(timelineLookup.getOrThrow(fixedTimeTimelineKey(fixedTime)))
                                    : Optional.empty());
                    dimensionTypes.register(dimensionTypeKey, dimensionType, RegistrationInfo.BUILT_IN);
                    OTGLog.info("Registered dimension type: {}", dimensionTypeKey.identifier());
                    yield dimensionTypeKey;
                }
            };
            map.put(preset, dimensionKey);
        }
        return map;
    }

    // --- World presets ---

    public static void registerWorldPresets(
            DimensionPreset preset,
            WritableRegistry<WorldPreset> worldPresets,
            Map<ResourceKey<LevelStem>, LevelStem> levelStems,
            Set<String> yamlClaimedIds
    ) {
        String presetId = preset.getRegistryName().toLowerCase(Locale.ROOT);
        // An explicit WorldPreset YAML with the same normalized id is the source of truth and
        // gets registered later in loadOTGPresets. Defer to it instead of racing for the same
        // otg:<id> key (both paths registering it is the duplicate-key crash on world load).
        if (yamlClaimedIds.contains(presetId)) {
            OTGLog.info("World preset otg:{} is defined by a WorldPreset YAML; skipping auto-registration from DimensionPreset '{}'", presetId, preset.getRegistryName());
            return;
        }
        Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, presetId);
        ResourceKey<WorldPreset> key = ResourceKey.create(Registries.WORLD_PRESET, id);
        if (worldPresets.containsKey(key)) {
            OTGLog.warn("World preset {} already registered; skipping duplicate", key.identifier());
            return;
        }
        worldPresets.register(key, new WorldPreset(levelStems), RegistrationInfo.BUILT_IN);
        OTGTranslations.put(
            "generator." + Constants.MOD_ID_SHORT + "." + presetId,
            preset.getConfig().getPresetInfo().getDisplayName());
        OTGLog.info("Registered world preset: {}", key.identifier());
    }

    // --- Biome registration ---

    public static void registerBiomes(LoadContext context) {
        if (OTG.getEngine().getPluginConfig().getDeveloperModeEnabled()) {
            OTG.getEngine().getCustomObjectManager().reloadCustomObjectFiles();
            OTG.getEngine().getDimensionPresetLoader().loadDimensionPresetsFromDisk();
        }

        useRegisteredFeatureLookups(getRegistry(context, Registries.PLACED_FEATURE), getRegistry(context, Registries.CARVER));

        SharedDimensionPresetBiomeLoader loader = (SharedDimensionPresetBiomeLoader) OTG.getEngine().getDimensionPresetLoader();
        WritableRegistry<Biome> biomeWritableRegistry = getRegistry(context, Registries.BIOME);
        if (biomeWritableRegistry == null) {
            OTGLog.error("Could not find biome registry");
            return;
        }
        loader.registerBiomes(biomeWritableRegistry);
    }

    /**
     * Overrides the bootstrap HolderGetters with lookups on the loaded registries. The bootstrap context
     * (BiomeDataMixin) creates holder references that never get bound because they belong to a transient
     * builder, not the materialized registry. Every registry of the batch has finished loading at this point,
     * so a lookup that only finds registered entries is complete: a Registry() id that names no placed
     * feature is then reported and skipped by BiomeFactory instead of leaving an unbound reference that
     * fails the registry freeze and aborts world loading.
     */
    static void useRegisteredFeatureLookups(@Nullable WritableRegistry<PlacedFeature> placedFeatures, @Nullable WritableRegistry<WorldCarver> carvers) {
        if (placedFeatures != null) {
            SharedDimensionPresetBiomeLoader.PLACED_FEATURE_HOLDER = registeredLookup(placedFeatures);
        }
        if (carvers != null) {
            SharedDimensionPresetBiomeLoader.CONFIGURED_CARVER_HOLDER = registeredLookup(carvers);
        }
    }

    // --- Noise generator settings ---

    private static final ResourceKey<MaterialRule> OVERWORLD_SURFACE_RULE =
            ResourceKey.create(Registries.MATERIAL_RULE, Identifier.withDefaultNamespace("overworld/surface"));
    private static final ResourceKey<MaterialRule> OVERWORLD_UNDERGROUND_RULE =
            ResourceKey.create(Registries.MATERIAL_RULE, Identifier.withDefaultNamespace("overworld/underground"));

    /**
     * The vanilla minecraft:overworld material rule (bedrock floor, surface above the
     * preliminary surface, deepslate underground) with OTG's ore veins in place of the
     * vanilla ones. This is the 26.3 counterpart of the 1.21.1 SurfaceRuleData.overworld()
     * plus the ore vein flag; OTG only uses it for the vanilla carvers' top material fix.
     */
    /**
     * Since 26.4 noise settings have no default block: like vanilla's overworld rule, the
     * sequence ends with a plain block rule, here the preset's DefaultStoneBlock.
     */
    private static Holder<MaterialRule> createMaterialRule(LoadContext context, List<MaterialRule> oreVeins, BlockState defaultStone) {
        HolderGetter<MaterialRule> rules = getRegistryOrThrow(context, Registries.MATERIAL_RULE).createRegistrationLookup();
        List<MaterialRule> sequence = new ArrayList<>();
        sequence.add(MaterialRules.getRule(rules, VanillaMaterialRules.BEDROCK_FLOOR));
        sequence.addAll(oreVeins);
        sequence.add(MaterialRules.ifTrue(MaterialRules.abovePreliminarySurface(), MaterialRules.getRule(rules, OVERWORLD_SURFACE_RULE)));
        sequence.add(MaterialRules.getRule(rules, OVERWORLD_UNDERGROUND_RULE));
        sequence.add(MaterialRules.state(defaultStone));
        return Holder.direct(MaterialRules.sequence(sequence));
    }

    public static void registerNoiseGenSettings(
            DimensionPreset preset,
            LoadContext context,
            Function<LocalMaterialData, BlockState> toBlockState) {
        DimensionPresetSettings presetSettings = preset.getConfig();
        DimensionSettings dimensionSettings = presetSettings.getDimensionSettings();
        BlockSettings blockSettings = presetSettings.getBlockSettings();
        ResourceSettings resourceSettings = presetSettings.getResourceSettings();
        NoiseCaveSettings caveSettings = presetSettings.getNoiseCaveSettings();
        boolean modernCaves = presetSettings.getCarverSettings().isUseModernCaves();
        boolean oreVeins = caveSettings.isVeinsEnabled() && !resourceSettings.isDisableOreGen();

        NoiseRouter router;
        Optional<Aquifer.Config> aquifers;
        List<MaterialRule> oreVeinRules;
        if (modernCaves) {
            WritableRegistry<NormalNoise> noiseRegistry = getRegistry(context, Registries.NOISE);
            if (noiseRegistry != null) {
                OTGNoiseParamRegistry.registerNoiseParameters(presetSettings, noiseRegistry);
            }
            HolderGetter<DensityFunction> densityGetter = getRegistryOrThrow(context, Registries.DENSITY_FUNCTION).createRegistrationLookup();
            HolderGetter<NormalNoise> noiseGetter = getRegistryOrThrow(context, Registries.NOISE).createRegistrationLookup();
            OTGNoiseRouterBuilder routerBuilder = new OTGNoiseRouterBuilder(densityGetter, noiseGetter);
            String presetName = preset.getRegistryName().toLowerCase(Locale.ROOT);
            router = routerBuilder.buildWithSettings(caveSettings, presetName, false, false);
            aquifers = routerBuilder.buildAquifers(caveSettings, presetName, false, false);
            oreVeinRules = oreVeins ? routerBuilder.buildOreVeinRules(caveSettings, presetName) : List.of();
        } else {
            router = getZeroNoiseRouter();
            aquifers = Optional.empty();
            oreVeinRules = List.of();
        }

        // spawnTarget is only read by NoiseBasedChunkGenerator; OTG finds spawn on its own
        NoiseGeneratorSettings ngs = new NoiseGeneratorSettings(
                new NoiseSettings(dimensionSettings.getMinY(), dimensionSettings.getHeight()),
                toBlockState.apply(blockSettings.getWaterBlock()),
                router,
                createMaterialRule(context, oreVeinRules, toBlockState.apply(blockSettings.getDefaultStoneBlock())),
                List.of(),
                63,
                false,
                aquifers,
                false,
                NoiseGeneratorSettings.DebugFunctions.EMPTY
        );

        WritableRegistry<NoiseGeneratorSettings> registry = getRegistry(context, Registries.NOISE_SETTINGS);
        if (registry == null) {
            throw new RuntimeException("Could not find noise settings registry");
        }
        ResourceKey<NoiseGeneratorSettings> key = ResourceKey.create(Registries.NOISE_SETTINGS, Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, preset.getRegistryName()));
        if (registry.containsKey(key)) {
            OTGLog.warn("Noise settings {} already registered; skipping duplicate", key.identifier());
            return;
        }
        registry.register(key, ngs, RegistrationInfo.BUILT_IN);
    }

    // --- Level stems ---

    public static Map<ResourceKey<LevelStem>, LevelStem> createLevelStems(
            DimensionPreset preset,
            LoadContext context,
            ChunkGeneratorFactory factory
    ) {
        var dimensionNames = preset.getDimensionNames();
        int counter = 0;

        Map<ResourceKey<LevelStem>, LevelStem> levelStems = new HashMap<>();
        HolderGetter<DimensionType> dimensionHolders = getRegistryOrThrow(context, Registries.DIMENSION_TYPE).createRegistrationLookup();
        HolderGetter<NoiseGeneratorSettings> noiseHolders = getRegistryOrThrow(context, Registries.NOISE_SETTINGS).createRegistrationLookup();

        for (String dim : dimensionNames) {
            ResourceKey<LevelStem> key;
            LevelStem levelStem;
            if (counter == 0) {
                key = LevelStem.OVERWORLD;
            } else if (counter == 1) {
                key = LevelStem.NETHER;
            } else if (counter == 2) {
                key = LevelStem.END;
            } else {
                key = ResourceKey.create(Registries.LEVEL_STEM, Identifier.parse(dim));
            }

            ChunkGenerator chunkGenerator;

            if (dim.startsWith(Constants.MOD_ID_SHORT)) {
                DimensionPreset dimPreset = null;
                for (DimensionPreset p : OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets()) {
                    if (dim.equals(Constants.MOD_ID_SHORT + ":" + p.getRegistryName())) {
                        dimPreset = p;
                        break;
                    }
                }
                if (dimPreset == null) {
                    OTGLog.error("Could not find preset for dimension {}", dim);
                    continue;
                }

                ResourceKey<DimensionType> dimensionKey = switch (dimPreset.getConfig().getDimensionSettings().getDimensionType()) {
                    case OTG -> ResourceKey.create(Registries.DIMENSION_TYPE, Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, dimPreset.getRegistryName()));
                    case OVERWORLD -> BuiltinDimensionTypes.OVERWORLD;
                    case NETHER -> BuiltinDimensionTypes.NETHER;
                    case END -> BuiltinDimensionTypes.END;
                };

                // Always use otg:<name> — registerNoiseGenSettings() registers ALL OTG presets under this key
                ResourceKey<NoiseGeneratorSettings> noiseKey = ResourceKey.create(
                    Registries.NOISE_SETTINGS,
                    Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, dimPreset.getRegistryName()));

                Holder.Reference<DimensionType> dimensionReference = dimensionHolders.getOrThrow(dimensionKey);
                Holder.Reference<NoiseGeneratorSettings> noiseReference = noiseHolders.getOrThrow(noiseKey);

                Registry<Biome> biomeRegistry = getRegistryOrThrow(context, Registries.BIOME);

                chunkGenerator = factory.create(preset.getFolderName(), noiseReference, biomeRegistry);
                levelStem = new LevelStem(
                        dimensionReference,
                        chunkGenerator
                );
            } else {
                ResourceKey<DimensionType> dimensionKey = ResourceKey.create(Registries.DIMENSION_TYPE, Identifier.parse(dim));
                WritableRegistry<DimensionType> dimensionTypeRegistry = getRegistryOrThrow(context, Registries.DIMENSION_TYPE);
                if (!dimensionTypeRegistry.containsKey(dimensionKey)) {
                    OTGLog.error("Could not find dimension reference for dimension {}", dimensionKey.identifier());
                    continue;
                }
                Holder.Reference<DimensionType> dimensionTypeHolder = dimensionHolders.getOrThrow(dimensionKey);

                if (dimensionKey == BuiltinDimensionTypes.OVERWORLD) {
                    Holder<MultiNoiseBiomeSourceParameterList> overworldBiomeSource = getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                            .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
                    Holder<NoiseGeneratorSettings> overworldNoise = noiseHolders.getOrThrow(NoiseGeneratorSettings.OVERWORLD);
                    chunkGenerator = new NoiseBasedChunkGenerator(
                            MultiNoiseBiomeSource.createFromPreset(overworldBiomeSource),
                            overworldNoise
                    );
                } else if (dimensionKey == BuiltinDimensionTypes.NETHER) {
                    Holder<MultiNoiseBiomeSourceParameterList> netherBiomeSource = getRegistryOrThrow(context, Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                            .createRegistrationLookup().getOrThrow(MultiNoiseBiomeSourceParameterLists.NETHER);
                    Holder<NoiseGeneratorSettings> netherNoise = noiseHolders.getOrThrow(NoiseGeneratorSettings.NETHER);
                    chunkGenerator = new NoiseBasedChunkGenerator(
                            MultiNoiseBiomeSource.createFromPreset(netherBiomeSource),
                            netherNoise
                    );
                } else if (dimensionKey == BuiltinDimensionTypes.END) {
                    var biomes = getRegistryOrThrow(context, Registries.BIOME).createRegistrationLookup();
                    Holder<NoiseGeneratorSettings> endNoise = noiseHolders.getOrThrow(NoiseGeneratorSettings.END);
                    chunkGenerator = new NoiseBasedChunkGenerator(
                            TheEndBiomeSource.create(biomes),
                            endNoise
                    );
                } else {
                    OTGLog.error("Non-OTG dimension {} not yet supported", dimensionKey.identifier());
                    continue;
                }

                levelStem = new LevelStem(
                        dimensionTypeHolder,
                        chunkGenerator
                );
            }
            levelStems.put(key, levelStem);
            counter++;
        }

        return levelStems;
    }

    // --- Main entry point (called from platform Mixin) ---

    /**
     * Registers OTG's biomes, dimension types, noise settings and world presets into the
     * registries of one {@code RegistryDataLoader.load} batch. Runs after every registry of
     * the batch finished loading (vanilla data and tags included) and before they freeze.
     * Only the world-registry batch carries noise settings and no level stems, so every
     * other batch (dimensions, reloadables, network sync) is skipped.
     *
     * @param loadTasks the batch's RegistryLoadTask list
     */
    public static void loadOTGPresets(
            List<?> loadTasks,
            ChunkGeneratorFactory chunkGeneratorFactory,
            Function<LocalMaterialData, BlockState> toBlockState
    ) {
        HolderGetter.Provider lookups = LOAD_CONTEXTS.remove(loadTasks);
        Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> registries = new HashMap<>();
        for (Object task : loadTasks) {
            WritableRegistry<?> registry = ((RegistryLoadTaskAccessor) task).otg$getRegistry();
            registries.put(registry.key(), registry);
        }

        if (registries.containsKey(Registries.LEVEL_STEM)) {
            return;
        }

        if (!registries.containsKey(Registries.NOISE_SETTINGS)) {
            return;
        }

        if (lookups == null) {
            throw new IllegalStateException("OTG: no decoding context recorded for the world registry load");
        }
        LoadContext context = new LoadContext(registries, lookups);

        OTGLog.info("Registering the following OTG presets: {}", OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets());

        registerBiomes(context);

        HashMap<DimensionPreset, ResourceKey<DimensionType>> dimensionTypes = registerDimensionTypes(context);

        for (DimensionPreset preset : dimensionTypes.keySet()) {
            registerNoiseGenSettings(preset, context, toBlockState);
        }

        WritableRegistry<WorldPreset> worldPresets = getRegistry(context, Registries.WORLD_PRESET);
        if (worldPresets == null) {
            OTGLog.error("Could not find world preset registry");
            return;
        }

        // Load WorldPreset YAMLs up-front and collect the otg:<id> keys they will claim, so the
        // per-DimensionPreset auto-registration below can defer to an explicit YAML of the same id
        // rather than both paths registering it (that collision is the duplicate-key crash).
        List<WorldPresetConfig> worldPresetConfigs = WorldPresetConfigLoader.loadAll(
            OTG.getEngine().getOTGRootFolder());
        Set<String> yamlClaimedIds = new HashSet<>();
        for (WorldPresetConfig config : worldPresetConfigs) {
            if (config.DisplayName != null && !config.DisplayName.isBlank()) {
                yamlClaimedIds.add(WorldPresetRegistrar.normalizeId(config.DisplayName));
            }
        }

        for (DimensionPreset preset : dimensionTypes.keySet()) {
            if (!preset.getConfig().getPresetInfo().isSelectableInWorldCreation()) {
                continue;
            }

            OTGLog.info("Registering world preset: {}", dimensionTypes.get(preset).identifier());

            Map<ResourceKey<LevelStem>, LevelStem> levelStems = createLevelStems(preset, context, chunkGeneratorFactory);

            registerWorldPresets(preset, worldPresets, levelStems, yamlClaimedIds);
        }

        // Register WorldPreset YAMLs as MC WorldPresets
        if (!worldPresetConfigs.isEmpty()) {
            Map<String, DimensionPreset> presetMap = new HashMap<>();
            for (DimensionPreset p : OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets()) {
                presetMap.put(p.getFolderName(), p);
            }
            WorldPresetRegistrar.register(worldPresetConfigs, presetMap, context, chunkGeneratorFactory);
        }
    }
}
