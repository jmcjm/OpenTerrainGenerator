package io.github.jmcjm.bte.customobject.bofunctions;

import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFile;
import io.github.jmcjm.bte.customobject.config.CustomObjectConfigFunction;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IEntityFunction;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.nbt.NamedBinaryTag;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.io.*;
import java.util.List;

/**
 * Represents an entity in a BO3.
 */
public abstract class EntityFunction<T extends CustomObjectConfigFile> extends CustomObjectConfigFunction<T> implements IEntityFunction
{
	public int y;
	public String name = "";
	public int groupSize = 1;
	public String nameTagOrNBTFileName = "";
	public String originalNameTagOrNBTFileName = "";
	public String resourceLocation = "";
	public NamedBinaryTag namedBinaryTag = null;
	public int rotation = 0;
	private String metaDataTag;

	@Override
	public double getX()
	{
		return this.x;
	}
	@Override
	public int getY()
	{
		return this.y;
	}
	@Override
	public double getZ()
	{
		return this.z;
	}
	@Override
	public int getGroupSize()
	{
		return this.groupSize;
	}
	@Override
	public String getNameTagOrNBTFileName()
	{
		return this.nameTagOrNBTFileName;
	}
	@Override
	public String getResourceLocation()
	{
		return this.resourceLocation;
	}
	@Override
	public NamedBinaryTag getNBTTag()
	{
		return this.namedBinaryTag;
	}
	@Override
	public int getRotation()
	{
		return this.rotation;
	}

	@Override
	public void load(List<String> args,  IMaterialReader materialReader) throws InvalidConfigException
	{
		assureSize(5, args);
		// Those limits are arbitrary, LocalWorld.setBlock will limit it
		// correctly based on what chunks can be accessed
		this.x = readInt(args.get(0), -100, 100);
		this.y = readInt(args.get(1), -1000, 1000);
		this.z = readInt(args.get(2), -100, 100);
		processEntityName(args.get(3));
		this.groupSize = readInt(args.get(4), 0, Integer.MAX_VALUE);

		if(args.size() > 5)
		{
			processNameTagOrFileName(args.get(5));
		}
	}

	public void processEntityName(String name)
	{
		// Kept as written: the platform resolves it against the game's registry and BTE's old names when
		// spawning, so writing the object back never turns a current id into an old one.
		if (name == null)
		{
			return;
		}
		this.resourceLocation = name.trim();
		this.name = this.resourceLocation.substring(this.resourceLocation.indexOf(':') + 1);
	}

	public void processNameTagOrFileName(String s)
	{
		this.originalNameTagOrNBTFileName = s;

		if(this.originalNameTagOrNBTFileName != null && this.originalNameTagOrNBTFileName.toLowerCase().trim().endsWith(".txt"))
		{
			this.nameTagOrNBTFileName = getHolder().getFile().getParentFile().getAbsolutePath() + File.separator + this.originalNameTagOrNBTFileName;
		}
		else if(this.originalNameTagOrNBTFileName != null && this.originalNameTagOrNBTFileName.toLowerCase().trim().endsWith(".nbt"))
		{
			this.nameTagOrNBTFileName = getHolder().getFile().getParentFile().getAbsolutePath() + File.separator + this.originalNameTagOrNBTFileName;
			if (this.namedBinaryTag == null)
			{
				// load NBT data from .nbt file
				try {
					FileInputStream stream = new FileInputStream(this.nameTagOrNBTFileName);
					this.namedBinaryTag = NamedBinaryTag.readFrom(stream, true);
				} catch (FileNotFoundException e) {
					BTELog.error(LogCategory.CUSTOM_OBJECTS, "Could not find file: {}", this.nameTagOrNBTFileName);
					// Set it to null so we don't go looking for this later
					this.nameTagOrNBTFileName = null;
				} catch (IOException e) {
					BTELog.warn(LogCategory.CUSTOM_OBJECTS, "Failed to read NBT for entity function: {}", e.getMessage());
				}
			}
		} else {
			// It's a name tag
			this.nameTagOrNBTFileName = this.originalNameTagOrNBTFileName;
		}
	}

	@Override
	public String makeString()
	{
		return "Entity(" + x + ',' + y + ',' + z + ',' + this.resourceLocation + ',' + this.groupSize + (this.originalNameTagOrNBTFileName != null && !this.originalNameTagOrNBTFileName.isEmpty() ? ',' + this.originalNameTagOrNBTFileName : "") + ')';
	}

	public String getMetaData()
	{
		if(this.nameTagOrNBTFileName != null && !this.nameTagOrNBTFileName.isEmpty() && this.metaDataTag == null)
		{
			File metaDataFile = new File(this.nameTagOrNBTFileName);
			StringBuilder stringbuilder = new StringBuilder();
			if(metaDataFile.exists())
			{
				try {
                    try (BufferedReader reader = new BufferedReader(new FileReader(metaDataFile))) {
                        String line = reader.readLine();

                        while (line != null) {
                            stringbuilder.append(line);
                            //sb.append(System.lineSeparator());
                            line = reader.readLine();
                        }
                    }
				} catch (IOException e1) {
					BTELog.warn(LogCategory.CUSTOM_OBJECTS, "Failed to read NBT file for entity function: {}", e1.getMessage());
				}
			}

			this.metaDataTag = stringbuilder.toString();
		}
		return this.metaDataTag;
	}

	@Override
	public boolean isAnalogousTo(CustomObjectConfigFunction<T> other)
	{
		if(!getClass().equals(other.getClass()))
		{
			return false;
		}
		EntityFunction<T> block = (EntityFunction<T>) other;
		return block.x == this.x && block.y == this.y && block.z == this.z && block.resourceLocation.equalsIgnoreCase(this.resourceLocation) && block.groupSize == this.groupSize && block.originalNameTagOrNBTFileName.equalsIgnoreCase(this.originalNameTagOrNBTFileName);
	}

	public abstract EntityFunction<T> createNewInstance();
}
