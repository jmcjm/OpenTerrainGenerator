package io.github.jmcjm.bte.customobject.bo3;

import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.util.BO3Enums.ExtrudeMode;
import io.github.jmcjm.bte.customobject.util.BO3Enums.OutsideSourceBlock;
import io.github.jmcjm.bte.customobject.util.BO3Enums.SpawnHeightEnum;
import io.github.jmcjm.bte.util.materials.LocalMaterials;
import io.github.jmcjm.bte.util.materials.MaterialSet;

import java.util.List;

class BO3Settings extends Settings
{
	static final Setting<Boolean>
		TREE = booleanSetting("Tree", true),
		ROTATE_RANDOMLY = booleanSetting("RotateRandomly", false),
		IS_OTG_PLUS = booleanSetting("IsOTGPlus",false),
		DO_REPLACE_BLOCKS = booleanSetting("DoReplaceBlocks", true)
	;

	static final Setting<Double> RARITY = doubleSetting("Rarity", 100, 0.000001, 100);

	static final Setting<Integer>
		FREQUENCY = intSetting("Frequency", 0, 0, 9999),
		MAX_SPAWN = intSetting("MaxSpawn", 0, 0, 9999),
		MIN_DISTANCE = intSetting("MinDistance", 0, 0, 100000),
		MIN_HEIGHT = intSetting("MinHeight", 0, Constants.WORLD_START_MIN_Y, Constants.WORLD_END_MAX_Y),
		MAX_HEIGHT = intSetting("MaxHeight", 256, Constants.WORLD_START_MIN_Y, Constants.WORLD_END_MAX_Y),
		MAX_BRANCH_DEPTH = intSetting("MaxBranchDepth", 10, 1, 100),
		MAX_PERCENTAGE_OUTSIDE_SOURCE_BLOCK = intSetting("MaxPercentageOutsideSourceBlock", 100, 0, 100),
		SPAWN_HEIGHT_OFFSET = intSetting("SpawnHeightOffset", 0, -255, 255),
		SPAWN_HEIGHT_VARIANCE = intSetting("SpawnHeightVariance", 0, -255, 255)
	;

	static final Setting<String>
		AUTHOR = stringSetting("Author", "Unknown"),
		DESCRIPTION = stringSetting("Description", "No description given"),
		VERSION = stringSetting("Version", "3")
	;

	static final Setting<List<String>> EXCLUDED_BIOMES = stringListSetting("ExcludedBiomes", "All");

	static final Setting<MaterialSet>
		SOURCE_BLOCKS = materialSetSetting("SourceBlocks", LocalMaterials.AIR_NAME),
		EXTRUDE_THROUGH_BLOCKS = materialSetSetting("ExtrudeThroughBlocks", LocalMaterials.AIR_NAME)
	;

	// Enum settings
	static final Setting<OutsideSourceBlock> OUTSIDE_SOURCE_BLOCK = enumSetting("OutsideSourceBlock", OutsideSourceBlock.placeAnyway);
	static final Setting<SpawnHeightEnum> SPAWN_HEIGHT = enumSetting("SpawnHeight", SpawnHeightEnum.highestBlock);
	static final Setting<ExtrudeMode> EXTRUDE_MODE = enumSetting("ExtrudeMode", ExtrudeMode.None);
}
