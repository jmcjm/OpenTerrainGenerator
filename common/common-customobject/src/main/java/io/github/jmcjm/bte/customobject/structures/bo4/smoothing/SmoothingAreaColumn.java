package io.github.jmcjm.bte.customobject.structures.bo4.smoothing;

import java.util.ArrayList;

import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.customobject.bo4.BO4Config;
import io.github.jmcjm.bte.customobject.structures.bo4.smoothing.SmoothingAreaBlock.enumSmoothingBlockType;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterials;

class SmoothingAreaColumn
{
	private final int x;
	private final int z;
	private final ArrayList<SmoothingAreaBlock> blocks = new ArrayList<>();
	private SmoothingAreaBlock highestFillingBlock = null;
	private SmoothingAreaBlock lowestCuttingBlock = null;

	SmoothingAreaColumn(int x, int z)
	{
		this.x = x;
		this.z = z;
	}

	void addBlock(SmoothingAreaBlock block)
	{
		this.blocks.add(block);
	}

	void processBlocks(IWorldGenRegion worldGenRegion, BO4Config bo4Config,  IMaterialReader materialReader)
	{
		if(this.highestFillingBlock == null && this.lowestCuttingBlock == null)
		{
			// For each column, make sure there is only one cutting line (the lowest cutting block in the column)
			// and one filling line (the highest filling block in the column).
			for(SmoothingAreaBlock block : this.blocks)
			{
				if(block.smoothingBlockType == enumSmoothingBlockType.FILLING && (this.highestFillingBlock == null || this.highestFillingBlock.y < block.y))
				{
					this.highestFillingBlock = block;
				}
				if(block.smoothingBlockType == enumSmoothingBlockType.CUTTING && (this.lowestCuttingBlock == null || this.lowestCuttingBlock.y > block.y))
				{
					this.lowestCuttingBlock = block;
				}
			}

			// Make sure no cutting line spawns below a filling line (fill overrides cut),
			if(
				this.highestFillingBlock != null && this.lowestCuttingBlock != null &&
				this.lowestCuttingBlock.y > this.highestFillingBlock.y
			)
			{
				// TODO: Won't this still cause wonky results for branches with smoothing areas
				// attached at different heights that overlap?
				this.lowestCuttingBlock.y = this.highestFillingBlock.y;
			}

			// TODO: When using SmoothStartTop:true, if a smoothing line is underneath a bo4 block, we can
			// cancel spawning the rest of the line since we know we won't need it.
		}
		spawn(worldGenRegion, bo4Config,  materialReader);
	}

