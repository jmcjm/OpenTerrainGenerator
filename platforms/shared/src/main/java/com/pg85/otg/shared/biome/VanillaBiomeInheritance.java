package com.pg85.otg.shared.biome;

import com.pg85.otg.config.settings.preset.DimensionPresetSettings;
import com.pg85.otg.config.settings.preset.DimensionSettings;
import com.pg85.otg.shared.registry.OTGRegistryHelper;
import com.pg85.otg.util.OTGLog;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeMap;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.modifier.AttributeModifier;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Everything an OTG biome inherits from the vanilla biome named by its {@code VanillaBiome}
 * setting (decision D6 of the 26.3 port audit).
 *
 * <p>OTG builds its biomes from scratch, so a biome that only mirrors a vanilla biome by id
 * (and by {@code InheritMobsBiomeName}) still misses the vanilla biome's environment
 * attributes - its mob-variant and gameplay tags aside, vanilla stores music, ambience,
 * particle effects, snow-golem melting, fire burnout, spawn probabilities and more as
 * attributes in 26.1+. Those are copied here, with OTG's own values written over them
 * afterwards; see {@code BiomeFactory} for the precedence rules.</p>
 */
public final class VanillaBiomeInheritance {

    /** The vanilla dimensions a biome can belong to, as far as the counterpart check is concerned. */
    public enum BiomeDimension {
        OVERWORLD(BiomeTags.IS_OVERWORLD),
        NETHER(BiomeTags.IS_NETHER),
        END(BiomeTags.IS_END);

        private final TagKey<Biome> tag;

        BiomeDimension(TagKey<Biome> tag) {
            this.tag = tag;
        }
    }

    private VanillaBiomeInheritance() {}

