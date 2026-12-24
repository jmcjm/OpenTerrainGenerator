package com.pg85.otg.shared.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Applies a preset's {@code VillageSpacing}/{@code VillageSeparation} to the {@code minecraft:villages}
 * structure set of the dimension it generates, so OTG 1.12 presets keep their {@code VillageDistance}.
 * The registry is shared by every dimension, so the set is replaced only in the lookup and the structure
 * state of the chunk generator.
 */
public final class VillagePlacement {

    private VillagePlacement() {
    }

    public static HolderLookup<StructureSet> withSpacing(HolderLookup<StructureSet> lookup, int spacing, int separation) {
        Optional<Holder.Reference<StructureSet>> villages = lookup.get(BuiltinStructureSets.VILLAGES);
        if (villages.isEmpty()) {
            return lookup;
        }
        if (!(villages.get().value().placement() instanceof RandomSpreadStructurePlacement current)) {
            OTGLog.warn(LogCategory.MAIN, "minecraft:villages does not use random_spread placement, VillageSpacing / VillageSeparation are ignored");
            return lookup;
        }
        if (current.spacing() == spacing && current.separation() == separation) {
            return lookup;
        }
        if (separation < 0 || spacing <= separation || spacing > 4096) {
            OTGLog.warn(LogCategory.MAIN, "VillageSpacing {} / VillageSeparation {} is invalid (need 0 <= separation < spacing <= 4096), keeping {} / {}",
                    spacing, separation, current.spacing(), current.separation());
            return lookup;
        }

        // The placement is rebuilt through its codec: salt, frequency and exclusion zone are protected fields.
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, provider(lookup, null));
        Optional<JsonElement> encoded = encode(current, ops, BuiltinStructureSets.VILLAGES);
        if (encoded.isEmpty() || !encoded.get().isJsonObject()) {
            return lookup;
        }
        JsonObject json = encoded.get().getAsJsonObject();
        json.addProperty("spacing", spacing);
        json.addProperty("separation", separation);
        Optional<StructurePlacement> respaced = decode(json, ops, BuiltinStructureSets.VILLAGES);
        if (respaced.isEmpty()) {
            return lookup;
        }
        OTGLog.info(LogCategory.MAIN, "Villages placed every {} chunks, at least {} apart", spacing, separation);
        return new Lookup(lookup, Map.of(BuiltinStructureSets.VILLAGES, replace(lookup, villages.get(), respaced.get())));
    }

    /** The sets {@link #withSpacing} replaced in this lookup, empty for any other lookup. */
    public static Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced(HolderLookup<StructureSet> lookup) {
        return lookup instanceof Lookup wrapped ? wrapped.replaced() : Map.of();
    }

    /**
     * Points the exclusion zones of all other sets at the replaced sets of a lookup from {@link #withSpacing}, as a
     * zone keeps the holder it was decoded with. For a platform whose structure state cannot be subclassed to
     * answer those checks; it covers the vanilla exclusion zone, not a placement type of a mod.
     *
     * @param registries for placements that refer to other registries, such as the biomes strongholds prefer
     */
    public static HolderLookup<StructureSet> withExclusionZones(HolderLookup<StructureSet> lookup, HolderGetter.Provider registries) {
        if (!(lookup instanceof Lookup wrapped)) {
            return lookup;
        }
        Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced = new HashMap<>(wrapped.replaced());
        // The zones hold the parent's sets, so they are written against the parent and read back against the replaced ones.
        RegistryOps<JsonElement> parentOps = RegistryOps.create(JsonOps.INSTANCE, provider(wrapped.parent(), registries));
        boolean changed = true;
        while (changed) {
            // A zone can name a set that has a replaced set in its own zone, so repeat until nothing changes.
            changed = false;
            Lookup current = new Lookup(wrapped.parent(), Map.copyOf(replaced));
            RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, provider(current, registries));
            for (Holder.Reference<StructureSet> set : wrapped.parent().listElements().toList()) {
                if (replaced.containsKey(set.key())) {
                    continue;
                }
                JsonElement json = encode(set.value().placement(), parentOps, set.key()).orElse(null);
                if (json == null || !json.isJsonObject() || !json.getAsJsonObject().has("exclusion_zone")) {
                    continue;
                }
                Identifier other = Identifier.tryParse(json.getAsJsonObject().getAsJsonObject("exclusion_zone").get("other_set").getAsString());
                if (other == null || !current.replaced().containsKey(ResourceKey.create(Registries.STRUCTURE_SET, other))) {
                    continue;
                }
                Optional<StructurePlacement> placement = decode(json, ops, set.key());
                if (placement.isPresent()) {
                    replaced.put(set.key(), replace(wrapped.parent(), set, placement.get()));
                    changed = true;
                }
            }
        }
        return new Lookup(wrapped.parent(), Map.copyOf(replaced));
    }

    private static Optional<JsonElement> encode(StructurePlacement placement, RegistryOps<JsonElement> ops, ResourceKey<StructureSet> set) {
        return StructurePlacement.CODEC.encodeStart(ops, placement).resultOrPartial(
                error -> OTGLog.warn(LogCategory.MAIN, "Could not read the placement of {}, VillageSpacing does not apply to it: {}", set.identifier(), error));
    }

    private static Optional<StructurePlacement> decode(JsonElement json, RegistryOps<JsonElement> ops, ResourceKey<StructureSet> set) {
        return StructurePlacement.CODEC.parse(ops, json).resultOrPartial(
                error -> OTGLog.warn(LogCategory.MAIN, "Could not rebuild the placement of {}, VillageSpacing does not apply to it: {}", set.identifier(), error));
    }

    private static Holder.Reference<StructureSet> replace(HolderOwner<StructureSet> owner, Holder.Reference<StructureSet> set, StructurePlacement placement) {
        return new Replaced(owner, set, new StructureSet(set.value().structures(), placement));
    }

    private static HolderGetter.Provider provider(HolderLookup<StructureSet> sets, HolderGetter.@Nullable Provider others) {
        return new HolderGetter.Provider() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> Optional<? extends HolderGetter<T>> lookup(ResourceKey<? extends Registry<? extends T>> registry) {
                if (registry.equals(Registries.STRUCTURE_SET)) {
                    return Optional.of((HolderGetter<T>) (HolderGetter<?>) sets);
                }
                return others != null ? others.lookup(registry) : Optional.empty();
            }
        };
    }

    private static final class Replaced extends Holder.Reference<StructureSet> {
        private final Holder.Reference<StructureSet> original;

        Replaced(HolderOwner<StructureSet> owner, Holder.Reference<StructureSet> original, StructureSet value) {
            super(Type.STAND_ALONE, owner, original.key(), value);
            this.original = original;
        }

        // A stand-alone reference has no tags bound; the set's tags are the original's.
        @Override
        public boolean is(TagKey<StructureSet> tag) {
            return original.is(tag);
        }

        @Override
        public Stream<TagKey<StructureSet>> tags() {
            return original.tags();
        }
    }

    private record Lookup(HolderLookup<StructureSet> parent, Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced)
            implements HolderLookup<StructureSet> {
        @Override
        public Stream<Holder.Reference<StructureSet>> listElements() {
            return parent.listElements().map(h -> replaced.getOrDefault(h.key(), h));
        }

        @Override
        public Stream<HolderSet.Named<StructureSet>> listTags() {
            return parent.listTags();
        }

        @Override
        public Optional<Holder.Reference<StructureSet>> get(ResourceKey<StructureSet> key) {
            Holder.Reference<StructureSet> set = replaced.get(key);
            return set != null ? Optional.of(set) : parent.get(key);
        }

        @Override
        public Optional<HolderSet.Named<StructureSet>> get(TagKey<StructureSet> tag) {
            return parent.get(tag);
        }
    }
}
