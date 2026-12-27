package io.github.jmcjm.bte.customobject.resource;

import io.github.jmcjm.bte.config.biome.BiomeResourceBase;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class TreeResource extends BiomeResourceBase implements ICustomObjectResource, IObjectNamingResource
{
	private final int frequency;
	private final List<Integer> treeChances;
	private final List<String> treeNames;
	private CustomObject[] treeObjects;
	private int[] treeObjectMinChances;
	private int[] treeObjectMaxChances;
	private volatile boolean treesLoaded = false;
	private final boolean useExtendedParams;
	private final int maxSpawn;
	private final MaterialSet sourceBlocks;

	public TreeResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
	{
		super(biomeConfig, args);
		assureSize(3, args);

		this.frequency = readInt(args.get(0), 1, 100);
		this.treeNames = new ArrayList<>();
		this.treeChances = new ArrayList<>();

		// If there is a boolean parameter "true" after source blocks, read extended parameters (maxSpawn)
		boolean useExtendedParams = false;
		int maxSpawn = 0;
		if(args.size() >= 2 && args.get(args.size() - 2).toLowerCase().trim().equals("true"))
		{
			try
			{
				maxSpawn = readInt(args.get(args.size() - 1), 0, Integer.MAX_VALUE);
				// Remove the extended parameters so materials can be read as usual
				args = args.subList(0, args.size() - 2);
				useExtendedParams = true;
			}
			catch (InvalidConfigException ignored) { /* Extended params not present, using defaults */ }
		}
		this.useExtendedParams = useExtendedParams;
		this.maxSpawn = maxSpawn;

		int treeDefEnd = findTreeDefinitionEnd(args);

		for (int i = 1; i < treeDefEnd; i += 2)
		{
			this.treeNames.add(args.get(i));
			this.treeChances.add(readInt(args.get(i + 1), 1, 100));
		}

		if (treeDefEnd < args.size()) {
			this.sourceBlocks = readMaterials(args, treeDefEnd);
		} else {
			this.sourceBlocks = null; // Will use defaults in TreeObject
		}
	}

	public int getFrequency()
	{
		return this.frequency;
	}

	@Override
	public synchronized void forgetObjects()
	{
		this.treesLoaded = false;
	}

	@Override
	public List<NamedObject> getNamedObjects()
	{
		List<NamedObject> named = new ArrayList<>();
		for (int i = 0; i < this.treeNames.size(); i++)
		{
			// The name may carry a height range: Name(MinHeight=60;MaxHeight=90)
			String name = this.treeNames.get(i).split("\\(")[0];
			named.add(new NamedObject(name, (double) this.treeChances.get(i), 1 + 2 * i, 2));
		}
		return named;
	}

	/** Index of the first source block arg; the args before it are (treeName, chance) pairs with chance 1-100. */
	private int findTreeDefinitionEnd(List<String> args) {
		// Start from index 1 (index 0 is frequency)
		for (int i = 1; i < args.size(); i += 2) {
			if (i + 1 >= args.size()) {
				// Odd number of remaining args - must be source blocks
				return i;
			}
			try {
				int chance = Integer.parseInt(args.get(i + 1).trim());
				if (chance < 1 || chance > 100) {
					return i;
				}
			} catch (NumberFormatException e) {
				return i;
			}
		}
		return args.size();
	}

	@Override
	public void spawnForChunkDecoration(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, Random random, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		if(!this.treesLoaded)
		{
			loadTrees(worldGenRegion.getPresetFolderName(), bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
		}

		int x;
		int z;
		CustomObject tree;
		int spawned = 0;
		for (int i = 0; i < this.frequency; i++)
		{
			for (int treeNumber = 0; treeNumber < this.treeNames.size(); treeNumber++)
			{
				if (random.nextInt(100) < this.treeChances.get(treeNumber))
				{
					x = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinX() + random.nextInt(Constants.CHUNK_SIZE);
					z = worldGenRegion.getDecorationArea().getChunkBeingDecoratedMinZ() + random.nextInt(Constants.CHUNK_SIZE);

					tree = this.treeObjects[treeNumber];
					// Min/Max == -1 means use bo2/bo3 internal min/max height, otherwise use the optional min/max height defined with Tree()
					if(tree != null) {
						boolean success = tree.spawnAsTree(structureCache, worldGenRegion,
								random, x, z, this.treeObjectMinChances[treeNumber], this.treeObjectMaxChances[treeNumber], this.sourceBlocks);
						if (success) {
							spawned++;
							break;
						}
					}
				}
			}
			if(this.maxSpawn > 0 && spawned == this.maxSpawn)
			{
				return;
			}
		}
	}

	// TODO: Could this cause problems for developer mode / flushcache, trees not updating during a session?
	private synchronized void loadTrees(String presetFolderName, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		if(!this.treesLoaded)
		{
			this.treeObjects = new CustomObject[this.treeNames.size()];
			this.treeObjectMinChances = new int[this.treeNames.size()];
			this.treeObjectMaxChances = new int[this.treeNames.size()];

			String treeName;
			CustomObject tree;
			int minHeight;
			int maxHeight;
			String[] params;
			String sMinHeight;
			String sMaxHeight;
			for (int treeNumber = 0; treeNumber < this.treeNames.size(); treeNumber++)
			{
				treeName = this.treeNames.get(treeNumber);
                minHeight = -1;
				maxHeight = -1;

				this.treeObjectMinChances[treeNumber] = minHeight;
				this.treeObjectMaxChances[treeNumber] = maxHeight;

				if(treeName.contains("("))
				{
					params = treeName.replace(")", "").split("\\(");
					treeName = params[0];
					tree = customObjectManager.getGlobalObjects().getObjectByName(treeName, presetFolderName, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
					this.treeObjects[treeNumber] = tree;
					if(tree == null)
					{
						BTELog.error(LogCategory.CUSTOM_OBJECTS, "Error: Could not find BO3 for Tree, BO3: {}", this.treeNames.get(treeNumber));
						continue;
					}

					params = params[1].split(";");
					sMinHeight = params[0].toLowerCase().replace("minheight=", "");
					sMaxHeight = params[1].toLowerCase().replace("maxheight=", "");
					try
					{
						minHeight = Integer.parseInt(sMinHeight);
						maxHeight = Integer.parseInt(sMaxHeight);
						this.treeObjectMinChances[treeNumber] = minHeight;
						this.treeObjectMaxChances[treeNumber] = maxHeight;
					} catch(NumberFormatException ignored) { /* Not a number, treating as tree name */ }
				} else {
					tree = customObjectManager.getGlobalObjects().getObjectByName(treeName, presetFolderName, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
					this.treeObjects[treeNumber] = tree;
					if(tree == null)
					{
						BTELog.error(LogCategory.CUSTOM_OBJECTS, "Error: Could not find BO3 for Tree, BO3: {}", this.treeNames.get(treeNumber));
						continue;
					}
				}
			}
			// Raised last: another thread that decorates a chunk must not see half a list.
			this.treesLoaded = true;
		}
	}

	@Override
	public String toString()
	{
		StringBuilder output = new StringBuilder("Tree(" + this.frequency);
		for (int i = 0; i < this.treeNames.size(); i++)
		{
			output.append(",").append(this.treeNames.get(i)).append(",").append(this.treeChances.get(i));
		}
		if(this.sourceBlocks != null)
		{
			output.append(makeMaterials(this.sourceBlocks));
		}
		if(this.useExtendedParams)
		{
			output.append(",true,").append(this.maxSpawn);
		}
		return output + ")";
	}
}
