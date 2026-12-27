package io.github.jmcjm.bte.paper.registry;

import io.github.jmcjm.bte.shared.tags.BiomeTagDefinitions;
import io.github.jmcjm.bte.shared.tags.BTETagBinder;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.tag.PaperPostFlattenTagRegistrar;
import io.papermc.paper.tag.PaperPreFlattenTagRegistrar;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Adds the BTE biomes to the biome tags while the server builds them, at startup and on every datapack reload, so there
 * is no moment at which the tags are bound without them.
 */
@SuppressWarnings({"UnstableApiUsage", "unchecked"})
public final class BiomeTagHandler {

    private BiomeTagHandler() {}

    public static void register(LifecycleEventManager<BootstrapContext> events) {
        events.registerEventHandler(LifecycleEvents.TAGS.preFlatten(RegistryKey.BIOME), event ->
                BiomeTagDefinitions.capture(Registries.tagsDirPath(Registries.BIOME), ((PaperPreFlattenTagRegistrar<?>) event.registrar()).tags));
        events.registerEventHandler(LifecycleEvents.TAGS.postFlatten(RegistryKey.BIOME), event ->
                addBTEBiomes((PaperPostFlattenTagRegistrar<Holder<Biome>, ?>) event.registrar()));
    }

    private static void addBTEBiomes(PaperPostFlattenTagRegistrar<Holder<Biome>, ?> registrar) {
        Map<TagKey<Biome>, List<Holder<Biome>>> tags = new HashMap<>();
        registrar.tags.forEach((id, members) -> tags.put(TagKey.create(Registries.BIOME, id), new ArrayList<>(members)));
        Function<Identifier, Optional<Holder.Reference<Biome>>> biomes = biomeLookup(registrar);
        if (BTETagBinder.addBTEBiomes(tags, key -> biomes.apply(key.identifier())) > 0) {
            tags.forEach((tag, members) -> registrar.tags.put(tag.location(), List.copyOf(members)));
        }
    }

    /** The registrar turns ids into the holders of the registry being loaded, but only for its own use. */
    private static Function<Identifier, Optional<Holder.Reference<Biome>>> biomeLookup(PaperPostFlattenTagRegistrar<?, ?> registrar) {
        try {
            Field field = PaperPostFlattenTagRegistrar.class.getDeclaredField("fromIdConverter");
            field.setAccessible(true);
            return (Function<Identifier, Optional<Holder.Reference<Biome>>>) field.get(registrar);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This Paper build is not supported: PaperPostFlattenTagRegistrar has changed", e);
        }
    }
}
