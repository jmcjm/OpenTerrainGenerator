package io.github.jmcjm.bte.paper.registry;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.StrictJsonParser;

import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A copy of the world registries BTE builds its presets on, loaded before the server loads its own. The server's loader
 * cannot be used for it: Paper hands every registry it loads to plugins, and does that only once.
 *
 * <p>Only the registries BTE reads values from are filled. The others accept references to entries, which is all that
 * encoding needs. An entry that fails to load is skipped with a warning, as the server reports it properly later.</p>
 */
final class PrivateRegistries implements HolderGetter.Provider {
    private static final Set<ResourceKey<? extends Registry<?>>> FILLED = Set.of(
            Registries.DIMENSION_TYPE, Registries.WORLD_CLOCK, Registries.TIMELINE, Registries.BIOME, Registries.CARVER,
            Registries.FEATURE, Registries.PLACED_FEATURE, Registries.NOISE, Registries.DENSITY_FUNCTION,
            Registries.MATERIAL_RULE, Registries.MATERIAL_CONDITION, Registries.NOISE_SETTINGS,
            Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST, Registries.WORLD_PRESET);

    private final Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> registries = new HashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, HolderGetter<?>> lookups = new HashMap<>();

    private PrivateRegistries() {}

    static PrivateRegistries load(ResourceManager resources) {
        PrivateRegistries result = new PrivateRegistries();
        BuiltInRegistries.REGISTRY.forEach(registry -> result.lookups.put(registry.key(), new BuiltInLookup<>(registry, resources)));
        for (RegistryDataLoader.RegistryData<?> data : RegistryDataLoader.WORLD_REGISTRIES) {
            result.add(data);
        }
        RegistryOps<JsonElement> ops = result.createSerializationContext(JsonOps.INSTANCE);
        for (RegistryDataLoader.RegistryData<?> data : RegistryDataLoader.WORLD_REGISTRIES) {
            if (FILLED.contains(data.key())) {
                result.fill(data, resources, ops);
            }
        }
        return result;
    }

    private <T> void add(RegistryDataLoader.RegistryData<T> data) {
        BindingRegistry<T> registry = new BindingRegistry<>(data.key());
        this.registries.put(data.key(), registry);
        this.lookups.put(data.key(), registry.createRegistrationLookup());
    }

    private <T> void fill(RegistryDataLoader.RegistryData<T> data, ResourceManager resources, RegistryOps<JsonElement> ops) {
        MappedRegistry<T> registry = registry(data.key());
        FileToIdConverter files = FileToIdConverter.registry(data.key());
        files.listMatchingResources(resources).entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            ResourceKey<T> key = ResourceKey.create(data.key(), files.fileToId(entry.getKey()));
            Resource resource = entry.getValue();
            try (Reader reader = resource.openAsReader()) {
                T value = data.elementCodec().parse(ops, StrictJsonParser.parse(reader)).getOrThrow();
                registry.register(key, value, RegistrationInfo.BUILT_IN);
            } catch (Exception e) {
                BTELog.warn("OTG cannot use {} from datapack {}: {}", key.identifier(), resource.sourcePackId(), e.getMessage());
            }
        });

        TagLoader<Holder<T>> loader = new TagLoader<>(
                (id, required) -> registry.get(ResourceKey.create(data.key(), id)), Registries.tagsDirPath(data.key()));
        Map<TagKey<T>, List<Holder<T>>> tags = new HashMap<>();
        GameInternals.buildTags(loader, loader.load(resources)).forEach((id, members) -> tags.put(TagKey.create(data.key(), id), members));
        registry.bindTags(tags);
    }

    Map<ResourceKey<? extends Registry<?>>, WritableRegistry<?>> writable() {
        return this.registries;
    }

    @SuppressWarnings("unchecked")
    <T> MappedRegistry<T> registry(ResourceKey<? extends Registry<T>> key) {
        return (MappedRegistry<T>) this.registries.get(key);
    }

    /** The ids registered so far, per registry. */
    Map<ResourceKey<?>, Set<Identifier>> keys() {
        Map<ResourceKey<?>, Set<Identifier>> keys = new HashMap<>();
        this.registries.forEach((key, registry) -> keys.put(key, Set.copyOf(registry.keySet())));
        return keys;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Optional<? extends HolderGetter<T>> lookup(ResourceKey<? extends Registry<? extends T>> key) {
        return Optional.ofNullable((HolderGetter<T>) this.lookups.get(key));
    }

    /** Vanilla gives holders their values when a registry freezes; BTE reads values while it registers, so this one does it at once. */
    private static final class BindingRegistry<T> extends MappedRegistry<T> {
        BindingRegistry(ResourceKey<? extends Registry<T>> key) {
            super(key, Lifecycle.stable());
        }

        @Override
        public Holder.Reference<T> register(ResourceKey<T> key, T value, RegistrationInfo info) {
            Holder.Reference<T> holder = super.register(key, value, info);
            GameInternals.bindHolderValue(holder, value);
            return holder;
        }
    }

    /** A built-in registry, whose tags the server has not loaded yet: a tag is known if a datapack has a file for it. */
    private static final class BuiltInLookup<T> implements HolderGetter<T> {
        private final Registry<T> registry;
        private final ResourceManager resources;
        private Set<Identifier> tags;

        BuiltInLookup(Registry<T> registry, ResourceManager resources) {
            this.registry = registry;
            this.resources = resources;
        }

        @Override
        public Optional<Holder.Reference<T>> get(ResourceKey<T> key) {
            return this.registry.get(key);
        }

        @Override
        @SuppressWarnings("deprecation")
        public Optional<HolderSet.Named<T>> get(TagKey<T> tag) {
            if (this.tags == null) {
                FileToIdConverter files = FileToIdConverter.json(Registries.tagsDirPath(this.registry.key()));
                this.tags = files.listMatchingResources(this.resources).keySet().stream()
                        .map(files::fileToId).collect(Collectors.toUnmodifiableSet());
            }
            return this.tags.contains(tag.location()) ? Optional.of(HolderSet.emptyNamed(this.registry, tag)) : Optional.empty();
        }

        @Override
        public boolean canSerialize(HolderOwner<T> owner) {
            return owner == this || this.registry.canSerialize(owner);
        }
    }
}
