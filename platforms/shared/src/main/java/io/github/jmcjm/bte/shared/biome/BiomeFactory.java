package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.biome.BiomeVisualSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.gen.resource.RegistryResource;
import io.github.jmcjm.bte.shared.gen.LegacyFeatureIds;
import io.github.jmcjm.bte.util.Color;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.WeightedMobSpawnGroup;
import io.github.jmcjm.bte.util.logging.LogCategory;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import io.github.jmcjm.bte.shared.util.EntityTypeResolver;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.attribute.AmbientAdditionsSettings;
import net.minecraft.world.attribute.AmbientMoodSettings;
import net.minecraft.world.attribute.AmbientSounds;
import net.minecraft.world.attribute.BackgroundMusic;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.jspecify.annotations.Nullable;

import java.util.*;

import static io.github.jmcjm.bte.util.logging.LogCategory.CONFIGS;

/** Constructs MC Biome objects from BTE BiomeConfig. */
public final class BiomeFactory {

    private static final int MAX_LOGGED_BIOMES = 10;
    // OTG 1.12's threshold for disabling rain (BiomePropertiesCustom).
    private static final float DRY_WETNESS = 0.0001f;

    private final HolderGetter<PlacedFeature> featureHolder;
    private final HolderGetter<WorldCarver> carverHolder;
    // Vanilla biomes of the VanillaBiome setting are read from here. Null during bootstrap,
    // where no registry exists yet and no biome is created either.
    private final @Nullable Registry<Biome> biomeRegistry;
    // One factory is built per preset load, so this limits the WARN to once per id per preset load.
    private final Set<String> unknownFeatureIds = new HashSet<>();
    // Registry() features of every BTE-built biome, resolved once per preset load, in .bc order and
    // deduplicated. LinkedHashMap keeps the config order, which makes the cycle check below deterministic.
    private final Map<BiomeConfig, Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>>> resolvedFeatures =
            new LinkedHashMap<>();
    // Feature chains of the biomes of the dimension whose order BTE cannot change: template biomes keep
    // the vanilla Biome and its generation settings. Keyed by biome id, values are feature ids per step
    // (see featureId()).
    private final Map<String, Map<GenerationStep.Decoration, List<Object>>> fixedFeatures = new LinkedHashMap<>();
    // Inline (unregistered) placed features of fixed biomes. MC's FeatureSorter identifies features by
    // instance, so they are interned by identity.
    private final Map<PlacedFeature, InlineFeature> inlineFeatures = new IdentityHashMap<>();
    // The (biome, step) pairs whose .bc order contradicts the order of another biome and therefore use
    // the reference order of that step instead. Empty unless prepareFeatureOrder() found a cycle.
    private final Set<BiomeStep> fallbackFeatureOrder = new HashSet<>();
    // Per step, the rank of every feature in the order used by fallback steps: alphabetical, except
    // where the fixed biomes require another order.
    private final Map<GenerationStep.Decoration, Map<Object, Integer>> referenceOrder = new EnumMap<>(GenerationStep.Decoration.class);
    // Edges of cycles that cannot be resolved by re-sorting BTE biomes. Already reported as ERROR; left
    // out of later checks so that other, resolvable cycles are still handled.
    private final Set<FeatureEdge> unresolvableEdges = new HashSet<>();

    public BiomeFactory(
            HolderGetter<PlacedFeature> featureHolder,
            HolderGetter<WorldCarver> carverHolder,
            @Nullable Registry<Biome> biomeRegistry) {
        this.featureHolder = featureHolder;
        this.carverHolder = carverHolder;
        this.biomeRegistry = biomeRegistry;
    }

