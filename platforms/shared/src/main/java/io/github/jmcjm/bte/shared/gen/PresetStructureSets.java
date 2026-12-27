package io.github.jmcjm.bte.shared.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.jmcjm.bte.config.settings.preset.StructureSettings;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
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
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Applies the placement settings of a preset, such as {@code VillageSpacing} and {@code StrongholdDistance}, to
 * the vanilla structure sets of the dimension it generates. The registry is shared by every dimension, so a set is
 * replaced only in the lookup and the structure state of the chunk generator.
 */
public final class PresetStructureSets {

    private PresetStructureSets() {
    }

    public static HolderLookup<StructureSet> withPlacements(HolderLookup<StructureSet> lookup, StructureSettings settings) {
        // OTG 1.12 presets keep their VillageDistance, whatever a data pack says.
        lookup = withSpacing(lookup, BuiltinStructureSets.VILLAGES, "Village", settings.getVillageSpacing(), settings.getVillageSeparation());

        lookup = withChangedSpacing(lookup, BuiltinStructureSets.DESERT_PYRAMIDS, settings, StructureSettings.DESERTPYRAMID_SPACING, StructureSettings.DESERTPYRAMID_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.IGLOOS, settings, StructureSettings.IGLOO_SPACING, StructureSettings.IGLOO_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.JUNGLE_TEMPLES, settings, StructureSettings.JUNGLETEMPLE_SPACING, StructureSettings.JUNGLETEMPLE_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.SWAMP_HUTS, settings, StructureSettings.SWAMPHUT_SPACING, StructureSettings.SWAMPHUT_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.PILLAGER_OUTPOSTS, settings, StructureSettings.PILLAGEROUTPOST_SPACING, StructureSettings.PILLAGEROUTPOST_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.OCEAN_MONUMENTS, settings, StructureSettings.OCEANMONUMENT_SPACING, StructureSettings.OCEANMONUMENT_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.WOODLAND_MANSIONS, settings, StructureSettings.WOODLANDMANSION_SPACING, StructureSettings.WOODLANDMANSION_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.BURIED_TREASURES, settings, StructureSettings.BURIEDTREASURE_SPACING, StructureSettings.BURIEDTREASURE_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.MINESHAFTS, settings, StructureSettings.MINESHAFT_SPACING, StructureSettings.MINESHAFT_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.RUINED_PORTALS, settings, StructureSettings.RUINEDPORTAL_SPACING, StructureSettings.RUINEDPORTAL_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.SHIPWRECKS, settings, StructureSettings.SHIPWRECK_SPACING, StructureSettings.SHIPWRECK_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.OCEAN_RUINS, settings, StructureSettings.OCEANRUIN_SPACING, StructureSettings.OCEANRUIN_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.NETHER_FOSSILS, settings, StructureSettings.NETHERFOSSIL_SPACING, StructureSettings.NETHERFOSSIL_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.END_CITIES, settings, StructureSettings.ENDCITY_SPACING, StructureSettings.ENDCITY_SEPARATION);
        // Fortresses and bastions share one set since 1.18.2: the fortress settings win when both are changed.
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.NETHER_COMPLEXES, settings, StructureSettings.BASTIONREMNANT_SPACING, StructureSettings.BASTIONREMNANT_SEPARATION);
        lookup = withChangedSpacing(lookup, BuiltinStructureSets.NETHER_COMPLEXES, settings, StructureSettings.NETHERFORTRESS_SPACING, StructureSettings.NETHERFORTRESS_SEPARATION);

