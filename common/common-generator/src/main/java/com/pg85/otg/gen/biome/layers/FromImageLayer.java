package com.pg85.otg.gen.biome.layers;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;

import com.pg85.otg.constants.settings.ImageOrientation;
import com.pg85.otg.gen.biome.layers.type.ParentedLayer;
import com.pg85.otg.gen.biome.layers.util.LayerSampleContext;
import com.pg85.otg.interfaces.ILayerSampler;
import com.pg85.otg.interfaces.ILogger;
import com.pg85.otg.config.settings.preset.ImageSettings;
import com.pg85.otg.util.logging.LogCategory;

public class FromImageLayer implements ParentedLayer
{
	/** The picture as biome ids, shared by the layer stacks of all threads. */
	static final class BiomeMap
	{
		// A colour no biome has; a short per pixel halves the memory of an int.
		static final short NO_BIOME = -1;

		private final short[] biomes;
		private final int imageWidth;
		private final int imageHeight;
		private final ImageOrientation orientation;

		private BiomeMap(short[] biomes, int imageWidth, int imageHeight, ImageOrientation orientation)
		{
			this.biomes = biomes;
			this.imageWidth = imageWidth;
			this.imageHeight = imageHeight;
			this.orientation = orientation;
		}

		static BiomeMap read(File image, Map<Integer, Integer> biomeColorMap, ImageOrientation orientation, ILogger logger)
		{
			final BufferedImage map;
			try
			{
				map = ImageIO.read(image);
			} catch (IOException e) {
				logger.fatal(LogCategory.CONFIGS, "FromImageLayer could not read {}: {}", image.getAbsolutePath(), e.getMessage());
				throw new RuntimeException("FromImageLayer could not read " + image.getAbsolutePath(), e);
			}
			if (map == null)
			{
				logger.fatal(LogCategory.CONFIGS, "FromImageLayer could not read {}: not an image Java can decode", image.getAbsolutePath());
				throw new RuntimeException("FromImageLayer could not read " + image.getAbsolutePath() + ": not an image Java can decode");
			}

			int width = map.getWidth();
			int height = map.getHeight();
			short[] biomes = new short[height * width];
			int[] row = new int[width];
			for (int z = 0; z < height; z++)
			{
				map.getRGB(0, z, width, 1, row, 0, width);
				for (int x = 0; x < width; x++)
				{
					Integer biomeId = biomeColorMap.get(row[x] & 0x00FFFFFF);
					biomes[z * width + x] = biomeId != null ? (short) biomeId.intValue() : NO_BIOME;
				}
			}
			return new BiomeMap(biomes, width, height, orientation);
		}

		int width()
		{
			return this.orientation == ImageOrientation.West || this.orientation == ImageOrientation.East ? this.imageHeight : this.imageWidth;
		}

		int height()
		{
			return this.orientation == ImageOrientation.West || this.orientation == ImageOrientation.East ? this.imageWidth : this.imageHeight;
		}

		/** The picture is turned here, at read time, so no turned copy is kept. */
		int get(int mapX, int mapZ)
		{
			int x, z;
			switch (this.orientation)
			{
				case South:
					x = this.imageWidth - 1 - mapX;
					z = this.imageHeight - 1 - mapZ;
					break;
				case West:
					x = mapZ;
					z = this.imageHeight - 1 - mapX;
					break;
				case East:
					x = this.imageWidth - 1 - mapZ;
					z = mapX;
					break;
				default:
					x = mapX;
					z = mapZ;
					break;
			}
			return this.biomes[z * this.imageWidth + x];
		}
	}

	private static final ConcurrentHashMap<File, BiomeMap> CACHE = new ConcurrentHashMap<>();

	private final ImageSettings imageSettings;
	private final BiomeMap map;
	private final int mapWidth;
	private final int mapHeight;
	private final int fillBiome;

	FromImageLayer(BiomeLayerData data, ILogger logger)
	{
		this.imageSettings = data.imageSettings;
		this.fillBiome = data.imageFillBiome;
		File image = new File(data.presetDir.toFile(), this.imageSettings.getImageFile());
		this.map = CACHE.computeIfAbsent(image, file -> BiomeMap.read(file, data.biomeColorMap, this.imageSettings.getImageOrientation(), logger));
		this.mapWidth = this.map.width();
		this.mapHeight = this.map.height();
	}

	@Override
	public int sample(LayerSampleContext<?> context, ILayerSampler parent, int x, int z)
	{
		int mapX = x - this.imageSettings.getImageXOffset();
		int mapZ = z - this.imageSettings.getImageZOffset();
		int biome = BiomeMap.NO_BIOME;
		switch (this.imageSettings.getImageMode())
		{
			case Repeat:
				biome = this.map.get(Math.floorMod(mapX, this.mapWidth), Math.floorMod(mapZ, this.mapHeight));
				break;
			case Mirror:
				biome = this.map.get(mirror(mapX, this.mapWidth), mirror(mapZ, this.mapHeight));
				break;
			case ContinueNormal:
				if (inside(mapX, mapZ))
				{
					biome = this.map.get(mapX, mapZ);
				}
				if (biome == BiomeMap.NO_BIOME && parent != null)
				{
					return parent.sample(x, z);
				}
				break;
			case FillEmpty:
				if (inside(mapX, mapZ))
				{
					biome = this.map.get(mapX, mapZ);
				}
				break;
		}
		return biome == BiomeMap.NO_BIOME ? this.fillBiome : biome;
	}

	private boolean inside(int mapX, int mapZ)
	{
		return mapX >= 0 && mapX < this.mapWidth && mapZ >= 0 && mapZ < this.mapHeight;
	}

	private static int mirror(int position, int size)
	{
		int doubled = Math.floorMod(position, 2 * size);
		return doubled < size ? doubled : 2 * size - 1 - doubled;
	}
}
