package io.github.jmcjm.bte.customobject.creator;

import io.github.jmcjm.bte.customobject.bo3.bo3function.BO3BlockFunction;
import io.github.jmcjm.bte.customobject.bo4.bo4function.BO4BlockFunction;
import io.github.jmcjm.bte.customobject.util.Corner;
import io.github.jmcjm.bte.customobject.bofunctions.BlockFunction;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.nbt.LocalNBTHelper;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Extractor
{
	public static List<BlockFunction<?>> getBlockFunctions
		(ObjectType type, Corner min, Corner max, Corner center, LocalWorldGenRegion localWorld,
		 LocalNBTHelper nbtHelper, boolean includeAir, boolean leaveIllegalLeaves, String objectName, File objectFolder, List<LocalMaterialData> excludes)
	{
		File nbtFolder = new File(objectFolder, objectName);
		ArrayList<BlockFunction<?>> blocks = new ArrayList<>();

		for (int x = min.x(); x <= max.x(); x++)
		{
			for (int z = min.z(); z <= max.z(); z++)
			{
				for (int y = min.y(); y <= max.y(); y++)
				{
					LocalMaterialData materialData = localWorld.getMaterial(x, y, z);
					boolean stop = false;
					for (LocalMaterialData exclude : excludes) {
						if (exclude.matches(materialData)) {
							stop = true;
							break;
						}
					}

					if (stop || materialData == null
						|| materialData.isMaterial(LocalMaterials.STRUCTURE_VOID)
						|| materialData.isMaterial(LocalMaterials.STRUCTURE_BLOCK)
						|| (!includeAir && materialData.isAir()))
					{
						continue;
					}

					if (materialData.isLeaves())
					{
						materialData = materialData.legalOrPersistentLeaves(leaveIllegalLeaves);
					}

					BlockFunction<?> block = switch (type) {
                        case BO3 -> new BO3BlockFunction();
                        case BO4 -> new BO4BlockFunction();
                        default -> throw new RuntimeException("Tried to make BlockFunctions for a BO2");
                    };
                    block.material = materialData;
					block.nbt = null;
					block.nbtName = "";
					block.x = x - center.x();
					block.y = (short) (y - center.y());
					block.z = z - center.z();

					NamedBinaryTag nbt = nbtHelper.getNBTFromLocation(localWorld, x, y, z);
					if (nbt != null)
					{
						try
						{
							if (!nbtFolder.exists()) nbtFolder.mkdirs();
							String tileName = getTileEntityName(nbt);
							String nbtName = objectName + "/" + tileName + "_" + block.x + "_" + block.y + "_" + block.z + ".nbt";
							block.nbt = nbt;
							block.nbtName = nbtName;
							File nbtFile = new File(objectFolder, nbtName);
							nbtFile.delete(); // Make sure there is no leftover file here from before
							nbtFile.createNewFile(); // Make the new file
							FileOutputStream stream = new FileOutputStream(nbtFile);
							nbt.writeTo(stream); // Write the new file to disk
							stream.flush();
							stream.close();
						}
						catch (IOException e)
						{
							BTELog.warn(LogCategory.CUSTOM_OBJECTS, "Failed to read block entity NBT: {}", e.getMessage());
						}
					}
					blocks.add(block);
				}
			}
		}
		return blocks;
	}

	public static String getTileEntityName(NamedBinaryTag tag)
	{
		NamedBinaryTag idTag = tag.getTag("id");
		if (idTag != null)
		{
			String name = (String) idTag.getValue();

			return name.replace("minecraft:", "").replace(':', '_');
		}
		return "Unknown";
	}
}
