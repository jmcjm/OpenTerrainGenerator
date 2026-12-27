package io.github.jmcjm.bte.gen.biome.layers;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import com.google.common.collect.ImmutableList;
import io.github.jmcjm.bte.config.settings.preset.GenerationSettings;
import io.github.jmcjm.bte.gen.biome.BiomeData;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settings.preset.ImageSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetInfo;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.constants.settings.ImageMode;
import io.github.jmcjm.bte.constants.settings.BiomeMode;

public class BiomeLayerData
{
	public final ImageSettings imageSettings;
	public final GenerationSettings biomeSettings;
	public final DimensionPresetInfo presetInfo;
	public final Path presetDir;
	public final int[] oceanTemperatures;
	// Deep ocean biome replaced per ocean temperature, -1 when disabled.
	public final int deepOceanBiome;
	// Deep variants aligned with oceanTemperatures, -1 keeps deepOceanBiome.
	public final int[] deepOceanVariants;
	public final BiomeData oceanBiomeData;
	public final Map<Integer, List<BiomeGroup>> groups = new HashMap<>();
    public final int[] groupMaxRarityPerDepth;
	public final int[] oldMaxRarities;
	public final List<Integer> biomeDepths = new ArrayList<>(); // Depths with biomes
	public final Map<Integer, BiomeGroup> groupRegistry;
	public final Map<Integer, List<BiomeData>> isleBiomesAtDepth = new HashMap<>();
	public final Map<Integer, List<BiomeData>> borderBiomesAtDepth = new HashMap<>();
	public final int[] riverBiomes;
	// Biomes at or below OceanFreezingTemperature, all false with FrozenOcean: false.
	private final boolean[] freezesOcean;

	public final int biomeCount;

	// FromImageMode
	public HashMap<Integer, Integer> biomeColorMap;

	public int imageFillBiome;
	private FromImageLayer.BiomeMap imageBiomeMap;
	private long imageModified;


	public BiomeLayerData(Path presetDir,
						  DimensionPresetSettings presetConfig,
						  BiomeSettings oceanBiomeConfig,
						  int[] oceanTemperatures,
						  Map<Integer, BiomeGroup> groupRegistry,
						  Set<Integer> biomeDepths,
						  Map<Integer, List<BiomeGroup>> groupDepth,
						  Map<Integer, List<BiomeData>> isleBiomesAtDepth,
						  Map<Integer, List<BiomeData>> borderBiomesAtDepth,
						  Map<String, List<Integer>> biomeIdsByName,
						  HashMap<Integer, Integer> biomeColorMap,
						  IBiome[] biomes)
	{
		this.presetDir = presetDir;
		this.biomeCount = biomes.length;
		this.biomeSettings = presetConfig.getGenerationSettings();
		this.imageSettings = presetConfig.getImageSettings();
		this.presetInfo = presetConfig.getPresetInfo();

		this.oceanTemperatures = oceanTemperatures;

        int[] cumulativeGroupRarities = new int[biomeSettings.getGenerationDepth() + 1];
		this.groupMaxRarityPerDepth = new int[biomeSettings.getGenerationDepth() + 1];
		this.oldMaxRarities = new int[biomeSettings.getGenerationDepth() + 1];

		if (oceanBiomeConfig == null)
		{
			this.oceanBiomeData = new BiomeData(0, 0, 0, 0, ImmutableList.of(), ImmutableList.of(), ImmutableList.of(), ImmutableList.of());
		} else {
			this.oceanBiomeData = new BiomeData(
				0,
				oceanBiomeConfig.getGenerationSettings().getBiomeRarity(),
				oceanBiomeConfig.getGenerationSettings().getBiomeSize(),
				oceanBiomeConfig.getVisualSettings().getBiomeTemperature(),
				oceanBiomeConfig.getGenerationSettings().getIsleInBiomes(),
				oceanBiomeConfig.getGenerationSettings().getBorderInBiomes(),
				oceanBiomeConfig.getGenerationSettings().getOnlyBorderNear(),
				oceanBiomeConfig.getGenerationSettings().getNotBorderNear()
			);
		}

		this.groupRegistry = groupRegistry;

		this.biomeDepths.addAll(biomeDepths);
		this.groups.putAll(groupDepth);
		this.isleBiomesAtDepth.putAll(isleBiomesAtDepth);
		this.borderBiomesAtDepth.putAll(borderBiomesAtDepth);

		for(Entry<Integer, List<BiomeGroup>> entry : this.groups.entrySet())
		{
			if(entry.getValue() != null)
			{
				int cumulativeRarity = 0;
				for(BiomeGroup group : entry.getValue())
				{
					cumulativeRarity += group.rarity;
					oldMaxRarities[entry.getKey()]++;
				}
				cumulativeGroupRarities[entry.getKey()] = cumulativeRarity;
			}
		}
		for (int depth = 0; depth < cumulativeGroupRarities.length; depth++)
		{
			for (int j = depth; j < cumulativeGroupRarities.length; j++)
			{
				this.groupMaxRarityPerDepth[depth] += cumulativeGroupRarities[j];
			}
		}

		for (int i = 0; i < oldMaxRarities.length; i++)
		{
			oldMaxRarities[i] *= 100;
		}

		this.biomeColorMap = biomeColorMap;
		int fillBiome = getFirstBiomeId(biomeIdsByName, this.imageSettings.getImageFillBiome());
		if (fillBiome < 0 && this.biomeSettings.getBiomeMode() == BiomeMode.FromImage && this.imageSettings.getImageMode() != ImageMode.ContinueNormal)
		{
			// MAIN is always logged; CONFIGS is off by default.
			BTELog.error(LogCategory.MAIN, "Preset {}: ImageFillBiome '{}' is not a biome of this preset; filling with DefaultOceanBiome instead",
				this.presetInfo.getDisplayName(), this.imageSettings.getImageFillBiome());
		}
		// Id 0 is the default ocean.
		this.imageFillBiome = Math.max(0, fillBiome);
		this.riverBiomes = new int[biomes.length];
		this.freezesOcean = new boolean[biomes.length];
		for(int i = 0; i < biomes.length; i++)
		{
			List<Integer> ids = biomeIdsByName.getOrDefault(biomes[i].getBiomeSettings().getGenerationSettings().getRiverBiome(), null);
			this.riverBiomes[i] = ids == null ? -1 : ids.get(0);
			this.freezesOcean[i] = this.biomeSettings.isFrozenOcean()
				&& biomes[i].getBiomeSettings().getVisualSettings().getBiomeTemperature() <= (float) this.biomeSettings.getFrozenOceanTemperature();
		}

		int deepOcean = getFirstBiomeId(biomeIdsByName, this.biomeSettings.getDefaultDeepOceanBiome());
		this.deepOceanBiome = deepOcean > 0 ? deepOcean : -1;
		this.deepOceanVariants = new int[] {
			getFirstBiomeId(biomeIdsByName, this.biomeSettings.getDefaultDeepWarmOceanBiome()),
			getFirstBiomeId(biomeIdsByName, this.biomeSettings.getDefaultDeepLukewarmOceanBiome()),
			getFirstBiomeId(biomeIdsByName, this.biomeSettings.getDefaultDeepFrozenOceanBiome()),
			getFirstBiomeId(biomeIdsByName, this.biomeSettings.getDefaultDeepColdOceanBiome())
		};

		warnOnUnusedOceanTemperatureSettings();
	}

