package com.pg85.otg.shared.biome;

import com.pg85.otg.biome.BiomePlan;
import com.pg85.otg.config.biome.BiomeConfig;
import com.pg85.otg.config.settings.biome.BiomeSettings;
import com.pg85.otg.config.settings.biome.BiomeStructureTagConfig;
import com.pg85.otg.config.settings.preset.StructureSettings;
import com.pg85.otg.config.settings.biome.BiomeTagSettings;
import com.pg85.otg.config.settings.biome.BiomeVisualSettings;
import com.pg85.otg.config.settings.preset.DimensionPresetSettings;
import com.pg85.otg.interfaces.IBiome;
import com.pg85.otg.interfaces.IBiomeResourceLocation;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.biome.OTGBiomeResourceLocation;
import com.pg85.otg.util.logging.LogCategory;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;

import java.util.*;

/** The only class in the biome pipeline that mutates the MC registry. */
public final class BiomeRegistrar {

    @FunctionalInterface
    public interface PlatformBiomeCreator {
        IBiome create(BiomeSettings settings, Biome biome, Holder.Reference<Biome> ref);
    }

    public record RegistrationResult(
        IBiome[] globalIdMapping,
        Map<ResourceKey<Biome>, BiomeStructureTagConfig> structureTagConfigs,
        Map<ResourceKey<Biome>, BiomeTagSettings> biomeTagConfigs,
        Map<ResourceKey<Biome>, String> vanillaBiomeIds,
        Map<ResourceKey<Biome>, StructureSettings> worldStructureSettings,
        Map<String, BiomeVisualSettings> colorSettings,
        List<ResourceKey<Biome>> presetBiomes
    ) {}

