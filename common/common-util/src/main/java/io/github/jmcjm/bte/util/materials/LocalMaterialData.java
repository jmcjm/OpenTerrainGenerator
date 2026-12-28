package io.github.jmcjm.bte.util.materials;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.github.jmcjm.bte.config.yaml.LocalMaterialDataDeserializer;
import io.github.jmcjm.bte.config.yaml.LocalMaterialDataSerializer;
import io.github.jmcjm.bte.util.biome.ReplaceBlockMatrix;

import java.util.Objects;

/**
 * Represents one of Minecraft's materials.
 * Immutable.
 */
@JsonDeserialize(using = LocalMaterialDataDeserializer.class)
@JsonSerialize(using = LocalMaterialDataSerializer.class)
public abstract class LocalMaterialData extends LocalMaterialBase implements Cloneable
{
	@JsonProperty("material")
	protected String rawEntry;

	// Set when the Fallbacks.ini of a preset replaces a block: the text in the preset and the text this block was read from.
	private String replacedText = null;
	private String replacementText = null;

	protected boolean isBlank = false;
	protected boolean parsedDefaultMaterial = false;
	protected LocalMaterialData[] rotations = new LocalMaterialData[] {this, null, null, null};
	protected LocalMaterialData rotated = null;

	@JsonCreator
	public LocalMaterialData(String raw) {
		this.rawEntry = raw;
	}

	public abstract <T extends Comparable<T>> LocalMaterialData withProperty(MaterialProperty<T> state, T value);
	
	public abstract String getName();
	
	public abstract String getRegistryName();
	
	public abstract boolean canSnowFallOn();

	public abstract boolean canFall();

	/**
	 * For one half of a two-block plant, both halves (lower first), so that the plant can be placed whole;
	 * null for every other block.
	 */
	public LocalMaterialData[] getDoublePlantHalves()
	{
		return null;
	}

	/** This block as the replacement of one that does not exist. It prints as {@code text}, so files keep what they say. */
	public LocalMaterialData asReplacementOf(String text, String replacement)
	{
		try
		{
			LocalMaterialData material = (LocalMaterialData) super.clone();
			material.replacedText = text;
			material.replacementText = replacement;
			return material;
		}
		catch (CloneNotSupportedException e)
		{
			throw new AssertionError(e);
		}
	}

	public boolean isReplacement()
	{
		return this.replacedText != null;
	}

	/** The text this block was read from, for a block that a preset writes as {@code text}. */
	public String getReadText(String text)
	{
		return this.replacementText != null ? this.replacementText : text;
	}

	/** Whether both are the same block and print the same text. */
	public boolean isSameEntry(LocalMaterialData other)
	{
		return equals(other) && Objects.equals(this.replacedText, other.replacedText);
	}

	public boolean isBlank()
	{
		return isBlank;
	}

	public abstract boolean isMaterial(LocalMaterialData material);
	
	public abstract boolean isBlockTag(LocalMaterialTag tag);
	
	public abstract boolean isLiquid();

	public abstract boolean isSolid();

	public abstract boolean isEmptyOrAir();
	
	public abstract boolean isNonCaveAir();	
	
	public abstract boolean isAir();

	public abstract boolean isEmpty();
		
	public boolean isLogOrLeaves()
	{
		return this.isLog() || this.isLeaves();
	}
	
	/** The value of the named block state property as Minecraft writes it, or null if the block has no such property. */
	public String getPropertyValue(String property)
	{
		return null;
	}

	public boolean isDefaultState()
	{
		// TODO: Make this prettier?
		return this.getName().equals(getRegistryName());
	}

	@Override
	public boolean matches(LocalMaterialData material)
	{
		return this.isDefaultState() || material.isDefaultState() ? material.getRegistryName().equals(this.getRegistryName()) : material.hashCode() == this.hashCode();
	}

	/**
	 * Gets whether this material can be used as an anchor point for a smoothing area	
	 * @return True if this material is a solid block, false if it is a tile-entity, half-slab, stairs(?), water, wood or leaves.
	 */
	public boolean isSmoothAreaAnchor(boolean allowWood, boolean ignoreWater)
	{
		return
			(
				(
					// Any materials that are either solid or liquid
					(
						isSolid() &&  
						(!isLog() || allowWood)											
					) || (
						!ignoreWater && isLiquid()
					)
				) || (
					// Whitelist
					isMaterial(LocalMaterials.ICE) ||
					isMaterial(LocalMaterials.PACKED_ICE) ||
					isMaterial(LocalMaterials.FROSTED_ICE) 
				)
			) && (
				// Blacklist
				!isLeaves() &&
				!isMaterial(LocalMaterials.WATER_LILY)
			);
	}
	
	private boolean isOreSet;
	private boolean isOre;
	public final boolean isOre()
	{
		if(this.isOreSet)
		{
			return this.isOre;
		}
		this.isOre = checkIsOre();
		this.isOreSet = true;
		return this.isOre;
	}

	private boolean isLeavesSet;
	private boolean isLeaves;
	public final boolean isLeaves()
	{
		if(this.isLeavesSet)
		{
			return this.isLeaves;
		}
		this.isLeaves = checkIsLeaves();
		this.isLeavesSet = true;
		return this.isLeaves;
	}

