package io.github.jmcjm.bte.gen.surface;

import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.ISurfaceGeneratorNoiseProvider;
import io.github.jmcjm.bte.util.gen.ChunkBuffer;
import io.github.jmcjm.bte.util.gen.GeneratingChunk;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MultipleLayersSurfaceGenerator extends SimpleSurfaceGenerator
{
	// Must be sorted based on the noise field
	protected List<MultipleLayersSurfaceGeneratorLayer> layers;

	protected MultipleLayersSurfaceGenerator() { }
	
	public MultipleLayersSurfaceGenerator(String[] args, IMaterialReader materialReader) throws InvalidConfigException
	{
		this.layers = new ArrayList<MultipleLayersSurfaceGeneratorLayer>();
		UnresolvedMaterialException unresolved = null;
		int entryLength;
		for (int i = 0; i < args.length - 2; i += entryLength)
		{
			boolean threeBlocks = !isNumber(args[i + 2]);
			entryLength = threeBlocks ? 4 : 3;
			if(i + entryLength > args.length)
			{
				throw new InvalidConfigException("Surface layer without a noise value: " + String.join(",", args));
			}
			float maxNoise = (float) StringHelper.readDouble(args[i + entryLength - 1], -20, 20);
			try
			{
				LocalMaterialData firstBlock = materialReader.readMaterial(args[i]);
				LocalMaterialData secondBlock = materialReader.readMaterial(args[i + 1]);
				if(threeBlocks)
				{
					this.layers.add(new MultipleLayersSurfaceGeneratorLayer(firstBlock, secondBlock, materialReader.readMaterial(args[i + 2]), maxNoise));
				} else {
					this.layers.add(new MultipleLayersSurfaceGeneratorLayer(firstBlock, firstBlock, secondBlock, maxNoise));
				}
			}
			catch(UnresolvedMaterialException ex)
			{
				// Only this layer is dropped; the setting's text is kept by the settings reader.
				unresolved = ex;
			}
		}
		if(unresolved != null)
		{
			if(this.layers.isEmpty())
			{
				throw unresolved;
			}
			ConfigReadLocation.markSettingUnresolved();
		}
		Collections.sort(layers);
	}

	private static boolean isNumber(String value)
	{
		try
		{
			StringHelper.readDouble(value, -20, 20);
			return true;
		}
		catch(InvalidConfigException ex)
		{
			return false;
		}
	}

	@Override
	public LocalMaterialData getSurfaceBlockAtHeight(ISurfaceGeneratorNoiseProvider noiseProvider, SurfaceSettings surfaceSettings, int xInWorld, int yInWorld, int zInWorld)
	{
		if(this.layers.size() > 0)
		{
			double noise = noiseProvider.getBiomeBlocksNoiseValue(xInWorld, zInWorld);
			for (MultipleLayersSurfaceGeneratorLayer layer : this.layers)
			{
				if (noise <= layer.maxNoise)
				{
					return layer.getSurfaceBlockReplaced(yInWorld, surfaceSettings);
				}
			}
		}
		return surfaceSettings.getSurfaceBlockReplaced(yInWorld);
	}

	@Override
	public LocalMaterialData getGroundBlockAtHeight(ISurfaceGeneratorNoiseProvider noiseProvider, SurfaceSettings surfaceSettings, int xInWorld, int yInWorld, int zInWorld)
	{
		if(this.layers.size() > 0)
		{
			double noise = noiseProvider.getBiomeBlocksNoiseValue(xInWorld, zInWorld);  		
			for (MultipleLayersSurfaceGeneratorLayer layer : this.layers)
			{
				if (noise <= layer.maxNoise)
				{
					return layer.getGroundBlockReplaced(yInWorld, surfaceSettings);
				}
			}
		}
		return surfaceSettings.getGroundBlockReplaced(yInWorld);
	}

	@Override
	public void spawn(long worldSeed, GeneratingChunk generatingChunkInfo, ChunkBuffer chunkBuffer, IBiome biome, int xInWorld, int zInWorld)
	{
		int x = xInWorld & 0xf;
		int z = zInWorld & 0xf;
		if(this.layers.size() > 0)
		{
			double noise = generatingChunkInfo.getNoise(x, z);
			for (MultipleLayersSurfaceGeneratorLayer layer : this.layers)
			{
				if (noise <= layer.maxNoise)
				{
					spawnColumn(worldSeed, layer, generatingChunkInfo, chunkBuffer, biome, xInWorld, zInWorld);
					return;
				}
			}
		}

		// Fall back on normal column
		spawnColumn(worldSeed, null, generatingChunkInfo, chunkBuffer, biome, xInWorld, zInWorld);
	}

	@Override
	public String toString()
	{
		StringBuilder stringBuilder = new StringBuilder();
		for (MultipleLayersSurfaceGeneratorLayer groundLayer : this.layers)
		{
			stringBuilder.append(groundLayer.surfaceBlock);
			stringBuilder.append(',').append(' ');
			stringBuilder.append(groundLayer.underWaterSurfaceBlock);
			stringBuilder.append(',').append(' ');
			stringBuilder.append(groundLayer.groundBlock);
			stringBuilder.append(',').append(' ');
			stringBuilder.append(groundLayer.maxNoise);
			stringBuilder.append(',').append(' ');
		}
		// Delete last ", "
		if(stringBuilder.length() > 0)
		{
			stringBuilder.deleteCharAt(stringBuilder.length() - 2);
		}
		return stringBuilder.toString();
	}
}
