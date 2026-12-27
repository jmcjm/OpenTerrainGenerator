package io.github.jmcjm.bte.customobject.resource;

import io.github.jmcjm.bte.config.biome.BiomeResourceBase;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.ICustomObjectManager;
import io.github.jmcjm.bte.interfaces.ICustomObjectResourcesManager;
import io.github.jmcjm.bte.interfaces.ICustomStructureGen;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;
import io.github.jmcjm.bte.util.gen.BTEWorldInfo;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;


public class CustomStructureResource extends BiomeResourceBase implements ICustomStructureResource, ICustomStructureGen, IObjectNamingResource
{
	private final List<Double> objectChances;
	public final List<String> objectNames;

	public CustomStructureResource(BiomeSettings biomeConfig, List<String> args) throws InvalidConfigException
	{
		super(biomeConfig, args);
		this.objectNames = new ArrayList<>();
		this.objectChances = new ArrayList<>();
		for (int i = 0; i < args.size() - 1; i += 2)
		{
			this.objectNames.add(args.get(i));
			this.objectChances.add(readRarity(args.get(i + 1)));
		}
		biomeConfig.setStructureGen(this);
	}

	@Override
	public Double getObjectChance(int i)
	{
		return this.objectChances.size() < i + 1 ? null : this.objectChances.get(i);
	}
	
	@Override
	public String getObjectName(int i)
	{
		return this.objectNames.size() < i + 1 ? null : this.objectNames.get(i);
	}

	@Override
	public String[] getObjectNames() {
		return objectNames.toArray(new String[0]);
	}

	@Override
	public Double[] getObjectChances() {
		return objectChances.toArray(new Double[0]);
	}

	@Override
	public boolean isEmpty()
	{
		return this.objectNames.isEmpty();
	}
	
	@Override
	public List<IStructuredCustomObject> getObjects(String presetFolderName, Path bteRootFolder,  ICustomObjectManager customObjectManager, IMaterialReader materialReader, ICustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		List<IStructuredCustomObject> objects = new ArrayList<>();
		if(!this.objectNames.isEmpty())
		{
            for (String objectName : this.objectNames) {
                // TODO: Refactor this so we don't have to cast CustomObjectManager/CustomObjectResourcesManager :(
                // TODO: Remove any dependency on common-customobjects, interfaces only?
                CustomObject object = ((CustomObjectManager) customObjectManager)
					 .getGlobalObjects()
					 .getObjectByName(
						 objectName,
						 presetFolderName,
						 bteRootFolder,
						 (CustomObjectManager) customObjectManager,
						 materialReader,
						 (CustomObjectResourcesManager) manager,
						 modLoadedChecker
					 );
                objects.add((StructuredCustomObject) object);
            }
		}
		return objects;
	}	
	
	@Override
	public List<NamedObject> getNamedObjects()
	{
		List<NamedObject> named = new ArrayList<>();
		for (int i = 0; i < this.objectNames.size(); i++)
		{
			named.add(new NamedObject(this.objectNames.get(i), this.objectChances.get(i), 2 * i, 2));
		}
		return named;
	}

	@Override
	public String toString()
	{
		if (objectNames.isEmpty())
		{
			return "CustomStructure()";
		}
		StringBuilder output = new StringBuilder("CustomStructure(" + objectNames.get(0) + "," + objectChances.get(0));
		for (int i = 1; i < objectNames.size(); i++)
		{
			output.append(",").append(objectNames.get(i)).append(",").append(objectChances.get(i));
		}
		return output + ")";
	}
}