    /**
     * Decides, once per preset load, whether the .bc order of Registry() features can be kept.
     * <p>
     * MC's FeatureSorter throws "Feature order cycle found" when the intra-step feature chains of two
     * biomes of a dimension contradict each other. On a cycle, only the BTE biomes owning an edge that no
     * fixed biome requires switch that step to the reference order (alphabetical, except where the fixed
     * biomes require another order); if that does not help, every BTE biome of the step does. A cycle only
     * the fixed biomes could resolve is logged as an ERROR.
     *
     * @param fixedBiomes the other biomes of the dimension (template biomes), whose feature order BTE cannot change, by id
     */
    public void prepareFeatureOrder(Collection<BiomeConfig> biomeConfigs, Map<String, Biome> fixedBiomes) {
        for (BiomeConfig biomeConfig : biomeConfigs) {
            resolveFeatures(biomeConfig);
        }
        for (Map.Entry<String, Biome> fixedBiome : fixedBiomes.entrySet()) {
            fixedFeatures.put(fixedBiome.getKey(), featureChains(fixedBiome.getKey(), fixedBiome.getValue()));
        }
        buildReferenceOrders();

        FeatureGraph graph = buildFeatureGraph();
        List<FeatureNode> cycle = findFeatureCycle(graph.edges());
        while (cycle != null) {
            GenerationStep.Decoration step = cycle.get(0).step();
            // An edge that a fixed biome requires stays in the graph whatever BTE does with its own
            // biomes, so only the BTE owners of the other edges are candidates.
            Set<BiomeConfig> offenders = new LinkedHashSet<>();
            for (FeatureEdge edge : cycleEdges(cycle)) {
                Set<FeatureOwner> owners = graph.provenance().getOrDefault(edge, Set.of());
                if (owners.stream().anyMatch(FeatureOwner::isFixed)) {
                    continue;
                }
                for (FeatureOwner owner : owners) {
                    if (!fallbackFeatureOrder.contains(new BiomeStep(owner.bteBiome(), step))) {
                        offenders.add(owner.bteBiome());
                    }
                }
            }
            if (offenders.isEmpty() && !allEdgesFixed(cycle, graph)) {
                for (BiomeConfig biomeConfig : resolvedFeatures.keySet()) {
                    if (!resolveFeatures(biomeConfig).getOrDefault(step, List.of()).isEmpty()
                            && !fallbackFeatureOrder.contains(new BiomeStep(biomeConfig, step))) {
                        offenders.add(biomeConfig);
                    }
                }
                if (!offenders.isEmpty()) {
                    BTELog.warn(LogCategory.DECORATION,
                        "Could not resolve the Registry() feature order cycle {} in step {} by re-sorting the conflicting biomes, re-sorting this step of every OTG biome",
                        featureNames(cycle), step);
                }
            }
            if (offenders.isEmpty()) {
                BTELog.error(LogCategory.DECORATION,
                    "Feature order cycle in step {} through {} cannot be resolved by re-sorting OTG biomes; biomes involved: [{}]. "
                        + "Minecraft will refuse to generate this dimension (\"Feature order cycle found\"); remove one of these biomes from the preset or change its feature order",
                    step, featureNames(cycle), ownerNames(cycle, graph, null));
                unresolvableEdges.addAll(cycleEdges(cycle));
            } else {
                for (BiomeConfig offender : offenders) {
                    if (useReferenceOrder(offender, step, ownerNames(cycle, graph, offender))) {
                        // Check the graph again before changing the next biome, it may not need it anymore.
                        break;
                    }
                }
            }
            graph = buildFeatureGraph();
            cycle = findFeatureCycle(graph.edges());
        }
    }

    /**
     * Runs Minecraft's own feature order check over the final biomes of a dimension, exactly as the chunk
     * generator will, and logs an ERROR instead of letting world creation fail later. Biome modifiers
     * applied after registration (NeoForge) are not part of this check.
     *
     * @param dimensionBiomes every biome the dimension's biome source can return, by id
     */
    public static void checkFeatureOrder(String presetName, Map<String, Biome> dimensionBiomes) {
        record NamedBiome(String name, Biome biome) {
            @Override
            public String toString() {
                return name;
            }
        }
        List<NamedBiome> biomes = dimensionBiomes.entrySet().stream()
                .map(entry -> new NamedBiome(entry.getKey(), entry.getValue()))
                .toList();
        try {
            FeatureSorter.buildFeaturesPerStep(biomes, biome -> biome.biome().getGenerationSettings().features(), true);
        } catch (IllegalStateException e) {
            BTELog.error(LogCategory.DECORATION,
                "The biomes of preset {} fail Minecraft's feature order check: {}", presetName, e.getMessage());
        }
    }

    /** Switches one step of one biome to the reference order; returns whether that changed its order. */
    private boolean useReferenceOrder(BiomeConfig biomeConfig, GenerationStep.Decoration step, String conflictingBiomes) {
        List<ResourceKey<PlacedFeature>> before = orderedFeatures(biomeConfig, step);
        fallbackFeatureOrder.add(new BiomeStep(biomeConfig, step));
        List<ResourceKey<PlacedFeature>> after = orderedFeatures(biomeConfig, step);
        if (before.equals(after)) {
            return false;
        }
        BTELog.warn(LogCategory.DECORATION,
            "Registry() feature order of biome {} in step {} conflicts with the order of [{}] — vanilla requires one global order per step, so this step is re-sorted for this biome (alphabetical, except where a template biome requires another order)",
            biomeConfig.getIdentitySettings().getBiomeName(), step, conflictingBiomes);
        return true;
    }

    /** Resolves the Registry() resources of a biome into placed features per generation step, in .bc order. */
    private Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> resolveFeatures(BiomeConfig biomeConfig) {
        return resolvedFeatures.computeIfAbsent(biomeConfig, config -> {
            Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> featuresByStep = new EnumMap<>(GenerationStep.Decoration.class);
            for (ConfigFunction<BiomeSettings> res : config.getResourceQueue()) {
                if (res instanceof RegistryResource registryResource) {
                    GenerationStep.Decoration stage = GenerationStep.Decoration.valueOf(registryResource.getDecorationStage());
                    String featureKey = LegacyFeatureIds.resolve(registryResource.getFeatureKey());
                    Identifier featureId = Identifier.tryParse(featureKey);
                    Optional<Holder.Reference<PlacedFeature>> placedFeatureReference = featureId == null
                            ? Optional.empty()
                            : featureHolder.get(ResourceKey.create(Registries.PLACED_FEATURE, featureId));
                    if (
                            placedFeatureReference.isPresent()
                            && placedFeatureReference.get().isBound()
                            && placedFeatureReference.get().unwrapKey().isPresent()
                    ) {
                        List<ResourceKey<PlacedFeature>> stepFeatures = featuresByStep.computeIfAbsent(stage, k -> new ArrayList<>());
                        ResourceKey<PlacedFeature> feature = placedFeatureReference.get().unwrapKey().get();
                        // Deduplicate — duplicate features create self-referential ordering edges
                        // in MC's FeatureSorter, causing "Feature order cycle found" crashes.
                        if (!stepFeatures.contains(feature)) {
                            stepFeatures.add(feature);
                        } else {
                            BTELog.warn(LogCategory.DECORATION,
                                "Biome {} has duplicate Registry() features in step {} — duplicates removed",
                                config.getIdentitySettings().getBiomeName(), stage);
                        }
                    } else if (unknownFeatureIds.add(registryResource.getFeatureKey())) {
                        BTELog.warn(LogCategory.DECORATION,
                            "Registry() {} is not a known placed feature (first seen in biomeconfig {}), skipping it in this preset",
                            registryResource.getFeatureKey(), config.getIdentitySettings().getBiomeName());
                    }
                }
            }
            return featuresByStep;
        });
    }

