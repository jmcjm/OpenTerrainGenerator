package io.github.jmcjm.bte.interfaces;

import java.nio.file.Path;
import java.util.List;

public interface ICustomStructureGen
{
	List<IStructuredCustomObject> getObjects(String presetFolderName, Path bteRootFolder, ICustomObjectManager customObjectManager, IMaterialReader materialReader, ICustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker);
	Double getObjectChance(int i);
	String getObjectName(int i);
	String[] getObjectNames();
	Double[] getObjectChances();
	boolean isEmpty();
}