    /**
     * Resolves a {@code VanillaBiome} setting against a biome registry. Returns {@code null}
     * for an empty setting, an unparsable id, an id the registry does not contain, and a
     * vanilla biome of another dimension than the preset's (see {@link #presetDimension});
     * all but the first are logged once per call, and the caller is expected to call this
     * once per biome config, which makes it one warning per biome. A {@code null} result
     * means the biome inherits nothing: no tags, no attributes, no climate. When the dimension
     * tags cannot be read the counterpart is still returned, with a warning naming the biome,
     * the counterpart and the unreadable tags.
     *
     * <p>Values are read through {@link OTGRegistryHelper#valueOf}, because OTG registers its
     * biomes while the world registries are still loading and before vanilla holders get
     * their values bound (see {@code OTGRegistryHelper#loadOTGPresets}).</p>
     */
    public static @Nullable Biome resolve(
            @Nullable Registry<Biome> biomeRegistry,
            DimensionPresetSettings presetConfig,
            String configuredId,
            String biomeName
    ) {
        if (configuredId == null || configuredId.isBlank()) {
            return null;
        }
        if (biomeRegistry == null) {
            OTGLog.warn("VanillaBiome {} of biome {} cannot be resolved: no biome registry available", configuredId, biomeName);
            return null;
        }
        Identifier id = Identifier.tryParse(configuredId.trim());
        if (id == null) {
            OTGLog.warn("VanillaBiome '{}' of biome {} is not a valid biome id, ignoring it", configuredId, biomeName);
            return null;
        }
        ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, id);
        Biome vanilla = OTGRegistryHelper.valueOf(biomeRegistry, key);
        if (vanilla == null) {
            OTGLog.warn("VanillaBiome '{}' of biome {} does not exist in the biome registry, ignoring it", configuredId, biomeName);
            return null;
        }
        BiomeDimension presetDimension = presetDimension(presetConfig);
        if (presetDimension == null) {
            return vanilla;
        }
        Set<BiomeDimension> vanillaDimensions = dimensionsOf(biomeRegistry, key);
        if (!vanillaDimensions.isEmpty() && !vanillaDimensions.contains(presetDimension)) {
            OTGLog.warn("VanillaBiome '{}' of biome {} belongs to {}, but the preset generates {}; the biome inherits nothing from it",
                    configuredId, biomeName, vanillaDimensions, presetDimension);
            return null;
        }
        // The vanilla dimension tags always exist, so a tag that cannot be read means the tag
        // lookup itself failed (a loader or version change); say so instead of skipping silently.
        Set<BiomeDimension> unreadable = unreadableDimensionTags(biomeRegistry);
        if (!unreadable.isEmpty()) {
            OTGLog.warn("VanillaBiome '{}' of biome {}: the dimension tags of {} could not be read, so the counterpart's dimension check is incomplete and it is used anyway (found in {}, the preset generates {})",
                    configuredId, biomeName, unreadable, vanillaDimensions, presetDimension);
        }
        return vanilla;
    }

    /**
     * The vanilla dimension a preset's biomes belong to: its {@code DimensionType} when that is
     * OVERWORLD, NETHER or END. For {@code DimensionType: OTG} (the default, used by the
     * DefaultPreset) the position of {@code this} in {@code DefaultDimensions} decides, which
     * by its documented contract is overworld, nether, end. {@code null} when neither tells,
     * in which case counterparts are not checked.
     */
    public static @Nullable BiomeDimension presetDimension(DimensionPresetSettings presetConfig) {
        DimensionSettings settings = presetConfig.getDimensionSettings();
        if (settings == null) {
            return null;
        }
        switch (settings.getDimensionType()) {
            case OVERWORLD:
                return BiomeDimension.OVERWORLD;
            case NETHER:
                return BiomeDimension.NETHER;
            case END:
                return BiomeDimension.END;
            default:
                break;
        }
        List<String> defaultDimensions = settings.getDefaultDimensions();
        if (defaultDimensions == null) {
            return null;
        }
        BiomeDimension[] slots = BiomeDimension.values();
        for (int i = 0; i < defaultDimensions.size() && i < slots.length; i++) {
            if ("this".equalsIgnoreCase(defaultDimensions.get(i).trim())) {
                return slots[i];
            }
        }
        return null;
    }

    /**
     * The dimensions a vanilla biome belongs to according to the {@code #minecraft:is_overworld},
     * {@code is_nether} and {@code is_end} tags; empty for a biome in none of them (modded
     * biomes, for example), which is not checked.
     *
     * <p>While the world registries load, the registry publishes its tags only when it
     * freezes, but the loader has already bound the loaded tag contents by the time OTG
     * registers its biomes, so they are read through the registration lookup then.</p>
     */
    public static Set<BiomeDimension> dimensionsOf(Registry<Biome> biomeRegistry, ResourceKey<Biome> biomeKey) {
        Set<BiomeDimension> dimensions = EnumSet.noneOf(BiomeDimension.class);
        for (BiomeDimension dimension : BiomeDimension.values()) {
            HolderSet.Named<Biome> tag = boundTag(biomeRegistry, dimension.tag);
            if (tag != null && tag.stream().anyMatch(holder -> holder.is(biomeKey))) {
                dimensions.add(dimension);
            }
        }
        return dimensions;
    }

    /** The dimensions whose {@code is_overworld}/{@code is_nether}/{@code is_end} tag cannot be read. */
    private static Set<BiomeDimension> unreadableDimensionTags(Registry<Biome> biomeRegistry) {
        Set<BiomeDimension> unreadable = EnumSet.noneOf(BiomeDimension.class);
        for (BiomeDimension dimension : BiomeDimension.values()) {
            if (boundTag(biomeRegistry, dimension.tag) == null) {
                unreadable.add(dimension);
            }
        }
        return unreadable;
    }

    private static HolderSet.@Nullable Named<Biome> boundTag(Registry<Biome> biomeRegistry, TagKey<Biome> tagKey) {
        Optional<HolderSet.Named<Biome>> tag;
        try {
            tag = biomeRegistry.get(tagKey);
        } catch (IllegalStateException tagsNotPublished) {
            if (!(biomeRegistry instanceof WritableRegistry<Biome> writable)) {
                return null;
            }
            // The vanilla dimension tags always exist, so this does not create an empty tag.
            tag = writable.createRegistrationLookup().get(tagKey);
        }
        return tag.filter(HolderSet.Named::isBound).orElse(null);
    }

    /**
     * Copies the vanilla biome's environment attributes (music, ambience, gameplay flags,
     * ambient particles, sky/fog colours, ...) onto the builder. {@code NATURAL_MOB_SPAWNS} is
     * deliberately left out: OTG's mob lists come from the .bc file and
     * {@code InheritMobsBiomeName}, and merging vanilla spawners on top of them would spawn
     * mobs the config does not list.
     *
     * <p>Attributes OTG sets later replace the copied entries through the builder's override
     * semantics; {@code BiomeFactory} only sets them where the .bc configures a value.</p>
     */
    public static void copyAttributes(Biome.BiomeBuilder builder, Biome vanilla) {
        EnvironmentAttributeMap.Builder inherited = EnvironmentAttributeMap.builder();
        for (EnvironmentAttribute<?> attribute : vanilla.getAttributes().keySet()) {
            if (attribute == EnvironmentAttributes.NATURAL_MOB_SPAWNS) {
                continue;
            }
            copyAttribute(inherited, vanilla.getAttributes(), attribute);
        }
        builder.putAttributes(inherited);
    }

    /**
     * Vanilla climate settings OTG does not model: whether the biome has precipitation at all
     * (deserts, badlands and savannas have none) and the temperature modifier (frozen oceans
     * keep patchy ice regardless of their base temperature). Temperature and downfall stay
     * OTG's own values.
     */
    public static void applyClimate(Biome.BiomeBuilder builder, Biome vanilla) {
        builder.hasPrecipitation(vanilla.hasPrecipitation());
        builder.temperatureAdjustment(temperatureModifier(vanilla));
    }

    /**
     * The vanilla biome's temperature modifier. {@link Biome} has no getter for it; it is read
     * through {@code BiomeClimateMixin}, which every biome carries.
     */
    public static Biome.TemperatureModifier temperatureModifier(Biome vanilla) {
        Biome.TemperatureModifier modifier = ((BiomeClimateAccess) (Object) vanilla).otg$getTemperatureModifier();
        return modifier != null ? modifier : Biome.TemperatureModifier.NONE;
    }

    /** Whether the vanilla biome sets the attribute itself. */
    public static boolean hasAttribute(Biome vanilla, EnvironmentAttribute<?> attribute) {
        return vanilla.getAttributes().contains(attribute);
    }

    /** Value of an environment attribute, or {@code fallback} when the biome does not set one. */
    public static <V> V attributeValue(Biome vanilla, EnvironmentAttribute<V> attribute, V fallback) {
        EnvironmentAttributeMap attributes = vanilla.getAttributes();
        return attributes.contains(attribute) ? attributes.applyModifier(attribute, fallback) : fallback;
    }

    /**
     * Copies one attribute entry, keeping its modifier. Vanilla uses non-override modifiers
     * for some attributes (natural mob spawns overlays); those must stay modifiers.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void copyAttribute(
            EnvironmentAttributeMap.Builder target,
            EnvironmentAttributeMap source,
            EnvironmentAttribute<?> attribute
    ) {
        EnvironmentAttributeMap.Entry<?, ?> entry = source.get((EnvironmentAttribute) attribute);
        if (entry == null) {
            return;
        }
        target.modify((EnvironmentAttribute) attribute, (AttributeModifier) entry.modifier(), entry.argument());
    }
}
