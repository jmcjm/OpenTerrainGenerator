package io.github.jmcjm.bte.customobject.resource;

import io.github.jmcjm.bte.config.biome.BiomeResourceBase;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.helpers.StringHelper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class CustomObjectResource extends BiomeResourceBase implements ICustomObjectResource, IObjectNamingResource
{	
	private volatile List<CustomObject> objects;
	private final List<String> objectNames = new ArrayList<>();
	private final boolean namesWritten;

	public CustomObjectResource(BiomeSettings biomeConfig, List<String> args) {
		super(biomeConfig, args);
		this.namesWritten = !args.isEmpty() && !(args.size() == 1 && args.get(0).trim().isEmpty());
		if (!this.namesWritten)
		{
			// Backwards compatibility
			args = new ArrayList<>();
			args.add("UseWorld");
		}
        this.objectNames.addAll(args);
	}
	
	@Override
	public void spawnForChunkDecoration(CustomStructureCache structureCache, IWorldGenRegion worldGenRegion, Random random, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		for (CustomObject object : getObjects(worldGenRegion.getPresetFolderName(), bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker))
		{
			if(object != null) // if null then BO2/BO3 file could not be found
			{
				object.process(structureCache, worldGenRegion, random);
			}
		}
	}	
	
	private List<CustomObject> getObjects(String presetFolderName, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		List<CustomObject> result = this.objects;
		if (result == null) {
			synchronized (this) {
				result = this.objects;
				if (result == null) {
					result = new ArrayList<>();
					for (String objectName : this.objectNames) {
						CustomObject obj = customObjectManager.getGlobalObjects().getObjectByName(objectName, presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
						if (obj != null) {
							result.add(obj);
						}
					}
					this.objects = List.copyOf(result);
					result = this.objects;
				}
			}
		}
		return result;
	}
	
	@Override
	public synchronized void forgetObjects()
	{
		this.objects = null;
	}

	@Override
	public List<NamedObject> getNamedObjects()
	{
		List<NamedObject> named = new ArrayList<>();
		for (int i = 0; i < this.objectNames.size(); i++)
		{
			named.add(new NamedObject(this.objectNames.get(i), null, i, this.namesWritten ? 1 : 0));
		}
		return named;
	}

	@Override
	public String toString()
	{
		return "CustomObject(" + StringHelper.join(this.objectNames, ",") + ")";
	}
}
