package io.github.jmcjm.bte.customobject.structures.bo4;

import java.nio.file.Path;
import java.util.Random;
import java.util.Stack;

import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.structures.Branch;
import io.github.jmcjm.bte.customobject.util.BO3Enums.SpawnHeightEnum;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IWorldGenRegion;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.helpers.RandomHelper;
import io.github.jmcjm.bte.util.logging.LogCategory;

class BranchDataItem
{
	private static int BranchDataItemCounter = -1;

	final BO4CustomStructureCoordinate branch;
	final ChunkCoordinate chunkCoordinate;
	final BranchDataItem parent;
	boolean doneSpawning = false;
	boolean spawnDelayed = false;
	boolean cannotSpawn = false;

	boolean wasDeleted = false;
	boolean isBeingRolledBack = false;
	int branchNumber;
	int currentDepth;
	int maxDepth;

	private boolean minimumSize;
	private final Random random;
	private final Stack<BranchDataItem> children = new Stack<>();
	private final String startBO3Name;

	BranchDataItem(Random random, BranchDataItem parent, BO4CustomStructureCoordinate branch, String startBO3Name, int currentDepth, int maxDepth, boolean minimumSize)
	{
		this.random = random;
		this.parent = parent;
		this.branch = branch;
		this.startBO3Name = startBO3Name;
		this.currentDepth = currentDepth;
		this.maxDepth = maxDepth;
		this.minimumSize = minimumSize;
		this.chunkCoordinate = io.github.jmcjm.bte.util.ChunkCoordinate.fromBlockCoords(this.branch.getX(), this.branch.getZ());

		BranchDataItem.BranchDataItemCounter += 1; // TODO: Reset this somewhere for each new world created?
		branchNumber = BranchDataItem.BranchDataItemCounter;
	}

	Stack<BranchDataItem> getChildren(boolean dontSpawn, IWorldGenRegion worldGenRegion, ChunkCoordinate chunkBeingDecorated, Path bteRootFolder,  CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker)
	{
		// We may target unloaded/ungenerated chunks, so we'll use shadowgen when doing height/material checks.

		if(worldGenRegion == null)
		{
			throw new RuntimeException();
		}

		if(!dontSpawn && this.children.isEmpty())
		{
			Branch[] branches = ((BO4)this.branch.getStructuredObject(bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker)).getBranches();
			for (Branch branch1 : branches)
			{
				BO4CustomStructureCoordinate childCoordObject = (BO4CustomStructureCoordinate)branch1.toCustomObjectCoordinate(worldGenRegion.getPresetFolderName(), this.random, this.branch.getRotation(), this.branch.getX(), this.branch.getY(), this.branch.getZ(), this.startBO3Name != null ? this.startBO3Name : this.branch.bo3Name, bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker);
				// Can be null if spawn roll fails TODO: dont roll for spawn in branch.toCustomObjectCoordinate?
				if(childCoordObject != null)
				{
					BO4 childBO3 = ((BO4)childCoordObject.getObject(bteRootFolder,  customObjectManager, materialReader, manager, modLoadedChecker));
					if(childBO3 == null)
					{
						continue;
					}

					// canOverride optional branches spawn after all other branches have spawned (the "fundament" BO3's),
					// they are most commonly spawned on top of those BO3's to add randomised parts.
					// For instance interiors for rooms, doors, BO3's that knock out walls or ceilings between rooms etc.
					// "interior" BO3's failing to spawn cannot cause the "fundament" BO3's to be rolled back.
					// this is enforced by making sure that canOverride optional branches cannot be in a branch group with other branches.
					if(
						childCoordObject.branchGroup != null &&
                                !childCoordObject.branchGroup.trim().isEmpty() &&
						childBO3.getConfig().canOverride &&
						!childCoordObject.isRequiredBranch
					)
					{
						BTELog.error(LogCategory.STRUCTURE_PLOTTING, "canOverride optional branches cannot be in a branch group, ignoring branch: {} in BO3: {}", childBO3.getName(), this.branch.bo3Name);
						continue;
					}

					if(childBO3.getConfig().overrideParentHeight)
					{
						if(
							childBO3.getConfig().spawnHeight != SpawnHeightEnum.randomY
							|| childBO3.getConfig().spawnAtWaterLevel
						)
						{
							childCoordObject.y = (short) worldGenRegion.getHighestBlockYAtWithoutLoading(childCoordObject.getX(), childCoordObject.getZ(), true, childBO3.getConfig().spawnHeight != SpawnHeightEnum.highestSolidBlock || childBO3.getConfig().spawnAtWaterLevel, childBO3.getConfig().spawnHeight == SpawnHeightEnum.highestSolidBlock && !childBO3.getConfig().spawnAtWaterLevel, true, true);
						} else {
							childCoordObject.y = (short) RandomHelper.numberInRange(this.random, childBO3.getConfig().minHeight, childBO3.getConfig().maxHeight);
						}
					}
					childCoordObject.y += (short) childBO3.getConfig().heightOffset;

					int currentDepth1 = childCoordObject.isRequiredBranch ? currentDepth : currentDepth + 1;
					int maxDepth1 = this.maxDepth;

					// If this branch has a branch depth value other than 0 then override current branch depth with the value
					if(childCoordObject.branchDepth > 0 && !this.minimumSize)
					{
						currentDepth1 = 0;
						maxDepth1 = childCoordObject.branchDepth;
					}

					if(this.minimumSize)
					{
						maxDepth1 = 0;
					}

					if((maxDepth1 > 0 && currentDepth1 <= maxDepth1) || childCoordObject.isRequiredBranch)
					{
						this.children.add(new BranchDataItem(this.random, this, childCoordObject, this.startBO3Name != null ? this.startBO3Name : this.branch.bo3Name, currentDepth1, maxDepth1, this.minimumSize));
					}
				}
			}
		}
		return this.children;
	}
}
