package io.github.jmcjm.bte.client.preview.biome;

import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.preview.world.PreviewWorld;
import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.biome.BiomeTemplate;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObjectCollection;
import io.github.jmcjm.bte.customobject.CustomObjectCollection.ObjectOrigin;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.gen.resource.RegistryResource;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.biome.SharedBiomePlatformAdapter;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.gen.LegacyFeatureIds;
import io.github.jmcjm.bte.shared.registry.BTERegistryHelper;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.lang.ref.SoftReference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * Generates a piece of the world around one biome of a preset, with the values the biome has in the editor. The preset
 * gets a copy with that biome in it, and the generator of real worlds does the rest.
 */
public final class BiomePreview {
    /** How deep the piece is cut below its low ground. */
    private static final int DEPTH = 16;

    /** A rare biome of a large preset can be so far away that the search would take a minute. */
    private static final long SEARCH_MILLIS = 3000;

    private static final AtomicInteger GUESTS = new AtomicInteger();

    /** The layers of the last preview, for their decoded picture. */
    private static volatile SoftReference<BiomeLayerData> lastLayers = new SoftReference<>(null);

    private final RegistryAccess registries;
    private final DimensionPreset preset;
    private final SharedDimensionPresetBiomeLoader.PresetBiomes presetBiomes;
    private final Registry<Biome> biomes;
    private final PalettedContainerFactory containers;
    private final Holder<NoiseGeneratorSettings> noiseSettings;
    private final DimensionType dimensionType;
    private final IntPredicate isPreviewed;
    private final int previewedId;
    private final boolean underground;
    private final BiomeSettings edited;

    /**
     * @param size      blocks per side, a multiple of 16
     * @param decorated with the trees, plants and objects of the resource queue
     */
    public record Request(long seed, int size, boolean decorated) {}

    /**
     * @param place           where in a world with this seed the piece is, or null when the biome is shown without
     *                        its surroundings
     * @param caveBiome       whether it is a cave biome, which is shown as if it lay on the surface
     * @param missingFeatures ids of features that a world has but a preview could not place
     * @param notFound        objects and features the biome names that do not exist
     */
    public record Result(PreviewWorld world, Vector3f center, float radius, @Nullable ChunkPos place, boolean caveBiome,
                         Set<String> missingFeatures, Set<String> notFound) {}