	private boolean isLogSet;
	private boolean isLog;
	public final boolean isLog()
	{
		if(this.isLogSet)
		{
			return this.isLog;
		}
		this.isLog = checkIsLog();
		this.isLogSet = true;
		return this.isLog;
	}

	/** Fallback for platforms without block tags; platforms should override it with a tag check. */
	protected boolean checkIsOre()
	{
		return
			isMaterial(LocalMaterials.COAL_ORE) ||
			isMaterial(LocalMaterials.DIAMOND_ORE) ||
			isMaterial(LocalMaterials.EMERALD_ORE) ||
			isMaterial(LocalMaterials.GOLD_ORE) ||
			isMaterial(LocalMaterials.IRON_ORE) ||
			isMaterial(LocalMaterials.LAPIS_ORE) ||
			isMaterial(LocalMaterials.QUARTZ_ORE) ||
			isMaterial(LocalMaterials.REDSTONE_ORE)
		;
	}

	/** Fallback for platforms without block tags; platforms should override it with a tag check. */
	protected boolean checkIsLeaves()
	{
		return
			isMaterial(LocalMaterials.ACACIA_LEAVES) ||
			isMaterial(LocalMaterials.BIRCH_LEAVES) ||
			isMaterial(LocalMaterials.DARK_OAK_LEAVES) ||
			isMaterial(LocalMaterials.JUNGLE_LEAVES) ||
			isMaterial(LocalMaterials.OAK_LEAVES) ||
			isMaterial(LocalMaterials.SPRUCE_LEAVES)
		;
	}

	/** Fallback for platforms without block tags; platforms should override it with a tag check. */
	protected boolean checkIsLog()
	{
		return
			isMaterial(LocalMaterials.ACACIA_LOG) ||
			isMaterial(LocalMaterials.BIRCH_LOG) ||
			isMaterial(LocalMaterials.DARK_OAK_LOG) ||
			isMaterial(LocalMaterials.JUNGLE_LOG) ||
			isMaterial(LocalMaterials.OAK_LOG) ||
			isMaterial(LocalMaterials.SPRUCE_LOG) ||
			isMaterial(LocalMaterials.ACACIA_WOOD) ||
			isMaterial(LocalMaterials.BIRCH_WOOD) ||
			isMaterial(LocalMaterials.DARK_OAK_WOOD) ||
			isMaterial(LocalMaterials.JUNGLE_WOOD) ||
			isMaterial(LocalMaterials.OAK_WOOD) ||
			isMaterial(LocalMaterials.SPRUCE_WOOD) ||
			isMaterial(LocalMaterials.STRIPPED_ACACIA_LOG) ||
			isMaterial(LocalMaterials.STRIPPED_BIRCH_LOG) ||
			isMaterial(LocalMaterials.STRIPPED_DARK_OAK_LOG) ||
			isMaterial(LocalMaterials.STRIPPED_JUNGLE_LOG) ||
			isMaterial(LocalMaterials.STRIPPED_OAK_LOG) ||
			isMaterial(LocalMaterials.STRIPPED_SPRUCE_LOG)
		;
	}
	
	public boolean isSapling()
	{
		// TODO: Use blocktags for this, to pick up all saplings?
		return 
			isMaterial(LocalMaterials.ACACIA_SAPLING) ||
			isMaterial(LocalMaterials.BAMBOO_SAPLING) ||
			isMaterial(LocalMaterials.BIRCH_SAPLING) ||
			isMaterial(LocalMaterials.DARK_OAK_SAPLING) ||
			isMaterial(LocalMaterials.JUNGLE_SAPLING) ||
			isMaterial(LocalMaterials.OAK_SAPLING) ||
			isMaterial(LocalMaterials.SPRUCE_SAPLING)
		;
	}	
	
	/**
	 * Whether this is a plant or a snow layer that a tree growing from a sapling takes away. Not leaves, which stay,
	 * and nothing with water in it.
	 */
	public boolean isReplaceableByTree()
	{
		return false;
	}

	/**
	 * Gets a new material that is rotated 90 degrees. North -> west -> south ->
	 * east. If this material cannot be rotated, the material itself is
	 * returned.
	 * 
	 * @return The rotated material.
	 */
	public LocalMaterialData rotate()
	{
		return rotate(1);
	}
	
	/**
	 * Gets a new material that is rotated 90 degrees. North -> west -> south ->
	 * east. If this material cannot be rotated, the material itself is
	 * returned.
	 * 
	 * @return The rotated material.
	 */
	public abstract LocalMaterialData rotate(int rotateTimes);
	  
	public LocalMaterialData parseWithBiomeAndHeight(boolean biomeConfigsHaveReplacement, ReplaceBlockMatrix replaceBlocks, int y)
	{	
		if (!biomeConfigsHaveReplacement)
		{
			// Don't waste time here, ReplacedBlocks is empty everywhere
			return this;
		}
		return replaceBlocks.replaceBlock(y, this);
	}

	@Override
	public boolean isTag()
	{		
		return false;
	}
	
	@Override
	public String toString()
	{
		return this.replacedText != null ? this.replacedText : getName();
	}
	
	public abstract boolean equals(Object other);
	
	public abstract int hashCode();

	public abstract LocalMaterialData legalOrPersistentLeaves(boolean leaveIllegalLeaves);
}
