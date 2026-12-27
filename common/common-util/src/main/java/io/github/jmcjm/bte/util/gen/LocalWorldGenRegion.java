package io.github.jmcjm.bte.util.gen;

import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.interfaces.IPluginConfig;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import lombok.Getter;

// TODO: Split up worldgenregion into separate classes, one for decoration/worldgen, one for non-worldgen.
public abstract class LocalWorldGenRegion implements IWorldGenRegion
{
	@Getter
	protected final String presetFolderName;
	@Getter
	private final IPluginConfig pluginConfig;
	@Getter
	private final DimensionPresetSettings config;
	protected final DecorationBiomeCache decorationBiomeCache;
	@Getter
	protected final DecorationArea decorationArea;

	/** Creates a LocalChunkAccess to be used during chunk decoration */
	protected LocalWorldGenRegion(String presetFolderName, IPluginConfig pluginConfig, DimensionPresetSettings config, int chunkPosX, int chunkPosZ, ICachedBiomeProvider cachedBiomeProvider)
	{
		this.presetFolderName = presetFolderName;
		this.pluginConfig = pluginConfig;
		this.config = config;
		this.decorationArea = new DecorationArea(ChunkCoordinate.fromChunkCoords(chunkPosX, chunkPosZ));
		this.decorationBiomeCache = new DecorationBiomeCache(chunkPosX, chunkPosZ, cachedBiomeProvider);
	}
}