    /**
     * @param loaded     the preset with the biome as it is on disk
     * @param biomeLines the lines of the biome file as the editor would save it
     */
    public BiomePreview(RegistryAccess registries, DimensionPreset loaded, String biomeName, Path biomeFile, List<String> biomeLines) {
        this.registries = registries;
        // Loading writes into the configs, and the loaded preset has to stay as it is on disk.
        DimensionPresetConfig config = loaded.getConfig().clone();
        try (BlockFallbacks.Scope ignored = BlockFallbacks.load(loaded.getFolder()).enter()) {
            this.edited = readEdited(biomeName, biomeFile, biomeLines, config);
        }
        this.preset = withBiome(loaded, config, this.edited);
        this.underground = this.edited.getUndergroundSettings() != null && this.edited.getUndergroundSettings().isUndergroundBiome();

        Registry<Biome> all = registries.lookupOrThrow(Registries.BIOME);
        MappedRegistry<Biome> registry = biomesOfOthers(all, this.preset);
        this.presetBiomes = SharedDimensionPresetBiomeLoader.buildBiomes(this.preset, registry,
                registries.lookupOrThrow(Registries.PLACED_FEATURE), registries.lookupOrThrow(Registries.CARVER),
                new SharedBiomePlatformAdapter() {
                    // A registry has no tags before it is frozen.
                    @Override
                    public boolean biomeHasTag(Registry<Biome> unfrozen, ResourceKey<Biome> key, String tag) {
                        return super.biomeHasTag(all, key, tag);
                    }
                });
        this.biomes = registry.freeze();
        this.containers = PalettedContainerFactory.create(this.biomes);

        IBiome[] byId = this.presetBiomes.registered().globalIdMapping();
        this.isPreviewed = id -> byId[id] != null && byId[id].getBiomeSettings() == this.edited;
        this.previewedId = IntStream.range(0, byId.length).filter(this.isPreviewed).findFirst()
                .orElseThrow(() -> new IllegalStateException("No biome of the game uses the template " + biomeName));

        ResourceKey<NoiseGeneratorSettings> noiseKey = ResourceKey.create(Registries.NOISE_SETTINGS,
                Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, this.preset.getRegistryName()));
        this.noiseSettings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).get(noiseKey)
                .orElseThrow(() -> new IllegalStateException("The open world does not know this preset, close it first"));
        this.dimensionType = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getValueOrThrow(BTERegistryHelper.dimensionTypeKey(this.preset));
    }

    private static BiomeSettings readEdited(String name, Path file, List<String> lines, DimensionPresetConfig config) {
        BiomeSettings edited;
        try {
            edited = BiomeConfigLoader.readBiomeConfig(name, file, lines, config);
        } catch (NullPointerException e) {
            throw new IllegalArgumentException("a block of the biome is empty, or another value is missing", e);
        }
        if (edited.getSurfaceSettings().getStoneBlock() == null) {
            throw new IllegalArgumentException("StoneBlock is empty");
        }
        return edited;
    }

    private static DimensionPreset withBiome(DimensionPreset loaded, DimensionPresetConfig config, BiomeSettings edited) {
        String name = edited.getIdentitySettings().getBiomeName();
        List<BiomeConfig> configs = loaded.getBiomeConfigList();
        List<BiomeTemplate> templates = loaded.getBiomeTemplateList();
        configs.replaceAll(biome -> (BiomeConfig) biome.clone());
        templates.replaceAll(biome -> (BiomeTemplate) biome.clone());
        // The position decides the id of a biome, and with it the layout of the world.
        if (edited instanceof BiomeTemplate template) {
            templates.replaceAll(other -> other.getIdentitySettings().getBiomeName().equals(name) ? template : other);
        } else {
            configs.replaceAll(other -> other.getIdentitySettings().getBiomeName().equals(name) ? (BiomeConfig) edited : other);
        }
        return new DimensionPreset(loaded.getFolder(), config, configs, templates);
    }

    private static MappedRegistry<Biome> biomesOfOthers(Registry<Biome> all, DimensionPreset preset) {
        String own = Identifier.parse(new BTEBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(), "any").toResourceLocationString()).getNamespace();
        MappedRegistry<Biome> others = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        all.listElements().filter(biome -> !biome.key().identifier().getNamespace().equals(own))
                .forEach(biome -> others.register(biome.key(), biome.value(), RegistrationInfo.BUILT_IN));
        Map<TagKey<Biome>, List<Holder<Biome>>> tags = new HashMap<>();
        all.getTags().forEach(tag -> tags.put(tag.key(), tag.stream().map(Holder::unwrapKey).flatMap(Optional::stream)
                .map(others::get).flatMap(Optional::stream).<Holder<Biome>>map(biome -> biome).toList()));
        others.bindTags(tags);
        return others;
    }

    /**
     * Any thread but the render thread.
     *
     * @param progress what is being done, for the player
     */
    public Result generate(Request request, Consumer<String> progress, BooleanSupplier cancelled) {
        LocalDimensionPresetLoader presets = BTE.getEngine().getDimensionPresetLoader();
        String guest = "preview " + GUESTS.incrementAndGet();
        if (!PresetReloader.isWorldOpen()) {
            refreshObjects();
        }
        BiomeLayerData layers = this.presetBiomes.generationData();
        BiomeLayerData earlier = lastLayers.get();
        if (earlier != null) {
            layers.reuseImage(earlier);
        }
        presets.addGuest(guest, this.preset, this.presetBiomes.registered().globalIdMapping(), layers);
        long start = Util.getMillis();
        try {
            progress.accept("Looking for the biome...");
            PreviewLevel level = start(guest, -1, request.seed());
            // Cave biomes are not in the layout of the surface.
            ILayerSampler layout = ((PreviewBiomeProvider) level.generator().getBiomeSource()).getSampler();
            // The first sample reads the image of a preset that has one, which is not part of the search.
            layout.sample(0, 0);
            lastLayers = new SoftReference<>(layers);
            long searchEnd = Util.getMillis() + SEARCH_MILLIS;
            ChunkPos place = this.underground ? null : BiomeFinder.find(layout, this.isPreviewed, request.size() / 16,
                    () -> cancelled.getAsBoolean() || Util.getMillis() > searchEnd);
            long found = Util.getMillis();
            if (place == null) {
                level = start(guest, this.previewedId, request.seed());
            }
            Result result = generate(level, request, place, progress, cancelled);
            BTELog.info("Generated a preview of {} blocks in {} ms, {} of them to find the biome", request.size(),
                    Util.getMillis() - start, found - start);
            return result;
        } finally {
            presets.removeGuest(guest);
        }
    }

    /** Shows objects as they are on disk now; the resources of a biome keep those they have used. */
    private void refreshObjects() {
        BTE.getEngine().getCustomObjectManager().reloadChangedFiles();
        for (BiomeConfig biome : this.preset.getBiomeConfigList()) {
            for (ConfigFunction<BiomeSettings> resource : biome.getResourceQueue()) {
                if (resource instanceof IObjectNamingResource objects) {
                    objects.forgetObjects();
                }
            }
        }
    }

    private Set<String> notFound() {
        Set<String> names = new TreeSet<>();
        CustomObjectCollection objects = BTE.getEngine().getCustomObjectManager().getGlobalObjects();
        Registry<PlacedFeature> features = this.registries.lookupOrThrow(Registries.PLACED_FEATURE);
        for (ConfigFunction<BiomeSettings> resource : this.edited.getResourceQueue()) {
            if (resource instanceof IObjectNamingResource naming) {
                naming.getNamedObjects().stream().map(IObjectNamingResource.NamedObject::name)
                        .filter(name -> objects.locate(name, this.preset.getFolderName(), BTE.getEngine().getBTERootFolder()).origin() == ObjectOrigin.MISSING)
                        .forEach(names::add);
            } else if (resource instanceof RegistryResource registry) {
                Identifier id = Identifier.tryParse(LegacyFeatureIds.resolve(registry.getFeatureKey()));
                if (id == null || !features.containsKey(id)) {
                    names.add(registry.getFeatureKey());
                }
            }
        }
        return names;
    }

    private PreviewLevel start(String guest, int onlyBiomeId, long seed) {
        PreviewChunkGenerator generator = new PreviewChunkGenerator(new PreviewBiomeProvider(guest, onlyBiomeId), this.noiseSettings, this.biomes, seed);
        // As the game does for a generator that is not its own.
        RandomState randomState = RandomState.createForGenerator(this.registries.lookupOrThrow(Registries.NOISE), seed, generator,
                LevelHeightAccessor.create(generator.getMinY(), generator.getGenDepth()));
        generator.start(seed, randomState);
        return new PreviewLevel(generator, randomState, this.registries, this.containers, this.dimensionType, seed);
    }

    private Result generate(PreviewLevel level, Request request, @Nullable ChunkPos place, Consumer<String> progress, BooleanSupplier cancelled) {
        int chunks = request.size() / 16;
        ChunkPos first = place != null ? place : ChunkPos.ZERO;
        // Trees and objects reach one chunk far, and a chunk is decorated with the terrain around it.
        int decoratedMargin = request.decorated() ? 1 : 0;
        int margin = decoratedMargin * 2;

        progress.accept("Generating terrain...");
        List<CompletableFuture<ChunkAccess>> terrain = new ArrayList<>();
        for (int x = -margin; x < chunks + margin; x++) {
            for (int z = -margin; z < chunks + margin; z++) {
                terrain.add(level.buildTerrain(new ChunkPos(first.x() + x, first.z() + z)));
            }
        }
        for (CompletableFuture<ChunkAccess> chunk : terrain) {
            chunk.join();
            checkCancelled(cancelled);
        }
        if (request.decorated()) {
            int side = chunks + 2 * decoratedMargin;
            for (int i = 0; i < side * side; i++) {
                checkCancelled(cancelled);
                if (i % side == 0) {
                    progress.accept("Placing trees and objects... " + 100 * i / (side * side) + "%");
                }
                level.decorate(new ChunkPos(first.x() + i / side - decoratedMargin, first.z() + i % side - decoratedMargin));
            }
        }

        int[] ground = new int[request.size() * request.size()];
        int highest = Integer.MIN_VALUE;
        long sum = 0;
        for (int x = 0; x < request.size(); x++) {
            for (int z = 0; z < request.size(); z++) {
                int blockX = first.getMinBlockX() + x;
                int blockZ = first.getMinBlockZ() + z;
                ground[x * request.size() + z] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, blockX, blockZ);
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, blockX, blockZ);
                highest = Math.max(highest, surface);
                sum += surface;
            }
        }
        // A few columns over a cave or a ravine do not count.
        Arrays.sort(ground);
        int low = ground[ground.length / 20];
        int floorY = Math.max(level.getMinY(), low - DEPTH & -16);
        PreviewWorld world = new PreviewWorld();
        for (int x = 0; x < chunks; x++) {
            for (int z = 0; z < chunks; z++) {
                world.addChunk(level.getChunk(first.x() + x, first.z() + z), x, z, floorY);
            }
        }
        float half = request.size() / 2f;
        Vector3f center = new Vector3f(half, (float) sum / (request.size() * request.size()), half);
        return new Result(world, center, Math.max(request.size() * 0.75f, highest - low), place, this.underground,
                ((PreviewChunkGenerator) level.generator()).missingFeatures(), request.decorated() ? notFound() : Set.of());
    }

    private static void checkCancelled(BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) {
            throw new CancellationException();
        }
    }
}
