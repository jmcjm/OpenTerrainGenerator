package com.pg85.otg.shared.tags;

import com.pg85.otg.config.settings.biome.BiomeStructureTagConfig;
import com.pg85.otg.config.settings.biome.BiomeTagSettings;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.biome.StructureTagMapper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.tags.WorldPresetTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Adds OTG entries to the world preset and biome tags: every otg:* world preset goes into
 * {@code minecraft:normal} (so it shows up on the world creation screen), and every OTG biome
 * goes into its {@code has_structure/*} tags and the tags {@link BiomeTagResolver} resolves.
 *
 * On 26.3 world-registry tags are loaded together with the registry and bound at freeze time,
 * and a datapack reload replaces them wholesale through {@link Registry#prepareTagReload}.
 * Both paths end in {@code ReloadableServerResources.updateComponentsAndStaticRegistryTags()},
 * which is where {@code WorldPresetTagsMixin} calls {@link #bindTags}. The registries are
 * frozen by then, so the merged tags are applied the same way vanilla applies a reload.
 */
public final class OTGTagBinder {

    private OTGTagBinder() {}

    public static void bindTags(RegistryAccess registryAccess) {
        bindWorldPresetTags(registryAccess.lookupOrThrow(Registries.WORLD_PRESET));
        bindBiomeTags(registryAccess.lookupOrThrow(Registries.BIOME));
    }

    private static void bindWorldPresetTags(Registry<WorldPreset> presets) {
        OTGLog.info("Adding OTG presets to the world preset tags");
        Map<TagKey<WorldPreset>, List<Holder<WorldPreset>>> tagMap = currentTags(presets);
        int added = 0;
        for (Holder.Reference<WorldPreset> holder : presets.listElements().toList()) {
            if (!holder.key().identifier().getNamespace().equalsIgnoreCase(Constants.MOD_ID_SHORT)) {
                continue;
            }
            OTGLog.info("Adding preset {} to the tags", holder.key().identifier());
            if (addToTag(tagMap, WorldPresetTags.NORMAL, holder)) {
                added++;
            }
        }
        if (added > 0) {
            presets.prepareTagReload(new TagLoader.LoadResult<>(presets.key(), tagMap)).apply();
        }
    }

    private static void bindBiomeTags(Registry<Biome> biomeRegistry) {
        Map<ResourceKey<Biome>, BiomeStructureTagConfig> structureConfigs =
                SharedDimensionPresetBiomeLoader.getStructureTagConfigs();
        Map<ResourceKey<Biome>, BiomeTagSettings> tagConfigs =
                SharedDimensionPresetBiomeLoader.getBiomeTagConfigs();

        if (structureConfigs.isEmpty() && tagConfigs.isEmpty()) return;

        Map<TagKey<Biome>, List<Holder<Biome>>> biomeTagMap = currentTags(biomeRegistry);

        int structureTagCount = 0;
        int added = 0;
        for (var entry : structureConfigs.entrySet()) {
            Holder.Reference<Biome> holder = biomeHolder(biomeRegistry, entry.getKey());
            if (holder == null) continue;

            for (String tagPath : StructureTagMapper.getStructureTags(entry.getValue())) {
                TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, Identifier.parse(tagPath));
                if (addToTag(biomeTagMap, tagKey, holder)) added++;
                structureTagCount++;
            }
        }

        int biomeTagCount = 0;
        for (var entry : tagConfigs.entrySet()) {
            Holder.Reference<Biome> holder = biomeHolder(biomeRegistry, entry.getKey());
            if (holder == null) continue;

            for (TagKey<Biome> tagKey : BiomeTagResolver.resolve(entry.getValue())) {
                if (addToTag(biomeTagMap, tagKey, holder)) added++;
                biomeTagCount++;
            }
        }

        // Nothing new means OTG's entries survived (e.g. a reload that touched no biome
        // tags), so skip re-applying an identical tag set.
        if (added > 0) {
            biomeRegistry.prepareTagReload(new TagLoader.LoadResult<>(biomeRegistry.key(), biomeTagMap)).apply();
        }
        OTGLog.info("Injected {} structure tag and {} biome tag entries for OTG biomes",
                structureTagCount, biomeTagCount);
    }

    /**
     * Snapshot of every tag currently bound in the registry. prepareTagReload() replaces the
     * whole tag set, so tags OTG does not touch must be carried over as they are.
     */
    private static <T> Map<TagKey<T>, List<Holder<T>>> currentTags(Registry<T> registry) {
        Map<TagKey<T>, List<Holder<T>>> tagMap = new HashMap<>();
        registry.getTags().forEach((HolderSet.Named<T> tag) -> tagMap.put(tag.key(), new ArrayList<>(tag.stream().toList())));
        return tagMap;
    }

    private static Holder.Reference<Biome> biomeHolder(Registry<Biome> biomeRegistry, ResourceKey<Biome> biomeKey) {
        Optional<Holder.Reference<Biome>> holderOpt = biomeRegistry.get(biomeKey);
        if (holderOpt.isEmpty()) {
            OTGLog.warn("Could not find holder for biome {} when injecting tags", biomeKey.identifier());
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
