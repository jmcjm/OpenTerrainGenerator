package io.github.jmcjm.bte.gen.biome.layers;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import io.github.jmcjm.bte.gen.biome.layers.type.ParentedLayer;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerRandomnessSource;
import io.github.jmcjm.bte.gen.biome.layers.util.LayerSampleContext;
import io.github.jmcjm.bte.interfaces.ILayerSampler;

/**
 * Places a biome group at a certain depth.
 */
class BiomeGroupLayer implements ParentedLayer
{
	// The sorted map of rarities to biome groups
	private final TreeMap<Integer, BiomeGroup> rarityMap = new TreeMap<>();
	private final int maxRarity;
	// ForceLandAtSpawn: the last group layer always gives the origin cell a group.
	private final boolean forceGroupAtSpawn;

	BiomeGroupLayer(BiomeLayerData data, int depth)
	{
		List<BiomeGroup> groups = data.groups.get(depth);
		if (data.biomeSettings.isOldGroupRarity())
		{
			// With oldGroupRarity, the maxRarity is the number of biome groups on this depth * 100
			// If there are three groups on depth 2, then they will be compared against a max rarity of 300
			this.maxRarity = data.oldMaxRarities[depth];
		} else {
			// With new group rarity, the maxrarity is the additive rarity of this and subsequent depths
			// The max group rarity of depth 2 is the total rarities of all remaining groups to be spawned
			this.maxRarity = data.groupMaxRarityPerDepth[depth];
		}
		int cumulativeRarity = 0;

		// Iterate through groups and keep a tally of the rarity of each group.
		// The order doesn't matter all that much, the margin between the values dictates the rarity.
		for (BiomeGroup group : groups)
		{
			cumulativeRarity += group.rarity;
			this.rarityMap.put(cumulativeRarity, group);
		}

		int lastGroupDepth = depth;
		for (int groupDepth : data.groups.keySet())
		{
			if (groupDepth <= data.biomeSettings.getGenerationDepth())
			{
				lastGroupDepth = Math.max(lastGroupDepth, groupDepth);
			}
		}
		this.forceGroupAtSpawn = data.biomeSettings.isForceLandAtSpawn() && depth == lastGroupDepth && cumulativeRarity > 0;
	}

	@Override
	public int sample(LayerSampleContext<?> context, ILayerSampler parent, int x, int z)
	{
		int sample = parent.sample(x, z);
		
		// Check if it's land and then check if there is no group already here
		if (
			BiomeLayers.isLand(sample) && 
			(sample & BiomeLayers.GROUP_BITS) == 0
		)
		{
			BiomeGroup biomeGroup = getGroup(context);
			if (biomeGroup == null && this.forceGroupAtSpawn && x == 0 && z == 0)
			{
				// Land without a group becomes the default ocean, so pick one of this depth's groups by rarity.
				biomeGroup = this.rarityMap.higherEntry(context.nextInt(this.rarityMap.lastKey())).getValue();
			}
			if(biomeGroup != null)
			{
				// Encode the biome group id into the sample for later use
				return sample | (biomeGroup.id << BiomeLayers.GROUP_SHIFT);
			}
		}

		return sample;
	}

	private BiomeGroup getGroup(LayerRandomnessSource random)
	{
		// Get a random rarity number from our max rarity
		int chosenRarity = random.nextInt(maxRarity);

		Map.Entry<Integer, BiomeGroup> entry = rarityMap.higherEntry(chosenRarity);
		return entry != null ? entry.getValue() : null;
	}
}
