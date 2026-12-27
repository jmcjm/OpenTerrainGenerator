package io.github.jmcjm.bte.shared.tags;

import io.github.jmcjm.bte.config.settings.biome.BiomeStructureTagConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeTagSettings;
import io.github.jmcjm.bte.config.settings.preset.StructureSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.biome.StructureTagMapper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.tags.WorldPresetTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Adds BTE entries to the world preset and biome tags: every bte:* world preset goes into
 * {@code minecraft:normal} (so it shows up on the world creation screen), and every BTE biome
 * goes into its {@code has_structure/*} tags and the tags {@link BiomeTagResolver} resolves.
 *
 * On 26.3 world-registry tags are loaded together with the registry and bound at freeze time,
 * and a datapack reload replaces them wholesale through {@link Registry#prepareTagReload}.
 * Both paths end in {@code ReloadableServerResources.updateComponentsAndStaticRegistryTags()},
 * which is where {@code WorldPresetTagsMixin} calls {@link #bindTags}. The registries are
 * frozen by then, so the merged tags are applied the same way vanilla applies a reload.
 */
public final class BTETagBinder {

    private BTETagBinder() {}

    public static void bindTags(RegistryAccess registryAccess) {
        bindWorldPresetTags(registryAccess.lookupOrThrow(Registries.WORLD_PRESET));
        bindBiomeTags(registryAccess.lookupOrThrow(Registries.BIOME));
    }

    private static void bindWorldPresetTags(Registry<WorldPreset> presets) {
        BTELog.info("Adding BTE presets to the world preset tags");
        Map<TagKey<WorldPreset>, List<Holder<WorldPreset>>> tagMap = currentTags(presets);
        int added = 0;
        for (Holder.Reference<WorldPreset> holder : presets.listElements().toList()) {
            if (!holder.key().identifier().getNamespace().equalsIgnoreCase(Constants.MOD_ID_SHORT)) {
                continue;
            }
            BTELog.info("Adding preset {} to the tags", holder.key().identifier());
            if (addToTag(tagMap, WorldPresetTags.NORMAL, holder)) {
                added++;
            }
        }
        if (added > 0) {
            presets.prepareTagReload(new TagLoader.LoadResult<>(presets.key(), tagMap)).apply();
        }
    }

    /** Finds the holder of a biome, by the key it has in the registry the tags are bound to. */
    @FunctionalInterface
    public interface BiomeLookup {
        Optional<Holder.Reference<Biome>> get(ResourceKey<Biome> key);
    }

    static void bindBiomeTags(Registry<Biome> biomeRegistry) {
        Map<TagKey<Biome>, List<Holder<Biome>>> biomeTagMap = currentTags(biomeRegistry);
        // Nothing new means BTE's entries survived (e.g. a reload that touched no biome
        // tags), so skip re-applying an identical tag set.
        if (addBTEBiomes(biomeTagMap, biomeRegistry::get) > 0) {
            biomeRegistry.prepareTagReload(new TagLoader.LoadResult<>(biomeRegistry.key(), biomeTagMap)).apply();
        }
    }

    /**
     * Adds the BTE biomes to a complete set of flattened biome tags.
     *
     * @param biomeTagMap every biome tag; the lists of the tags BTE adds to must be mutable
     * @return the number of entries added
     */
    public static int addBTEBiomes(Map<TagKey<Biome>, List<Holder<Biome>>> biomeTagMap, BiomeLookup biomes) {
        Map<ResourceKey<Biome>, BiomeStructureTagConfig> structureConfigs =
                SharedDimensionPresetBiomeLoader.getStructureTagConfigs();
        Map<ResourceKey<Biome>, BiomeTagSettings> tagConfigs =
                SharedDimensionPresetBiomeLoader.getBiomeTagConfigs();

        Map<ResourceKey<Biome>, String> vanillaBiomeIds = SharedDimensionPresetBiomeLoader.getVanillaBiomeIds();
        Map<ResourceKey<Biome>, StructureSettings> worldSwitches = SharedDimensionPresetBiomeLoader.getWorldStructureSettings();

        if (structureConfigs.isEmpty() && tagConfigs.isEmpty() && vanillaBiomeIds.isEmpty()) return 0;

        int structureTagCount = 0;
        int added = 0;
        for (var entry : structureConfigs.entrySet()) {
            Holder.Reference<Biome> holder = biomeHolder(biomes, entry.getKey());
            if (holder == null) continue;

            StructureSettings world = worldSwitches.get(entry.getKey());
            for (String tagPath : StructureTagMapper.getStructureTags(entry.getValue())) {
                if (!StructureTagMapper.isEnabledByWorld(tagPath, world)) continue;
                TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, Identifier.parse(tagPath));
                if (addToTag(biomeTagMap, tagKey, holder)) added++;
                structureTagCount++;
            }
        }

        int biomeTagCount = 0;
        for (var entry : tagConfigs.entrySet()) {
            Holder.Reference<Biome> holder = biomeHolder(biomes, entry.getKey());
            if (holder == null) continue;

            for (TagKey<Biome> tagKey : BiomeTagResolver.resolve(entry.getValue())) {
                if (addToTag(biomeTagMap, tagKey, holder)) added++;
                biomeTagCount++;
            }
        }

        int inheritedTagCount = inheritVanillaTags(biomes, biomeTagMap, vanillaBiomeIds, worldSwitches);
        added += inheritedTagCount;

        Set<ResourceKey<Biome>> bteBiomes = new HashSet<>(structureConfigs.keySet());
        bteBiomes.addAll(tagConfigs.keySet());
        bteBiomes.addAll(vanillaBiomeIds.keySet());
        int includedTagCount = addToIncludingTags(biomes, biomeTagMap, bteBiomes);
        added += includedTagCount;

        BTELog.info("Injected {} structure tag, {} biome tag, {} inherited tag and {} including tag entries for BTE biomes",
                structureTagCount, biomeTagCount, inheritedTagCount, includedTagCount);
        return added;
    }

    /**
     * Adds BTE biomes to every foreign tag (any namespace but {@code minecraft} and {@code c}) that includes,
     * directly or through other tags, a tag BTE put them in, e.g. {@code #mvs:is_overworld} listing
     * {@code #minecraft:is_overworld}. The tag files are rebuilt by the vanilla loader, so includes, optional
     * references and NeoForge removals resolve the way they did at load. Only BTE biomes are taken from the result.
     */
    private static int addToIncludingTags(
            BiomeLookup biomes,
            Map<TagKey<Biome>, List<Holder<Biome>>> biomeTagMap,
            Set<ResourceKey<Biome>> bteBiomes
    ) {
        Map<Identifier, List<TagLoader.EntryWithSource>> definitions = BiomeTagDefinitions.get();
        if (definitions.isEmpty() || bteBiomes.isEmpty()) {
            return 0;
        }

        // Only tags the registry holds: a tag that failed to load stays out, so the rebuild logs no new errors.
        Map<Identifier, List<TagLoader.EntryWithSource>> files = new HashMap<>();
        for (var tag : biomeTagMap.entrySet()) {
            Identifier id = tag.getKey().location();
            if (isForeign(id)) {
                files.put(id, definitions.getOrDefault(id, List.of()));
                continue;
            }
            // BTE decides membership of minecraft: and c: tags from biome and world settings (has_structure/*
            // includes #is_overworld, #is_forest, ...), so their includes must not be re-resolved: they enter
            // the rebuild as the BTE biomes BTE put in them, and nothing is taken back from them.
            List<TagLoader.EntryWithSource> entries = new ArrayList<>();
            for (Holder<Biome> member : tag.getValue()) {
                member.unwrapKey().filter(bteBiomes::contains).ifPresent(key ->
                        entries.add(new TagLoader.EntryWithSource(TagEntry.element(key.identifier()), Constants.MOD_ID_SHORT)));
            }
            files.put(id, entries);
        }

        TagLoader<Holder<Biome>> loader = new TagLoader<>((id, required) -> biomes.get(ResourceKey.create(Registries.BIOME, id)), BiomeTagDefinitions.directory());
        int added = 0;
        for (var rebuilt : GameInternals.buildTags(loader, files).entrySet()) {
            if (!isForeign(rebuilt.getKey())) continue;
            List<Holder<Biome>> members = biomeTagMap.get(TagKey.create(Registries.BIOME, rebuilt.getKey()));
            Set<Holder<Biome>> present = null;
            for (Holder<Biome> holder : rebuilt.getValue()) {
                if (holder.unwrapKey().filter(bteBiomes::contains).isEmpty()) continue;
                if (present == null) present = new HashSet<>(members);
                if (present.add(holder)) {
                    members.add(holder);
                    added++;
                }
            }
        }
        return added;
    }

    private static boolean isForeign(Identifier tag) {
        String namespace = tag.getNamespace();
        return !namespace.equals(Identifier.DEFAULT_NAMESPACE) && !namespace.equals("c");
    }

    /**
     * Adds every BTE biome that declares {@code VanillaBiome: X} to every tag X is a member of, nested
     * memberships included (the tag loader already flattened them). This is a union with the tags BTE
     * derives from the .bc file. {@code vanillaBiomeIds} only holds counterparts {@code BiomeRegistrar}
     * accepted, so another dimension's tags never get here. A {@code has_structure/*} tag the biome's
     * dimension switches off at world level is not inherited.
     */
    private static int inheritVanillaTags(
            BiomeLookup biomes,
            Map<TagKey<Biome>, List<Holder<Biome>>> biomeTagMap,
            Map<ResourceKey<Biome>, String> vanillaBiomeIds,
            Map<ResourceKey<Biome>, StructureSettings> worldSwitches
    ) {
        if (vanillaBiomeIds.isEmpty()) {
            return 0;
        }

        List<TagKey<Biome>> tagKeys = new ArrayList<>(biomeTagMap.keySet());
        int inherited = 0;
        for (var entry : vanillaBiomeIds.entrySet()) {
            Holder.Reference<Biome> holder = biomeHolder(biomes, entry.getKey());
            if (holder == null) continue;

            Identifier vanillaId = Identifier.tryParse(entry.getValue());
            if (vanillaId == null) {
                // BiomeFactory already warned about this id when it built the biome.
                continue;
            }
            ResourceKey<Biome> vanillaKey = ResourceKey.create(Registries.BIOME, vanillaId);

            StructureSettings world = worldSwitches.get(entry.getKey());
            for (TagKey<Biome> tagKey : tagKeys) {
                if (!StructureTagMapper.isEnabledByWorld(tagKey.location().toString(), world)) continue;
                if (containsKey(biomeTagMap.get(tagKey), vanillaKey) && addToTag(biomeTagMap, tagKey, holder)) {
                    inherited++;
                }
            }
        }
        return inherited;
    }

    /** Membership test by registry key, so it does not depend on holder identity after a reload. */
    private static boolean containsKey(List<Holder<Biome>> members, ResourceKey<Biome> key) {
        if (members == null) {
            return false;
        }
        for (Holder<Biome> member : members) {
            if (member.unwrapKey().map(key::equals).orElse(false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Snapshot of every tag currently bound in the registry. prepareTagReload() replaces the
     * whole tag set, so tags BTE does not touch must be carried over as they are.
     */
    private static <T> Map<TagKey<T>, List<Holder<T>>> currentTags(Registry<T> registry) {
        Map<TagKey<T>, List<Holder<T>>> tagMap = new HashMap<>();
        registry.getTags().forEach((HolderSet.Named<T> tag) -> tagMap.put(tag.key(), new ArrayList<>(tag.stream().toList())));
        return tagMap;
    }

    private static Holder.Reference<Biome> biomeHolder(BiomeLookup biomes, ResourceKey<Biome> biomeKey) {
        Optional<Holder.Reference<Biome>> holderOpt = biomes.get(biomeKey);
        if (holderOpt.isEmpty()) {
            BTELog.warn("Could not find holder for biome {} when injecting tags", biomeKey.identifier());
            return null;
        }
        return holderOpt.get();
    }

    private static <T> boolean addToTag(Map<TagKey<T>, List<Holder<T>>> tagMap,
                                        TagKey<T> tagKey, Holder.Reference<T> holder) {
        List<Holder<T>> list = tagMap.computeIfAbsent(tagKey, k -> new ArrayList<>());
        if (list.contains(holder)) {
            return false;
        }
        list.add(holder);
        return true;
    }
}