    /** The features of one step in the order they have to be registered; fallback steps use the reference order. */
    private List<ResourceKey<PlacedFeature>> orderedFeatures(BiomeConfig biomeConfig, GenerationStep.Decoration step) {
        List<ResourceKey<PlacedFeature>> features = resolveFeatures(biomeConfig).getOrDefault(step, List.of());
        if (!fallbackFeatureOrder.contains(new BiomeStep(biomeConfig, step))) {
            return features;
        }
        Map<Object, Integer> ranks = referenceOrder.getOrDefault(step, Map.of());
        List<ResourceKey<PlacedFeature>> sorted = new ArrayList<>(features);
        sorted.sort(Comparator.<ResourceKey<PlacedFeature>>comparingInt(key -> ranks.getOrDefault(key, Integer.MAX_VALUE))
                .thenComparing(ResourceKey::identifier));
        return sorted;
    }

    /** The feature chains of a biome BTE does not build, per step, as MC's FeatureSorter sees them. */
    private Map<GenerationStep.Decoration, List<Object>> featureChains(String biomeName, Biome biome) {
        Map<GenerationStep.Decoration, List<Object>> chains = new EnumMap<>(GenerationStep.Decoration.class);
        GenerationStep.Decoration[] steps = GenerationStep.Decoration.values();
        List<HolderSet<PlacedFeature>> featuresPerStep = biome.getGenerationSettings().features();
        for (int i = 0; i < featuresPerStep.size() && i < steps.length; i++) {
            List<Object> chain = new ArrayList<>();
            for (Holder<PlacedFeature> feature : featuresPerStep.get(i)) {
                chain.add(featureId(biomeName, feature));
            }
            if (!chain.isEmpty()) {
                chains.put(steps[i], chain);
            }
        }
        return chains;
    }

    /** A registered feature is identified by its key, which is what BTE biomes reference; an inline one by instance. */
    private Object featureId(String biomeName, Holder<PlacedFeature> feature) {
        Optional<ResourceKey<PlacedFeature>> key = feature.unwrapKey();
        if (key.isPresent()) {
            return key.get();
        }
        return inlineFeatures.computeIfAbsent(feature.value(), placedFeature -> new InlineFeature(inlineFeatures.size(), biomeName));
    }

    /**
     * Builds the reference order of every step: a topological order of the fixed biomes' chains, ties
     * broken alphabetically. Without fixed biomes this is the plain alphabetical order. Features on a
     * cycle among the fixed biomes themselves are appended alphabetically.
     */
    private void buildReferenceOrders() {
        Comparator<Object> alphabetical = BiomeFactory::compareFeatureIds;
        for (GenerationStep.Decoration step : GenerationStep.Decoration.values()) {
            Set<Object> nodes = new LinkedHashSet<>();
            Map<Object, Set<Object>> successors = new HashMap<>();
            Map<Object, Integer> inDegree = new HashMap<>();
            for (Map<GenerationStep.Decoration, List<Object>> chains : fixedFeatures.values()) {
                List<Object> chain = chains.getOrDefault(step, List.of());
                nodes.addAll(chain);
                for (int i = 0; i + 1 < chain.size(); i++) {
                    if (successors.computeIfAbsent(chain.get(i), k -> new HashSet<>()).add(chain.get(i + 1))) {
                        inDegree.merge(chain.get(i + 1), 1, Integer::sum);
                    }
                }
            }
            for (Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> features : resolvedFeatures.values()) {
                nodes.addAll(features.getOrDefault(step, List.of()));
            }
            if (nodes.isEmpty()) {
                continue;
            }
            PriorityQueue<Object> ready = new PriorityQueue<>(alphabetical);
            for (Object node : nodes) {
                if (inDegree.getOrDefault(node, 0) == 0) {
                    ready.add(node);
                }
            }
            Map<Object, Integer> ranks = new HashMap<>();
            while (!ready.isEmpty()) {
                Object node = ready.poll();
                ranks.put(node, ranks.size());
                for (Object next : successors.getOrDefault(node, Set.of())) {
                    if (inDegree.merge(next, -1, Integer::sum) == 0) {
                        ready.add(next);
                    }
                }
            }
            List<Object> leftover = new ArrayList<>();
            for (Object node : nodes) {
                if (!ranks.containsKey(node)) {
                    leftover.add(node);
                }
            }
            leftover.sort(alphabetical);
            for (Object node : leftover) {
                ranks.put(node, ranks.size());
            }
            referenceOrder.put(step, ranks);
        }
    }