	private void spawn(IWorldGenRegion worldGenRegion, BO4Config bo4Config,  IMaterialReader materialReader)
	{
		BiomeSettings biomeConfig = worldGenRegion.getBiomeConfigForDecoration(this.x, this.z);

		LocalMaterialData replaceAboveMaterial = null;
		LocalMaterialData smoothingSurfaceBlock = null;
		LocalMaterialData smoothingGroundBlock = null;
		try (BlockFallbacks.Scope ignored = bo4Config.blockFallbacks.enter())
		{
			if(bo4Config.replaceAbove != null && !bo4Config.replaceAbove.trim().isEmpty())
			{
				replaceAboveMaterial = materialReader.readDerivedMaterial(bo4Config.replaceAbove);
			}
			if(bo4Config.smoothingSurfaceBlock != null && !bo4Config.smoothingSurfaceBlock.trim().isEmpty())
			{
				smoothingSurfaceBlock = materialReader.readDerivedMaterial(bo4Config.smoothingSurfaceBlock);
			}
			if(bo4Config.smoothingGroundBlock != null && !bo4Config.smoothingGroundBlock.trim().isEmpty())
			{
				smoothingGroundBlock = materialReader.readDerivedMaterial(bo4Config.smoothingGroundBlock);
			}
		}
		boolean needsReplaceBlocks;
		LocalMaterialData surfaceBlock;
		LocalMaterialData groundBlock;
		LocalMaterialData blockAbove;

		int highestBlockInWorld = -1;
		// If there is a filling block in this column, fill below and replace above.
		// If there is a cutting block and no filling block in this column, replace above.
		if(this.lowestCuttingBlock != null && this.highestFillingBlock == null)
		{
			// ReplaceAbove
			// Should be AIR, WATER or none
			if(replaceAboveMaterial != null)
			{
                highestBlockInWorld = worldGenRegion.getHighestBlockYAt(this.x, this.z, true, false, true, true, true);

                for(int y = highestBlockInWorld; y > this.lowestCuttingBlock.y; y--)
				{
					if(y > 0)
					{
						worldGenRegion.setBlock(this.x, y, this.z, replaceAboveMaterial);
					}
				}

				// Set the new top block to surface block
				if(highestBlockInWorld > this.lowestCuttingBlock.y && this.lowestCuttingBlock.y > 0)
				{
					// Place the surface block
                    needsReplaceBlocks = bo4Config.doReplaceBlocks;
					if(smoothingSurfaceBlock != null && !bo4Config.replaceWithBiomeBlocks)
					{
						surfaceBlock = smoothingSurfaceBlock;
					} else {
						blockAbove = worldGenRegion.getMaterial(this.x, this.lowestCuttingBlock.y + 1, this.z);
						if(blockAbove != null && (blockAbove.isSolid() || blockAbove.isLiquid()))
						{
							surfaceBlock = biomeConfig.getSurfaceSettings().getGroundBlockAtHeight(worldGenRegion, this.x, this.lowestCuttingBlock.y, this.z);
						} else {
							surfaceBlock = biomeConfig.getSurfaceSettings().getSurfaceBlockAtHeight(worldGenRegion, this.x, this.lowestCuttingBlock.y, this.z);
						}
						needsReplaceBlocks = false;
						if(surfaceBlock.isAir())
						{
							if(
								this.lowestCuttingBlock.y < (biomeConfig.getSurfaceSettings().getWaterLevelMax()) &&
								worldGenRegion.getMaterial(this.x, this.lowestCuttingBlock.y, this.z).isAir()
							)
							{
								surfaceBlock = LocalMaterials.WATER;
							} else {
								surfaceBlock = null;
							}
						}
					}
					if(surfaceBlock != null)
					{
						if(needsReplaceBlocks)
						{
							worldGenRegion.setBlock(this.x, this.lowestCuttingBlock.y, this.z, surfaceBlock, biomeConfig.getSurfaceSettings().getReplacedBlocks());
						} else {
							worldGenRegion.setBlock(this.x, this.lowestCuttingBlock.y, this.z, surfaceBlock);
						}
					}
				}
			}
		}
		if(this.highestFillingBlock != null)
		{
			if(highestBlockInWorld == -1)
			{
				highestBlockInWorld = worldGenRegion.getHighestBlockYAt(this.x, this.z, true, false, true, true, true);
			}

			// ReplaceAbove
			// Should be AIR, WATER or none
			if(replaceAboveMaterial != null)
			{
				for(int y = highestBlockInWorld; y > this.highestFillingBlock.y; y--)
				{
					if(y > 0)
					{
						worldGenRegion.setBlock(this.x, y, this.z, replaceAboveMaterial);
					}
				}
			}

			// Place the surface block
            needsReplaceBlocks = bo4Config.doReplaceBlocks;
			if(smoothingSurfaceBlock != null && !bo4Config.replaceWithBiomeBlocks)
			{
				surfaceBlock = smoothingSurfaceBlock;
			} else {

				blockAbove = worldGenRegion.getMaterial(this.x, this.highestFillingBlock.y + 1, this.z);
				if(blockAbove != null && (blockAbove.isSolid() || blockAbove.isLiquid()))
				{
					surfaceBlock = biomeConfig.getSurfaceSettings().getGroundBlockAtHeight(worldGenRegion, this.x, this.highestFillingBlock.y, this.z);
				} else {
					surfaceBlock = biomeConfig.getSurfaceSettings().getSurfaceBlockAtHeight(worldGenRegion, this.x, this.highestFillingBlock.y, this.z);
				}

				needsReplaceBlocks = false;
				if(surfaceBlock.isAir())
				{
					if(
						this.highestFillingBlock.y < biomeConfig.getSurfaceSettings().getWaterLevelMax() &&
						worldGenRegion.getMaterial(this.x, this.highestFillingBlock.y, this.z).isAir()
					)
					{
						surfaceBlock = LocalMaterials.WATER;
					} else {
						surfaceBlock = null;
					}
				}
			}
			if(surfaceBlock != null)
			{
				if(this.highestFillingBlock.y > 0)
				{
					if(needsReplaceBlocks)
					{
						worldGenRegion.setBlock(this.x, this.highestFillingBlock.y, this.z, surfaceBlock, biomeConfig.getSurfaceSettings().getReplacedBlocks());
					} else {
						worldGenRegion.setBlock(this.x, this.highestFillingBlock.y, this.z, surfaceBlock);
					}
				}
			}

			// ReplaceBelow
			if(smoothingGroundBlock != null && !bo4Config.replaceWithBiomeBlocks)
			{
				for(int y = this.highestFillingBlock.y - 1; y >= highestBlockInWorld; y--)
				{
					if(y > 0)
					{
						groundBlock = smoothingGroundBlock;
						needsReplaceBlocks = bo4Config.doReplaceBlocks;
						if(groundBlock.isAir())
						{
							if(y < biomeConfig.getSurfaceSettings().getWaterLevelMax())
							{
								groundBlock = LocalMaterials.WATER;
								needsReplaceBlocks = false;
							}
						}
						if(needsReplaceBlocks)
						{
							worldGenRegion.setBlock(this.x, y, this.z, groundBlock, biomeConfig.getSurfaceSettings().getReplacedBlocks());
						} else {
							worldGenRegion.setBlock(this.x, y, this.z, groundBlock);
						}
					}
				}
			} else {
				for(int y = this.highestFillingBlock.y - 1; y >= highestBlockInWorld; y--)
				{
					if(y > 0)
					{
						groundBlock = biomeConfig.getSurfaceSettings().getGroundBlockAtHeight(worldGenRegion, this.x, (short)y, this.z);
						if(groundBlock.isAir())
						{
							if(y < biomeConfig.getSurfaceSettings().getWaterLevelMax())
							{
								groundBlock = LocalMaterials.WATER;
							}
						}
						worldGenRegion.setBlock(this.x, y, this.z, groundBlock);
					}
				}
			}
		}
	}
}
