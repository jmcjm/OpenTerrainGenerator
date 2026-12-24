package com.pg85.otg.customobject.bofunctions;

import java.util.List;
import java.util.Random;

import com.pg85.otg.customobject.config.CustomObjectConfigFile;
import com.pg85.otg.customobject.config.CustomObjectConfigFunction;
import com.pg85.otg.util.nbt.NBTHelper;
import com.pg85.otg.exceptions.InvalidConfigException;
import com.pg85.otg.interfaces.IMaterialReader;
import com.pg85.otg.interfaces.IWorldGenRegion;
import com.pg85.otg.util.biome.ReplaceBlockMatrix;
import com.pg85.otg.util.nbt.NamedBinaryTag;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.minecraft.BlockNames;

/**
 * Represents a block in a BO3.
 */
public abstract class BlockFunction<T extends CustomObjectConfigFile> extends CustomObjectConfigFunction<T>
{
	public LocalMaterialData material;
	public short y;
	public NamedBinaryTag nbt;
	public String nbtName;

	@Override
	public void load(List<String> args,  IMaterialReader materialReader) throws InvalidConfigException
	{
		assureSize(4, args);
		// Those limits are arbitrary, LocalWorld.setBlock will limit it
		// correctly based on what chunks can be accessed
		x = readInt(args.get(0), -100, 100);
		y = (short) readInt(args.get(1), -1000, 1000);
		z = readInt(args.get(2), -100, 100);

		material = readMaterial(args.get(3), materialReader);
		if(material == null)
		{
			throw new InvalidConfigException("Material \"" + args.get(3) + "\" could not be read.");
		}

		if (args.size() >= 5)
		{
			// Code that converts legacy block ids inside chests - Frank
			nbt = NBTHelper.loadMetadata(args.get(4), getHolder().getFile());
			if (nbt != null)
			{
				if (nbt.getTag("Items") != null) {
					for (NamedBinaryTag item : (NamedBinaryTag[]) nbt.getTag("Items").getValue()) {
						if (item.getTag("id").getType() == NamedBinaryTag.Type.TAG_Short) {
							short val = (short)item.getTag("id").getValue();
							item.removeSubTag(item.getTag("id"));
							NamedBinaryTag[] newItemValue = new NamedBinaryTag[((NamedBinaryTag[])item.getValue()).length + 1];
							System.arraycopy(item.getValue(), 0, newItemValue, 0, newItemValue.length - 1);
							String strVal = "minecraft:" + BlockNames.blockNameFromLegacyBlockId(val);
							newItemValue[newItemValue.length-2] = new NamedBinaryTag(NamedBinaryTag.Type.TAG_String, "id", strVal);
							newItemValue[newItemValue.length-1] = new NamedBinaryTag(NamedBinaryTag.Type.TAG_End, "", null);
							item.setValue(newItemValue);
						}
					}
				}

				if (nbt.getTag("SkullType") != null) {
					byte val = (byte)nbt.getTag("SkullType").getValue();
					switch ((int)val) {
						case 1:
							this.material = derivedOr(materialReader, "minecraft:wither_skeleton_skull", this.material);
							break;
						case 2:
							this.material = derivedOr(materialReader, "minecraft:zombie_head", this.material);
							break;
						case 3:
							this.material = derivedOr(materialReader, "minecraft:player_head", this.material);
							break;
						case 4:
							this.material = derivedOr(materialReader, "minecraft:creeper_head", this.material);
							break;
						case 5:
							this.material = derivedOr(materialReader, "minecraft:dragon_head", this.material);
							break;
						default:
							this.material = derivedOr(materialReader, "minecraft:skeleton_skull", this.material);
					}
				}

				if (nbt.getTag("Item") != null) {
					if (nbt.getTag("Item").getType() == NamedBinaryTag.Type.TAG_String) {
						String val = (String) nbt.getTag("Item").getValue();
						String[]vals = val.split(":");
						this.material = derivedOr(materialReader, "minecraft:potted_" + (vals.length > 1 ? vals[1] : val), this.material);
					} else if (nbt.getTag("Item").getType() == NamedBinaryTag.Type.TAG_Int) {
						LocalMaterialData content = materialReader.readDerivedMaterial(Integer.toString((int)nbt.getTag("Item").getValue()));
						String val = content != null ? content.getName() : "";
						if (val.split(":").length > 1) {
							this.material = derivedOr(materialReader, "minecraft:potted_" + val.split(":")[1], this.material);
						} else {
							this.material = derivedOr(materialReader, "minecraft:potted_" + val, this.material);
						}
					}
				}

				nbtName = args.get(4);
			}

		}
	}

	/**
	 * The block a 1.12 flower pot or skull with this content becomes; the block written in the line when OTG
	 * has no block for that content.
	 */
	protected static LocalMaterialData derivedOr(IMaterialReader materialReader, String id, LocalMaterialData written)
	{
		LocalMaterialData derived = materialReader.readDerivedMaterial(id);
		return derived != null ? derived : written;
	}

	@Override
	public String makeString()
	{
		String start = "B(" + x + ',' + y + ',' + z + ',' + material;
		if (nbt != null)
		{
			start += ',' + nbtName;
		}
		return start + ')';
	}

	public abstract void spawn(IWorldGenRegion worldGenRegion, Random random, int x, int y, int z);
	
	public abstract void spawn(IWorldGenRegion worldGenRegion, Random random, int x, int y, int z, ReplaceBlockMatrix replaceBlocks);
	
	@Override
	public boolean isAnalogousTo(CustomObjectConfigFunction<T> other)
	{
		if (!getClass().equals(other.getClass()))
		{
			return false;
		}
		BlockFunction<T> block = (BlockFunction<T>) other;
		return block.x == x && block.y == y && block.z == z;
	}
}
