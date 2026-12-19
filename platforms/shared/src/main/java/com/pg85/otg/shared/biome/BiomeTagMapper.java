package com.pg85.otg.shared.biome;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Maps OTG modtag.* selectors to conventional tags (c:*) and vanilla tags (minecraft:is_*).
 */
public class BiomeTagMapper {

    private static final Map<String, String[]> TAG_MAPPING = new HashMap<>();

    static {
        TAG_MAPPING.put("water", new String[]{"c:aquatic", "minecraft:is_ocean", "minecraft:is_river"});
        TAG_MAPPING.put("mountain", new String[]{"c:mountain", "minecraft:is_mountain"});
        TAG_MAPPING.put("hills", new String[]{"c:extreme_hills", "minecraft:is_hill"});
        TAG_MAPPING.put("plains", new String[]{"c:plains"});
        TAG_MAPPING.put("forest", new String[]{"c:forest", "minecraft:is_forest"});
        TAG_MAPPING.put("lush", new String[]{"c:climate_wet", "c:vegetation_dense", "c:swamp"});
        TAG_MAPPING.put("sandy", new String[]{"c:desert", "c:badlands", "minecraft:is_badlands"});
        TAG_MAPPING.put("jungle", new String[]{"c:jungle", "minecraft:is_jungle"});
        TAG_MAPPING.put("overworld", new String[]{"c:in_overworld", "minecraft:is_overworld"});
        TAG_MAPPING.put("nether", new String[]{"c:in_nether", "minecraft:is_nether"});
        TAG_MAPPING.put("end", new String[]{"c:in_the_end", "minecraft:is_end"});
        TAG_MAPPING.put("taiga", new String[]{"c:taiga", "minecraft:is_taiga"});
        TAG_MAPPING.put("savanna", new String[]{"c:savanna", "minecraft:is_savanna"});
        TAG_MAPPING.put("beach", new String[]{"c:beach", "minecraft:is_beach"});
        TAG_MAPPING.put("snowy", new String[]{"c:snowy", "c:climate_cold"});
    }

    /** True if the biome has any of the tags mapped to {@code otgTag} (given without the modtag. prefix). */
    public static boolean biomeHasTag(Registry<Biome> biomeRegistry, ResourceKey<Biome> biomeKey, String otgTag) {
        String[] fabricTags = TAG_MAPPING.get(otgTag.toLowerCase());
        if (fabricTags == null) {
            return false;
        }

        Optional<Holder.Reference<Biome>> holderOpt = biomeRegistry.get(biomeKey);
        if (holderOpt.isEmpty()) {
            return false;
        }
        Holder.Reference<Biome> holder = holderOpt.get();

        for (String fabricTag : fabricTags) {
            TagKey<Biome> tagKey = TagKey.create(Registries.BIOME, Identifier.parse(fabricTag));
            if (holder.is(tagKey)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    public static TagKey<Biome>[] getTagKeys(String otgTag) {
        String[] fabricTags = TAG_MAPPING.get(otgTag.toLowerCase());
        if (fabricTags == null) {
            return new TagKey[0];
        }

        TagKey<Biome>[] keys = new TagKey[fabricTags.length];
        for (int i = 0; i < fabricTags.length; i++) {
            keys[i] = TagKey.create(Registries.BIOME, Identifier.parse(fabricTags[i]));
        }
        return keys;
    }
}