    /** Registered features alphabetically by id, inline ones after them. */
    private static int compareFeatureIds(Object a, Object b) {
        if (a instanceof ResourceKey<?> keyA && b instanceof ResourceKey<?> keyB) {
            return keyA.identifier().compareTo(keyB.identifier());
        }
        if (a instanceof ResourceKey<?>) {
            return -1;
        }
        if (b instanceof ResourceKey<?>) {
            return 1;
        }
        return Integer.compare(((InlineFeature) a).index(), ((InlineFeature) b).index());
    }

    private FeatureGraph buildFeatureGraph() {
        Map<FeatureNode, Set<FeatureNode>> edges = new LinkedHashMap<>();
        Map<FeatureEdge, Set<FeatureOwner>> provenance = new LinkedHashMap<>();
        for (Map.Entry<String, Map<GenerationStep.Decoration, List<Object>>> fixed : fixedFeatures.entrySet()) {
            FeatureOwner owner = new FeatureOwner(fixed.getKey(), null);
            for (Map.Entry<GenerationStep.Decoration, List<Object>> chain : fixed.getValue().entrySet()) {
                addChain(edges, provenance, owner, chain.getKey(), chain.getValue());
            }
        }
        for (BiomeConfig biomeConfig : resolvedFeatures.keySet()) {
            FeatureOwner owner = new FeatureOwner(biomeConfig.getIdentitySettings().getBiomeName(), biomeConfig);
            for (GenerationStep.Decoration step : resolveFeatures(biomeConfig).keySet()) {
                addChain(edges, provenance, owner, step, orderedFeatures(biomeConfig, step));
            }
        }
        return new FeatureGraph(edges, provenance);
    }

    private void addChain(
            Map<FeatureNode, Set<FeatureNode>> edges,
            Map<FeatureEdge, Set<FeatureOwner>> provenance,
            FeatureOwner owner,
            GenerationStep.Decoration step,
            List<?> features) {
        for (int i = 0; i + 1 < features.size(); i++) {
            FeatureNode from = new FeatureNode(step, features.get(i));
            FeatureNode to = new FeatureNode(step, features.get(i + 1));
            FeatureEdge edge = new FeatureEdge(from, to);
            if (unresolvableEdges.contains(edge)) {
                continue;
            }
            edges.computeIfAbsent(from, k -> new LinkedHashSet<>()).add(to);
            provenance.computeIfAbsent(edge, k -> new LinkedHashSet<>()).add(owner);
        }
    }

    private static List<FeatureEdge> cycleEdges(List<FeatureNode> cycle) {
        List<FeatureEdge> edges = new ArrayList<>();
        for (int i = 0; i + 1 < cycle.size(); i++) {
            edges.add(new FeatureEdge(cycle.get(i), cycle.get(i + 1)));
        }
        return edges;
    }