	/** Diagnostics only: generation does not change. */
	private void warnOnUnusedOceanTemperatureSettings()
	{
		String preset = this.presetInfo == null ? "?" : this.presetInfo.getRegistryName();

		// OceanTemperatureLayer tests warm, lukewarm, frozen and cold in that order, so a
		// threshold out of this order hides (part of) a band.
		double warm = this.biomeSettings.getWarmOceanThreshold();
		double lukewarm = this.biomeSettings.getLukewarmOceanThreshold();
		double cold = this.biomeSettings.getColdOceanThreshold();
		double frozen = this.biomeSettings.getFrozenOceanThreshold();
		if (!(warm >= lukewarm && lukewarm >= cold && cold >= frozen))
		{
			BTELog.warn("Preset {}: the ocean temperature thresholds must keep the order WarmOceanThreshold ({}) >= LukewarmOceanThreshold ({}) >= ColdOceanThreshold ({}) >= FrozenOceanThreshold ({}); out of order, some ocean temperatures never generate",
				preset, warm, lukewarm, cold, frozen);
		}

		// Aligned with oceanTemperatures and deepOceanVariants.
		String[] temperatures = { "Warm", "Lukewarm", "Frozen", "Cold" };
		String[] variantNames = {
			this.biomeSettings.getDefaultDeepWarmOceanBiome(),
			this.biomeSettings.getDefaultDeepLukewarmOceanBiome(),
			this.biomeSettings.getDefaultDeepFrozenOceanBiome(),
			this.biomeSettings.getDefaultDeepColdOceanBiome()
		};

		String deepOceanName = this.biomeSettings.getDefaultDeepOceanBiome();
		if (deepOceanName == null || deepOceanName.isEmpty())
		{
			for (int i = 0; i < variantNames.length; i++)
			{
				if (variantNames[i] != null && !variantNames[i].isEmpty())
				{
					BTELog.warn("Preset {}: DefaultDeep{}OceanBiome '{}' is ignored because DefaultDeepOceanBiome is empty",
						preset, temperatures[i], variantNames[i]);
				}
			}
			return;
		}
		if (this.deepOceanBiome == -1)
		{
			BTELog.warn("Preset {}: DefaultDeepOceanBiome '{}' is not a biome of this preset other than DefaultOceanBiome; deep ocean temperature variants are disabled",
				preset, deepOceanName);
			return;
		}

		for (int i = 0; i < variantNames.length; i++)
		{
			if (variantNames[i] == null || variantNames[i].isEmpty())
			{
				continue;
			}
			if (this.deepOceanVariants[i] == -1)
			{
				BTELog.warn("Preset {}: DefaultDeep{}OceanBiome '{}' is not a biome of this preset; DefaultDeepOceanBiome is kept in {} oceans",
					preset, temperatures[i], variantNames[i], temperatures[i].toLowerCase());
			}
			else if (this.oceanTemperatures[i] == 0)
			{
				BTELog.warn("Preset {}: DefaultDeep{}OceanBiome '{}' is never used, because Default{}OceanBiome is DefaultOceanBiome or not a biome of this preset",
					preset, temperatures[i], variantNames[i], temperatures[i]);
			}
		}

		// getDeepOceanVariant() tells the temperatures apart by their ocean biome only.
		for (int i = 0; i < this.oceanTemperatures.length; i++)
		{
			for (int j = i + 1; j < this.oceanTemperatures.length; j++)
			{
				if (this.oceanTemperatures[i] != 0
					&& this.oceanTemperatures[i] == this.oceanTemperatures[j]
					&& this.deepOceanVariants[i] != this.deepOceanVariants[j])
				{
					BTELog.warn("Preset {}: Default{}OceanBiome and Default{}OceanBiome are the same biome, so their deep oceans cannot be told apart and use the same deep variant; DefaultDeep{}OceanBiome and DefaultDeep{}OceanBiome cannot both apply",
						preset, temperatures[i], temperatures[j], temperatures[i], temperatures[j]);
				}
			}
		}
	}

