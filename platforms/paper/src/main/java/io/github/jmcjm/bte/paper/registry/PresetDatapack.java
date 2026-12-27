package io.github.jmcjm.bte.paper.registry;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.jmcjm.bte.paper.biome.BTEPaperBiomeProvider;
import io.github.jmcjm.bte.paper.gen.BTEPaperChunkGenerator;
import io.github.jmcjm.bte.shared.materials.SharedMaterialData;
import io.github.jmcjm.bte.shared.registry.BTERegistryHelper;
import io.github.jmcjm.bte.util.BTELog;
import io.papermc.paper.datapack.DatapackRegistrar;
import io.papermc.paper.datapack.Datapack;
import io.papermc.paper.datapack.PaperDatapackRegistrar;
import io.papermc.paper.plugin.lifecycle.event.registrar.RegistrarEvent;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * BTE's presets as a datapack. The mods add their biomes, dimension types, noise settings and world presets to the world
 * registries while those load. Paper has no hook for that, so BTE registers them into {@link PrivateRegistries} first,
 * with the same code, and writes what it added to a datapack, which the server then loads like any other.
 */
@SuppressWarnings("UnstableApiUsage")
public final class PresetDatapack {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static volatile Map<ResourceKey<NoiseGeneratorSettings>, NoiseGeneratorSettings> noiseSettings = Map.of();

    private final Path folder;
    private final Runnable loadPresets;
    private boolean written;

    /** @param loadPresets starts the BTE engine, called once before the pack is written */
    public PresetDatapack(Path folder, Runnable loadPresets) {
        this.folder = folder;
        this.loadPresets = loadPresets;
    }

    /** The value of one of BTE's noise settings, which the server may not have bound yet. */
    public static NoiseGeneratorSettings noiseSettings(Holder<NoiseGeneratorSettings> holder) {
        NoiseGeneratorSettings settings = holder.unwrapKey().map(noiseSettings::get).orElse(null);
        if (settings == null) {
            throw new IllegalStateException("The otg:otg generator needs the noise settings of an OTG preset, not " + holder.getRegisteredName());
        }
        return settings;
    }

    /**
     * Runs for every scan of the datapacks. The world registries load once, so the pack is written for the first scan only;
     * a preset edited later takes effect after a restart, as in the mods.
     */
    public void discover(RegistrarEvent<DatapackRegistrar> event) {
        PaperDatapackRegistrar registrar = (PaperDatapackRegistrar) event.registrar();
        try {
            if (!this.written) {
                this.loadPresets.run();
                write(registrar.discoveredPacks);
                this.written = true;
            }
            registrar.discoverPack(this.folder, "presets", configurer -> configurer
                    .autoEnableOnServerStart(true)
                    .position(false, Datapack.Position.TOP));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write the datapack with the OTG presets to " + this.folder, e);
        }
    }

    private void write(Map<String, Pack> packs) throws IOException {
        long start = System.nanoTime();
        List<PackResources> resources = new ArrayList<>();
        // Vanilla is the base of every other pack. Packs that have to be enabled by hand, such as vanilla's experiments, are left out.
        Stream.concat(packs.entrySet().stream().filter(pack -> pack.getKey().equals("vanilla")),
                        packs.entrySet().stream().filter(pack -> !pack.getKey().equals("vanilla")).sorted(Map.Entry.comparingByKey()))
                .map(Map.Entry::getValue)
                .filter(pack -> pack.getPackSource().shouldAddAutomatically())
                .flatMap(Pack::open)
                .forEach(resources::add);

        int count = 0;
        try (MultiPackResourceManager resourceManager = new MultiPackResourceManager(PackType.SERVER_DATA, resources)) {
            PrivateRegistries registries = PrivateRegistries.load(resourceManager);
            Map<ResourceKey<?>, Set<Identifier>> before = registries.keys();
            BTERegistryHelper.loadBTEPresets(
                    new BTERegistryHelper.LoadContext(registries.writable(), registries),
                    (presetFolder, noise, biomes, dimensionSeed) -> new BTEPaperChunkGenerator(
                            new BTEPaperBiomeProvider(presetFolder, 0L), noise, noise.value(), biomes, dimensionSeed),
                    material -> ((SharedMaterialData) material).getState());

            Map<ResourceKey<NoiseGeneratorSettings>, NoiseGeneratorSettings> added = new HashMap<>();
            registries.registry(Registries.NOISE_SETTINGS).listElements()
                    .forEach(holder -> added.put(holder.key(), holder.value()));
            noiseSettings = Map.copyOf(added);

            deleteFolder();
            writeJson(this.folder.resolve("pack.mcmeta"), packMetadata());
            RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
            for (RegistryDataLoader.RegistryData<?> data : RegistryDataLoader.WORLD_REGISTRIES) {
                count += writeAdded(data, registries, before, ops);
            }
        }
        BTELog.info("Wrote {} registry entries of the OTG presets to {} ({} ms)", count, this.folder, (System.nanoTime() - start) / 1_000_000);
    }

    private <T> int writeAdded(RegistryDataLoader.RegistryData<T> data, PrivateRegistries registries,
                               Map<ResourceKey<?>, Set<Identifier>> before, RegistryOps<JsonElement> ops) throws IOException {
        MappedRegistry<T> registry = registries.registry(data.key());
        FileToIdConverter files = FileToIdConverter.registry(data.key());
        int count = 0;
        for (Holder.Reference<T> holder : registry.listElements().toList()) {
            Identifier id = holder.key().identifier();
            if (before.get(data.key()).contains(id)) {
                continue;
            }
            JsonElement json = data.elementCodec().encodeStart(ops, holder.value())
                    .getOrThrow(error -> new IllegalStateException("Could not encode " + holder.key() + ": " + error));
            Identifier file = files.idToFile(id);
            writeJson(this.folder.resolve("data").resolve(file.getNamespace()).resolve(file.getPath()), json);
            count++;
        }
        return count;
    }

    private static JsonElement packMetadata() {
        PackFormat format = SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA);
        JsonArray version = new JsonArray();
        version.add(format.major());
        version.add(format.minor());
        JsonObject pack = new JsonObject();
        pack.addProperty("description", "OTG presets. Generated at every start, changes are lost.");
        pack.add("min_format", version);
        pack.add("max_format", version);
        JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    private static void writeJson(Path file, JsonElement json) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, GSON.toJson(json));
    }

    private void deleteFolder() throws IOException {
        if (!Files.exists(this.folder)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(this.folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