    public static RegistrationResult register(
            BiomePlan plan,
            Map<IBiomeResourceLocation, BiomeSettings> biomeConfigsByResourceLocation,
            BiomeFactory biomeFactory,
            DimensionPresetSettings presetConfig,
            WritableRegistry<Biome> biomeRegistry,
            PlatformBiomeCreator platformBiomeCreator
    ) {
        IBiome[] presetIdMapping = new IBiome[plan.totalBiomeSlots()];
        List<ResourceKey<Biome>> presetBiomes = new ArrayList<>();
        Map<ResourceKey<Biome>, BiomeStructureTagConfig> structureTagConfigs = new LinkedHashMap<>();
        Map<ResourceKey<Biome>, BiomeTagSettings> biomeTagConfigs = new LinkedHashMap<>();
        Map<ResourceKey<Biome>, String> vanillaBiomeIds = new LinkedHashMap<>();
        Map<ResourceKey<Biome>, StructureSettings> worldStructureSettings = new LinkedHashMap<>();
        Map<String, BiomeVisualSettings> colorSettings = new LinkedHashMap<>();

        // MC requires one feature order per generation step across all biomes of a dimension, so whether
        // the .bc order can be kept is a property of the whole preset and has to be decided before the
        // first biome is built. Template biomes keep vanilla's features: their order is fixed, but it is
        // part of the same check, so the OTG biomes are ordered around it.
        List<BiomeConfig> otgBiomeConfigs = new ArrayList<>();
        Map<String, Biome> templateBiomes = new LinkedHashMap<>();
        for (Map.Entry<IBiomeResourceLocation, BiomeSettings> entry : biomeConfigsByResourceLocation.entrySet()) {
            if (entry.getValue().getIdentitySettings().isTemplateForBiome()) {
                String templateId = entry.getKey().toResourceLocationString();
                Biome templateBiome = biomeRegistry.getValue(Identifier.parse(templateId));
                if (templateBiome != null) {
                    templateBiomes.put(templateId, templateBiome);
                }
            } else if (entry.getKey() instanceof OTGBiomeResourceLocation && entry.getValue() instanceof BiomeConfig biomeConfig) {
                otgBiomeConfigs.add(biomeConfig);
            }
        }
        biomeFactory.prepareFeatureOrder(otgBiomeConfigs, templateBiomes);
        // Every biome the dimension's biome source can return, for the final check below.
        Map<String, Biome> dimensionBiomes = new LinkedHashMap<>();

        Iterator<IBiomeResourceLocation> locationIterator = biomeConfigsByResourceLocation.keySet().iterator();

        for (BiomePlan.BiomeEntry entry : plan.biomeEntries()) {
            IBiomeResourceLocation iBiomeResourceLocation = locationIterator.next();
            BiomeSettings biomeSettings = entry.settings();
            int otgBiomeId = entry.otgBiomeId();

            Identifier resourceLocation = Identifier.parse(iBiomeResourceLocation.toResourceLocationString());
            ResourceKey<Biome> resourceKey;
            Biome biome;
            Holder.Reference<Biome> ref;

            if (biomeSettings.getIdentitySettings().isTemplateForBiome()) {
                biome = biomeRegistry.getValue(resourceLocation);
                if (biome == null) {
                    OTGLog.error(LogCategory.BIOME_REGISTRY,
                        "Could not find biome {} for biomeconfig {}", resourceLocation, biomeSettings.getIdentitySettings().getBiomeName());
                    continue;
                }
                Optional<ResourceKey<Biome>> key = biomeRegistry.getResourceKey(biome);
                resourceKey = key.orElse(null);
                if (resourceKey == null) {
                    OTGLog.error(LogCategory.BIOME_REGISTRY,
                        "Could not find resource key for biome {} for biomeconfig {}", resourceLocation, biomeSettings.getIdentitySettings().getBiomeName());
                    continue;
                }
                ref = biomeRegistry.get(resourceKey).orElseThrow();
            } else {
                if (!(iBiomeResourceLocation instanceof OTGBiomeResourceLocation)) {
                    OTGLog.error(LogCategory.BIOME_REGISTRY,
                        "Could not process template biomeconfig {}, did you set TemplateForBiome:true in the BiomeConfig?", biomeSettings.getIdentitySettings().getBiomeName());
                    continue;
                }
                resourceKey = ResourceKey.create(Registries.BIOME, resourceLocation);
                BiomeConfig biomeConfig = (BiomeConfig) biomeSettings;
                // Resolved once per biome: it warns about an unusable VanillaBiome, and its result
                // decides both the inherited attributes and the inherited tags.
                Biome vanillaBiome = biomeFactory.resolveVanillaBiome(presetConfig, biomeConfig);
                biome = biomeFactory.createOTGBiome(presetConfig, biomeConfig, vanillaBiome);
                colorSettings.put(resourceLocation.toString(), biomeConfig.getVisualSettings());
                ref = biomeRegistry.register(resourceKey, biome, RegistrationInfo.BUILT_IN);

                if (biomeConfig.getBiomeStructureTagConfig() != null) {
                    structureTagConfigs.put(resourceKey, biomeConfig.getBiomeStructureTagConfig());
                }
                // The dimension's world-level structure switches gate this biome's structure tags.
                worldStructureSettings.put(resourceKey, presetConfig.getStructureSettings());
                if (biomeConfig.getBiomeTagSettings() != null) {
                    biomeTagConfigs.put(resourceKey, biomeConfig.getBiomeTagSettings());
                }
                // Only accepted counterparts (resolvable, same dimension as the preset) pass
                // their tags on; a rejected one leaves the biome with OTG's own tags.
                if (vanillaBiome != null) {
                    vanillaBiomeIds.put(resourceKey, biomeConfig.getIdentitySettings().getVanillaBiome().trim());
                }
            }

            presetBiomes.add(resourceKey);
            dimensionBiomes.put(resourceKey.identifier().toString(), biome);
            IBiome otgBiome = platformBiomeCreator.create(biomeSettings, biome, ref);
            presetIdMapping[otgBiomeId] = otgBiome;

            OTGLog.info(LogCategory.BIOME_REGISTRY,
                "Registered biome {} | {} with OTG id {}", resourceLocation, biomeSettings.getIdentitySettings().getBiomeName(), otgBiomeId);
        }

        BiomeFactory.checkFeatureOrder(presetConfig.getConfigName(), dimensionBiomes);

        if (plan.oceanBiomeConfig() == null) {
            System.arraycopy(presetIdMapping, 1, presetIdMapping, 0, presetIdMapping.length - 1);
        }

        return new RegistrationResult(presetIdMapping, structureTagConfigs, biomeTagConfigs, vanillaBiomeIds, worldStructureSettings, colorSettings, presetBiomes);
    }
}