	/** Decoded on first use; lives as long as this preset load, so a reloaded preset reads its picture again. */
	synchronized FromImageLayer.BiomeMap imageBiomeMap(ILogger logger)
	{
		if (this.imageBiomeMap == null)
		{
			File image = imageFile();
			this.imageModified = image.lastModified();
			this.imageBiomeMap = FromImageLayer.BiomeMap.read(image, this.biomeColorMap, this.imageSettings.getImageOrientation(), logger);
		}
		return this.imageBiomeMap;
	}

	private File imageFile()
	{
		return new File(this.presetDir.toFile(), this.imageSettings.getImageFile());
	}

	/** Takes the decoded picture of an earlier load if decoding it again would give the same; a large one takes seconds. */
	public synchronized void reuseImage(BiomeLayerData earlier)
	{
		File image = imageFile();
		synchronized (earlier)
		{
			if (this.imageBiomeMap == null && earlier.imageBiomeMap != null && image.equals(earlier.imageFile())
				&& image.lastModified() == earlier.imageModified && this.biomeColorMap.equals(earlier.biomeColorMap)
				&& this.imageSettings.getImageOrientation() == earlier.imageSettings.getImageOrientation())
			{
				this.imageBiomeMap = earlier.imageBiomeMap;
				this.imageModified = earlier.imageModified;
			}
		}
	}

	private static int getFirstBiomeId(Map<String, List<Integer>> biomeIdsByName, String biomeName)
	{
		if (biomeName == null || biomeName.isEmpty())
		{
			return -1;
		}
		List<Integer> ids = biomeIdsByName.get(biomeName);
		return ids == null || ids.isEmpty() ? -1 : ids.get(0);
	}

	/**
	 * Whether the ocean in a cell without land is frozen by the cold biome the cell had: the land shape is
	 * applied on top of the biomes, so the ocean next to a cold biome still carries that biome's id.
	 */
	public boolean freezesOcean(int sample)
	{
		int biome = sample & BiomeLayers.BIOME_BITS;
		return biome != 0 && biome < this.freezesOcean.length && this.freezesOcean[biome];
	}

	/**
	 * Returns the deep ocean variant for the given ocean temperature biome, or -1 if the
	 * deep ocean biome should be kept. Temperatures whose ocean biome is the default ocean
	 * (id 0) cannot be told apart from the default temperature and never map to a variant.
	 */
	public int getDeepOceanVariant(int oceanTemperatureBiome)
	{
		if (oceanTemperatureBiome == 0)
		{
			return -1;
		}
		for (int i = 0; i < this.oceanTemperatures.length; i++)
		{
			if (this.oceanTemperatures[i] == oceanTemperatureBiome && this.deepOceanVariants[i] >= 0)
			{
				return this.deepOceanVariants[i];
			}
		}
		return -1;
	}
}