    private static boolean allEdgesFixed(List<FeatureNode> cycle, FeatureGraph graph) {
        for (FeatureEdge edge : cycleEdges(cycle)) {
            if (graph.provenance().getOrDefault(edge, Set.of()).stream().noneMatch(FeatureOwner::isFixed)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The biomes owning an edge of the cycle, without {@code exclude}, for logging: template biomes first
     * and marked, at most {@link #MAX_LOGGED_BIOMES} names.
     */
    private static String ownerNames(List<FeatureNode> cycle, FeatureGraph graph, @Nullable BiomeConfig exclude) {
        Set<String> names = new LinkedHashSet<>();
        for (boolean fixed : new boolean[] { true, false }) {
            for (FeatureEdge edge : cycleEdges(cycle)) {
                for (FeatureOwner owner : graph.provenance().getOrDefault(edge, Set.of())) {
                    if (owner.isFixed() == fixed && (fixed || owner.bteBiome() != exclude)) {
                        names.add(fixed ? owner.biomeName() + " (template)" : owner.biomeName());
                    }
                }
            }
        }
        List<String> logged = new ArrayList<>(names);
        if (logged.size() <= MAX_LOGGED_BIOMES) {
            return String.join(", ", logged);
        }
        return String.join(", ", logged.subList(0, MAX_LOGGED_BIOMES)) + " and " + (logged.size() - MAX_LOGGED_BIOMES) + " more";
    }

    private static List<String> featureNames(List<FeatureNode> cycle) {
        return cycle.stream().map(node -> node.feature() instanceof ResourceKey<?> key ? key.identifier().toString() : node.feature().toString()).toList();
    }

    private static List<FeatureNode> findFeatureCycle(Map<FeatureNode, Set<FeatureNode>> edges) {
        Set<FeatureNode> visited = new HashSet<>();
        List<FeatureNode> path = new ArrayList<>();
        Map<FeatureNode, Integer> pathIndex = new HashMap<>();
        for (FeatureNode start : edges.keySet()) {
            List<FeatureNode> cycle = findFeatureCycle(start, edges, visited, path, pathIndex);
            if (cycle != null) {
                return cycle;
            }
        }
        return null;
    }

    private static List<FeatureNode> findFeatureCycle(
            FeatureNode node,
            Map<FeatureNode, Set<FeatureNode>> edges,
            Set<FeatureNode> visited,
            List<FeatureNode> path,
            Map<FeatureNode, Integer> pathIndex) {
        Integer pathPosition = pathIndex.get(node);
        if (pathPosition != null) {
            List<FeatureNode> cycle = new ArrayList<>(path.subList(pathPosition, path.size()));
            cycle.add(node);
            return cycle;
        }
        if (!visited.add(node)) {
            return null;
        }
        pathIndex.put(node, path.size());
        path.add(node);
        for (FeatureNode next : edges.getOrDefault(node, Set.of())) {
            List<FeatureNode> cycle = findFeatureCycle(next, edges, visited, path, pathIndex);
            if (cycle != null) {
                return cycle;
            }
        }
        path.remove(path.size() - 1);
        pathIndex.remove(node);
        return null;
    }

    /**
     * A placed feature inside one generation step; MC's FeatureSorter treats these as separate nodes.
     * {@code feature} is the feature's ResourceKey, or an {@link InlineFeature} for an unregistered one.
     */
    private record FeatureNode(GenerationStep.Decoration step, Object feature) {}

    private record FeatureEdge(FeatureNode from, FeatureNode to) {}

    /** A biome contributing feature chains; {@code bteBiome} is null for a fixed (template) biome. */
    private record FeatureOwner(String biomeName, @Nullable BiomeConfig bteBiome) {
        boolean isFixed() {
            return bteBiome == null;
        }
    }

    private record BiomeStep(BiomeConfig biome, GenerationStep.Decoration step) {}

    private record FeatureGraph(Map<FeatureNode, Set<FeatureNode>> edges, Map<FeatureEdge, Set<FeatureOwner>> provenance) {}

    /** An unregistered placed feature of a fixed biome. Identity equality, like MC's FeatureSorter. */
    private static final class InlineFeature {
        private final int index;
        private final String biomeName;

        private InlineFeature(int index, String biomeName) {
            this.index = index;
            this.biomeName = biomeName;
        }

        int index() {
            return index;
        }

        @Override
        public String toString() {
            return "inline feature #" + index + " of " + biomeName;
        }
    }

    /**
     * Builds the biome. {@code vanillaBiome} is its counterpart from
     * {@link #resolveVanillaBiome}, or {@code null} when it has none or the counterpart was
     * rejected; then nothing is inherited.
     */
    public Biome createBTEBiome(DimensionPresetSettings presetConfig, BiomeConfig biomeConfig, @Nullable Biome vanillaBiome) {
        BiomeGenerationSettings.Builder generationSettings = new BiomeGenerationSettings.Builder(featureHolder, carverHolder);

        MobSpawnSettings.Builder mobSpawnSettings = createMobSpawnSettings(biomeConfig);

        // Registry() features keep the .bc order; prepareFeatureOrder() re-sorts only the steps that
        // would form a vanilla feature order cycle.
        Map<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> featuresByStep = resolveFeatures(biomeConfig);
        for (Map.Entry<GenerationStep.Decoration, List<ResourceKey<PlacedFeature>>> entry : featuresByStep.entrySet()) {
            for (ResourceKey<PlacedFeature> featureKey : orderedFeatures(biomeConfig, entry.getKey())) {
                generationSettings.addFeature(entry.getKey(), featureKey);
            }
        }

        float temperature = biomeConfig.getVisualSettings().getBiomeTemperature();
        float downfall = biomeConfig.getVisualSettings().getBiomeWetness();
        Biome.BiomeBuilder biomeBuilder = new Biome.BiomeBuilder();

        // Attribute precedence, bottom to top:
        //   1. the vanilla counterpart's attributes (VanillaBiome setting), mob spawns excluded;
        //   2. BTE's own attributes, written by getSpecialEffects() and the calls below. With a
        //      counterpart each of them is only written when the .bc configures it, so vanilla
        //      values survive where BTE is silent; BTE's legacy defaults are only used for
        //      attributes the counterpart does not set, or when there is no counterpart.
        // Climate works the same way: precipitation and the temperature modifier come from
        // vanilla, temperature and downfall always come from the .bc file. Without a counterpart a
        // biome with BiomeWetness 0 is dry, as in OTG 1.12 and 1.16.
        if (vanillaBiome != null) {
            VanillaBiomeInheritance.copyAttributes(biomeBuilder, vanillaBiome);
            VanillaBiomeInheritance.applyClimate(biomeBuilder, vanillaBiome);
        } else {
            biomeBuilder.hasPrecipitation(downfall > DRY_WETNESS);
            // Set per biome so a dimension-level value cannot override 1.21.1's fixed default of 0.1.
            biomeBuilder.setAttribute(EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY, MobSpawnSettings.DEFAULT_CREATURE_WORLD_GEN_SPAWN_PROBABILITY);
        }

        BiomeSpecialEffects.Builder specialEffects = getSpecialEffects(presetConfig, biomeConfig, biomeBuilder, vanillaBiome);

        return biomeBuilder
                .generationSettings(generationSettings.build())
                .mobSpawnSettings(mobSpawnSettings.build())
                .specialEffects(specialEffects.build())
                .downfall(downfall)
                .temperature(temperature)
                .build();
    }

    /**
     * The vanilla counterpart named by the biome's VanillaBiome setting, or {@code null} when the
     * setting is empty, the id cannot be resolved or the counterpart belongs to another
     * dimension than the preset. Call it once per biome, so an unusable id is reported once per
     * biome (see {@link VanillaBiomeInheritance#resolve}).
     */
    public @Nullable Biome resolveVanillaBiome(DimensionPresetSettings presetConfig, BiomeConfig biomeConfig) {
        return VanillaBiomeInheritance.resolve(
                biomeRegistry,
                presetConfig,
                biomeConfig.getIdentitySettings().getVanillaBiome(),
                biomeConfig.getIdentitySettings().getBiomeName());
    }

    /**
     * FogDensity as the client of OTG 1.12 and 1.16 drew it: the fog ends at 520 blocks for a density of 0 and
     * closes in as the density rises, and it starts at 75% of that distance, or 10% for a density of 1.
     * The sky and the clouds used the same fog. 0 keeps the fog distances of the dimension.
     */
    private static void setFogDistance(Biome.BiomeBuilder biomeBuilder, float density) {
        if (density <= 0) {
            return;
        }
        float end = Math.max(1, 520 * (1 - density));
        biomeBuilder.setAttribute(EnvironmentAttributes.FOG_START_DISTANCE, end * (0.1f * density + 0.75f * (1 - density)));
        biomeBuilder.setAttribute(EnvironmentAttributes.FOG_END_DISTANCE, end);
        biomeBuilder.setAttribute(EnvironmentAttributes.SKY_FOG_END_DISTANCE, end);
        biomeBuilder.setAttribute(EnvironmentAttributes.CLOUD_FOG_END_DISTANCE, end);
    }

    /** Without a ParticleType the particles of the vanilla counterpart stay. */
    private static void setAmbientParticle(Biome.BiomeBuilder biomeBuilder, BiomeVisualSettings settings, String biomeName) {
        String name = settings.getParticleType();
        if (name == null || name.isBlank()) {
            return;
        }
        Identifier id = Identifier.tryParse(name.trim().toLowerCase(Locale.ROOT));
        ParticleType<?> type = id == null ? null : BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null);
        // Particles with options, such as minecraft:dust, need more than a name.
        if (type instanceof ParticleOptions particle) {
            biomeBuilder.setAttribute(EnvironmentAttributes.AMBIENT_PARTICLES, AmbientParticle.of(particle, settings.getParticleProbability()));
        } else {
            BTELog.warn("Biome {}: ParticleType {} is not a particle that can be used by name, ignoring it", biomeName, name);
        }
    }

    /**
     * Whether the .bc configures a colour. BTE writes every setting into the file, so the
     * default value is what marks a colour as not configured (the same convention as
     * {@code ConfigSection#getAlteredSettings}).
     */
    private static boolean isConfigured(Color value, Setting<Color> setting) {
        return !Objects.equals(value, setting.getDefaultValue());
    }

    /**
     * Builds the biome's special effects and sets the visual and audio environment attributes on the biome builder.
     * Since 26.1, fog, water fog and sky colors, ambient sounds and music are environment attributes;
     * only water, foliage and grass colors stay in {@link BiomeSpecialEffects}.
     */
    private static BiomeSpecialEffects.Builder getSpecialEffects(
            DimensionPresetSettings presetConfig,
            BiomeSettings biomeConfig,
            Biome.BiomeBuilder biomeBuilder,
            @Nullable Biome vanillaBiome) {
        BiomeVisualSettings biomeVisualSettings = biomeConfig.getVisualSettings();
        float safeTemperature = biomeConfig.getVisualSettings().getBiomeTemperature();
        if (safeTemperature >= 0.1 && safeTemperature <= 0.2) {
            safeTemperature = safeTemperature >= 1.5 ? 0.2f : 0.1f;
        }

        // Fog: the biome's FogColor when configured, otherwise the dimension's WorldFog. WorldFog
        // always has a value (0xC0D8FF by default) and applies to every biome without its own
        // FogColor, as it did before VanillaBiome existed, so it also wins over the vanilla
        // counterpart's fog colour.
        int fogColor = (isConfigured(biomeVisualSettings.getFogColor(), BiomeVisualSettings.FOG_COLOR)
                ? biomeVisualSettings.getFogColor()
                : presetConfig.getVisualSettings().getFogColor()
        ).intValue();
        biomeBuilder.setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(fogColor));
        // Water fog and sky: the configured .bc value, otherwise the counterpart's value (copied
        // before this method runs), otherwise BTE's legacy default.
        if (isConfigured(biomeVisualSettings.getWaterFogColor(), BiomeVisualSettings.WATER_FOG_COLOR)) {
            biomeBuilder.setAttribute(EnvironmentAttributes.WATER_FOG_COLOR, ARGB.vector3fFromRGB24(biomeVisualSettings.getWaterFogColor().intValue()));
        } else if (vanillaBiome == null || !VanillaBiomeInheritance.hasAttribute(vanillaBiome, EnvironmentAttributes.WATER_FOG_COLOR)) {
            biomeBuilder.setAttribute(EnvironmentAttributes.WATER_FOG_COLOR, ARGB.vector3fFromRGB24(329011));
        }
        if (isConfigured(biomeVisualSettings.getSkyColor(), BiomeVisualSettings.SKY_COLOR)) {
            biomeBuilder.setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(biomeVisualSettings.getSkyColor().intValue()));
        } else if (vanillaBiome == null || !VanillaBiomeInheritance.hasAttribute(vanillaBiome, EnvironmentAttributes.SKY_COLOR)) {
            biomeBuilder.setAttribute(EnvironmentAttributes.SKY_COLOR, ARGB.vector3fFromRGB24(getSkyColorForTemp(safeTemperature)));
        }

        setFogDistance(biomeBuilder, biomeVisualSettings.getFogDensity());
        setAmbientParticle(biomeBuilder, biomeVisualSettings, biomeConfig.getIdentitySettings().getBiomeName());

        BiomeSpecialEffects.Builder specialEffects =
                new BiomeSpecialEffects.Builder()
                        .waterColor(
                                !Objects.equals(biomeVisualSettings.getWaterColor(), BiomeVisualSettings.WATER_COLOR.getDefaultValue())
                                        ? biomeVisualSettings.getWaterColor().intValue()
                                        : 4159204
                        );

        setAmbientSounds(biomeBuilder, biomeVisualSettings, vanillaBiome);
        setBackgroundMusic(biomeBuilder, biomeVisualSettings, vanillaBiome);

        if (biomeVisualSettings.getFoliageColor().intValue() != 0xffffff) {
            specialEffects.foliageColorOverride(biomeVisualSettings.getFoliageColor().intValue());
        }

        // BTE has no dry foliage setting; leaf litter keeps the vanilla biome's colour
        // (dark forests, swamps) instead of falling back to the temperature based default.
        if (vanillaBiome != null) {
            vanillaBiome.getSpecialEffects().dryFoliageColorOverride().ifPresent(specialEffects::dryFoliageColorOverride);
        }

        if (biomeVisualSettings.getGrassColor().intValue() != 0xffffff) {
            specialEffects.grassColorOverride(biomeVisualSettings.getGrassColor().intValue());
        }

        switch (biomeVisualSettings.getGrassColorModifier()) {
            case Swamp:
                specialEffects.grassColorModifier(BiomeSpecialEffects.GrassColorModifier.SWAMP);
                break;
            case DarkForest:
                specialEffects.grassColorModifier(BiomeSpecialEffects.GrassColorModifier.DARK_FOREST);
                break;
            default:
                break;
        }

        return specialEffects;
    }

    /** Sound and music value that disables the part even where it would be inherited. */
    private static final String DISABLED_AUDIO = "none";

    private static boolean isDisabledAudio(String value) {
        return DISABLED_AUDIO.equalsIgnoreCase(value.trim());
    }

    /** Sound event of a sound or music setting; empty for an empty value and for {@code none}. */
    private static Optional<Holder.Reference<SoundEvent>> soundEvent(String value) {
        if (value.isBlank() || isDisabledAudio(value)) {
            return Optional.empty();
        }
        return getFromRegistry(BuiltInRegistries.SOUND_EVENT, Registries.SOUND_EVENT, value.trim());
    }

    /**
     * Sets the biome's ambient sounds (loop, mood, additions). Without a counterpart, an empty value and
     * {@code none} disable the part and the attribute is always set, as in 1.21.1. With a counterpart, a
     * configured sound wins, {@code none} disables the part and an empty value inherits the counterpart's
     * part; if every part is empty nothing is set, so the biome gets exactly what the vanilla biome gets.
     */
    private static void setAmbientSounds(Biome.BiomeBuilder biomeBuilder, BiomeVisualSettings settings, @Nullable Biome vanillaBiome) {
        Optional<Holder<SoundEvent>> loop = soundEvent(settings.getAmbientSound()).map(sound -> sound);
        Optional<AmbientMoodSettings> mood = soundEvent(settings.getMoodSound()).map(sound -> new AmbientMoodSettings(
                sound,
                settings.getMoodSoundDelay(),
                settings.getMoodSearchRange(),
                settings.getMoodOffset()
        ));
        List<AmbientAdditionsSettings> additions = soundEvent(settings.getAdditionsSound())
                .map(sound -> List.of(new AmbientAdditionsSettings(sound, settings.getAdditionsTickChance())))
                .orElse(List.of());
        if (vanillaBiome != null) {
            boolean inheritLoop = settings.getAmbientSound().isBlank();
            boolean inheritMood = settings.getMoodSound().isBlank();
            boolean inheritAdditions = settings.getAdditionsSound().isBlank();
            if (inheritLoop && inheritMood && inheritAdditions) {
                return;
            }
            AmbientSounds inherited = VanillaBiomeInheritance.attributeValue(vanillaBiome, EnvironmentAttributes.AMBIENT_SOUNDS, AmbientSounds.EMPTY);
            if (inheritLoop) {
                loop = inherited.loop();
            }
            if (inheritMood) {
                mood = inherited.mood();
            }
            if (inheritAdditions) {
                additions = inherited.additions();
            }
        }
        biomeBuilder.setAttribute(EnvironmentAttributes.AMBIENT_SOUNDS, new AmbientSounds(loop, mood, additions));
    }

    /**
     * Sets the biome's background music. A configured Music replaces only the default track; the creative
     * and underwater tracks stay the counterpart's, and without one the creative track is kept as in 1.21.1.
     * An empty Music sets nothing, so the counterpart's or the dimension's music applies; {@code none}
     * silences the biome only when it has a counterpart.
     */
    private static void setBackgroundMusic(Biome.BiomeBuilder biomeBuilder, BiomeVisualSettings settings, @Nullable Biome vanillaBiome) {
        if (vanillaBiome != null && isDisabledAudio(settings.getMusic())) {
            biomeBuilder.setAttribute(EnvironmentAttributes.BACKGROUND_MUSIC, BackgroundMusic.EMPTY);
            return;
        }
        Optional<Holder.Reference<SoundEvent>> backgroundMusic = soundEvent(settings.getMusic());
        if (backgroundMusic.isEmpty()) {
            return;
        }
        Music music = new Music(
                backgroundMusic.get(),
                settings.getMusicMinDelay(),
                settings.getMusicMaxDelay(),
                settings.isReplaceCurrentMusic()
        );
        BackgroundMusic base = vanillaBiome != null && VanillaBiomeInheritance.hasAttribute(vanillaBiome, EnvironmentAttributes.BACKGROUND_MUSIC)
                ? VanillaBiomeInheritance.attributeValue(vanillaBiome, EnvironmentAttributes.BACKGROUND_MUSIC, BackgroundMusic.EMPTY)
                : new BackgroundMusic(Optional.empty(), Optional.of(Musics.CREATIVE), Optional.empty());
        biomeBuilder.setAttribute(EnvironmentAttributes.BACKGROUND_MUSIC,
                new BackgroundMusic(Optional.of(music), base.creativeMusic(), base.underwaterMusic()));
    }

    private static <T> Optional<Holder.Reference<T>> getFromRegistry(Registry<T> registry, ResourceKey<Registry<T>> registryResourceKey, String locationString) {
        try {
            return registry.get(ResourceKey.create(registryResourceKey, Identifier.parse(locationString)));
        } catch (Exception e) {
            BTELog.error(CONFIGS, "Could not find registry entry for '" + locationString + "'");
            return Optional.empty();
        }
    }

    private static MobSpawnSettings.Builder createMobSpawnSettings(BiomeConfig biomeConfig) {
        io.github.jmcjm.bte.config.settings.biome.MobSettings mobSettings = biomeConfig.getMergedMobSettings();
        String biomeName = biomeConfig.getIdentitySettings().getBiomeName();
        MobSpawnSettings.Builder mobSpawnInfoBuilder = new MobSpawnSettings.Builder();
        // 1.21.1 MobSpawnSettings always defined every category. In 26.3 an undefined category falls
        // through to the dimension's spawns, so define them all to keep the biome's list authoritative.
        for (MobCategory category : MobCategory.values()) {
            mobSpawnInfoBuilder.noSpawns(category);
        }

        addMobGroup(MobCategory.MONSTER, mobSpawnInfoBuilder, mobSettings.getMonsters(), biomeName);
        addMobGroup(MobCategory.CREATURE, mobSpawnInfoBuilder, mobSettings.getCreatures(), biomeName);
        addMobGroup(MobCategory.WATER_CREATURE, mobSpawnInfoBuilder, mobSettings.getWaterCreatures(), biomeName);
        addMobGroup(MobCategory.AMBIENT, mobSpawnInfoBuilder, mobSettings.getAmbientCreatures(), biomeName);
        addMobGroup(MobCategory.AXOLOTLS, mobSpawnInfoBuilder, mobSettings.getAxolotls(), biomeName);
        addMobGroup(MobCategory.UNDERGROUND_WATER_CREATURE, mobSpawnInfoBuilder, mobSettings.getUndergroundWaterCreatures(), biomeName);
        addMobGroup(MobCategory.WATER_AMBIENT, mobSpawnInfoBuilder, mobSettings.getWaterAmbientCreatures(), biomeName);
        addMobGroup(MobCategory.MISC, mobSpawnInfoBuilder, mobSettings.getMiscCreatures(), biomeName);
        return mobSpawnInfoBuilder;
    }

    private static void addMobGroup(MobCategory entityClassification, MobSpawnSettings.Builder mobSpawnInfoBuilder, List<WeightedMobSpawnGroup> mobSpawnGroupList, String biomeName) {
        for (WeightedMobSpawnGroup mobSpawnGroup : mobSpawnGroupList) {
            Optional<EntityType<?>> entityType = EntityTypeResolver.resolve(mobSpawnGroup.getMob());
            if (entityType.isPresent()) {
                IntProvider count = mobSpawnGroup.getMin() == mobSpawnGroup.getMax()
                        ? ConstantInt.of(mobSpawnGroup.getMin())
                        : UniformInt.of(mobSpawnGroup.getMin(), mobSpawnGroup.getMax());
                // The category-explicit overload is deprecated, but BTE files spawns under the .bc category,
                // not the entity's own category, exactly like the 1.21.1 addSpawn(category, SpawnerData).
                mobSpawnInfoBuilder.addSpawn(entityType.get(), entityClassification, mobSpawnGroup.getWeight(), count);
            } else {
                BTELog.error(LogCategory.MOBS,
                    "Could not find entity for mob: {} in BiomeConfig {}", mobSpawnGroup.getMob(), biomeName);
            }
        }
    }

    private static int getSkyColorForTemp(float temp) {
        float skyColor = temp / 3.0F;
        skyColor = Math.clamp(skyColor, -1.0F, 1.0F);
        return Mth.hsvToRgb(0.62222224F - skyColor * 0.05F, 0.5F + skyColor * 0.1F, 1.0F);
    }
}