        return withStrongholdRings(lookup, settings.getStrongholdDistance(), settings.getStrongholdSpread(), settings.getStrongholdCount());
    }

    /** The defaults are vanilla's values. A preset that leaves them alone keeps what a data pack sets. */
    private static HolderLookup<StructureSet> withChangedSpacing(HolderLookup<StructureSet> lookup, ResourceKey<StructureSet> set,
                                                                 StructureSettings settings, Setting<Integer> spacing, Setting<Integer> separation) {
        int spacingValue = spacing.getGetter().apply(settings);
        int separationValue = separation.getGetter().apply(settings);
        if (spacingValue == spacing.getDefaultValue() && separationValue == separation.getDefaultValue()) {
            return lookup;
        }
        String structure = spacing.getName().substring(0, spacing.getName().length() - "Spacing".length());
        return withSpacing(lookup, set, structure, spacingValue, separationValue);
    }

    static HolderLookup<StructureSet> withSpacing(HolderLookup<StructureSet> lookup, ResourceKey<StructureSet> set, String structure, int spacing, int separation) {
        Optional<Holder.Reference<StructureSet>> found = lookup.get(set);
        if (found.isEmpty()) {
            return lookup;
        }
        if (!(found.get().value().placement() instanceof RandomSpreadStructurePlacement current)) {
            BTELog.warn(LogCategory.MAIN, "{} does not use random_spread placement, {}Spacing / {}Separation are ignored", set.identifier(), structure, structure);
            return lookup;
        }
        if (current.spacing() == spacing && current.separation() == separation) {
            return lookup;
        }
        if (separation < 0 || spacing <= separation || spacing > 4096) {
            BTELog.warn(LogCategory.MAIN, "{}Spacing {} / {}Separation {} is invalid (need 0 <= separation < spacing <= 4096), keeping {} / {}",
                    structure, spacing, structure, separation, current.spacing(), current.separation());
            return lookup;
        }

        // The placement is rebuilt through its codec: salt, frequency and exclusion zone are protected fields.
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, provider(parent(lookup), null));
        Optional<JsonElement> encoded = encode(current, ops, set);
        if (encoded.isEmpty() || !encoded.get().isJsonObject()) {
            return lookup;
        }
        JsonObject json = encoded.get().getAsJsonObject();
        json.addProperty("spacing", spacing);
        json.addProperty("separation", separation);
        Optional<StructurePlacement> respaced = decode(json, ops, set);
        if (respaced.isEmpty()) {
            return lookup;
        }
        BTELog.info(LogCategory.MAIN, "{} placed every {} chunks, at least {} apart", set.identifier(), spacing, separation);
        return with(lookup, found.get(), respaced.get());
    }

    static HolderLookup<StructureSet> withStrongholdRings(HolderLookup<StructureSet> lookup, int distance, int spread, int count) {
        Optional<Holder.Reference<StructureSet>> strongholds = lookup.get(BuiltinStructureSets.STRONGHOLDS);
        if (strongholds.isEmpty() || distance == StructureSettings.STRONGHOLD_DISTANCE.getDefaultValue()
                && spread == StructureSettings.STRONGHOLD_SPREAD.getDefaultValue() && count == StructureSettings.STRONGHOLD_COUNT.getDefaultValue()) {
            return lookup;
        }
        if (!(strongholds.get().value().placement() instanceof ConcentricRingsStructurePlacement current)) {
            BTELog.warn(LogCategory.MAIN, "minecraft:strongholds does not use concentric_rings placement, StrongholdDistance / StrongholdSpread / StrongholdCount are ignored");
            return lookup;
        }
        if (distance < 0 || distance > 1023 || spread < 1 || spread > 1023 || count < 1 || count > 4095) {
            BTELog.warn(LogCategory.MAIN, "StrongholdDistance {} / StrongholdSpread {} / StrongholdCount {} is invalid (need 0-1023 / 1-1023 / 1-4095), keeping {} / {} / {}",
                    distance, spread, count, current.distance(), current.spread(), current.count());
            return lookup;
        }
        BTELog.info(LogCategory.MAIN, "{} strongholds, the first {} in a ring with distance {}", count, spread, distance);
        return with(lookup, strongholds.get(), GameInternals.withRings(current, distance, spread, count));
    }

    private static HolderLookup<StructureSet> parent(HolderLookup<StructureSet> lookup) {
        return lookup instanceof Lookup wrapped ? wrapped.parent() : lookup;
    }

    private static HolderLookup<StructureSet> with(HolderLookup<StructureSet> lookup, Holder.Reference<StructureSet> set, StructurePlacement placement) {
        HolderLookup<StructureSet> parent = parent(lookup);
        Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced = new HashMap<>(replaced(lookup));
        replaced.put(set.key(), replace(parent, set, placement));
        return new Lookup(parent, Map.copyOf(replaced));
    }

    /** The sets {@link #withPlacements} replaced in this lookup, empty for any other lookup. */
    public static Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced(HolderLookup<StructureSet> lookup) {
        return lookup instanceof Lookup wrapped ? wrapped.replaced() : Map.of();
    }

    /**
     * Points the exclusion zones of all sets at the replaced sets of a lookup from {@link #withPlacements}, as a
     * zone keeps the holder it was decoded with. For a platform whose structure state cannot be subclassed to
     * answer those checks; it covers the vanilla exclusion zone, not a placement type of a mod.
     *
     * @param registries for placements that refer to other registries, such as the biomes strongholds prefer
     */
    public static HolderLookup<StructureSet> withExclusionZones(HolderLookup<StructureSet> lookup, HolderGetter.Provider registries) {
        if (!(lookup instanceof Lookup wrapped)) {
            return lookup;
        }
        Zones zones = new Zones(wrapped, registries, new HashMap<>(), new HashSet<>());
        wrapped.listElements().toList().forEach(zones::resolve);
        Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced = new HashMap<>(zones.resolved());
        replaced.values().removeIf(set -> !(set instanceof Replaced));
        return new Lookup(wrapped.parent(), Map.copyOf(replaced));
    }

    /** Resolves the set a zone names before the zone itself, as that set can have a zone of its own. */
    private record Zones(Lookup lookup, HolderGetter.Provider registries,
                         Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> resolved, Set<ResourceKey<StructureSet>> open) {
        Holder.Reference<StructureSet> resolve(Holder.Reference<StructureSet> set) {
            Holder.Reference<StructureSet> known = resolved.get(set.key());
            if (known != null) {
                return known;
            }
            if (!open.add(set.key())) {
                return set; // Two zones that name each other
            }
            Holder.Reference<StructureSet> result = rezone(set);
            resolved.put(set.key(), result);
            return result;
        }

        private Holder.Reference<StructureSet> rezone(Holder.Reference<StructureSet> set) {
            // Every zone still holds the parent's set, so it is written against the parent and read back against the new one.
            RegistryOps<JsonElement> parentOps = RegistryOps.create(JsonOps.INSTANCE, provider(lookup.parent(), registries));
            JsonElement json = encode(set.value().placement(), parentOps, set.key()).orElse(null);
            if (json == null || !json.isJsonObject() || !json.getAsJsonObject().has("exclusion_zone")) {
                return set;
            }
            Identifier id = Identifier.tryParse(json.getAsJsonObject().getAsJsonObject("exclusion_zone").get("other_set").getAsString());
            Holder.Reference<StructureSet> other = id == null ? null
                    : lookup.get(ResourceKey.create(Registries.STRUCTURE_SET, id)).map(this::resolve).orElse(null);
            if (!(other instanceof Replaced)) {
                return set;
            }
            Lookup target = new Lookup(lookup.parent(), Map.of(other.key(), other));
            return decode(json, RegistryOps.create(JsonOps.INSTANCE, provider(target, registries)), set.key())
                    .<Holder.Reference<StructureSet>>map(placement -> replace(lookup.parent(), set, placement)).orElse(set);
        }
    }

    private static Optional<JsonElement> encode(StructurePlacement placement, RegistryOps<JsonElement> ops, ResourceKey<StructureSet> set) {
        return StructurePlacement.CODEC.encodeStart(ops, placement).resultOrPartial(
                error -> BTELog.warn(LogCategory.MAIN, "Could not read the placement of {}, the preset's structure spacing does not apply to it: {}", set.identifier(), error));
    }

    private static Optional<StructurePlacement> decode(JsonElement json, RegistryOps<JsonElement> ops, ResourceKey<StructureSet> set) {
        return StructurePlacement.CODEC.parse(ops, json).resultOrPartial(
                error -> BTELog.warn(LogCategory.MAIN, "Could not rebuild the placement of {}, the preset's structure spacing does not apply to it: {}", set.identifier(), error));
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
