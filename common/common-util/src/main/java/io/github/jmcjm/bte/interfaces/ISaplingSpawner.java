package io.github.jmcjm.bte.interfaces;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.minecraft.SaplingType;

public abstract class ISaplingSpawner extends ConfigFunction<BiomeSettings>
{
	// TODO: Create interfaces for CustomStructureCache/CustomObjectManager so we can properly 
	// abstract out common-customobjects, using casts in ChunkDecorator and for Saplings atm.
	public abstract boolean hasWideTrunk();
	public abstract SaplingType getSaplingType();
	public abstract LocalMaterialData getSaplingMaterial();
}
