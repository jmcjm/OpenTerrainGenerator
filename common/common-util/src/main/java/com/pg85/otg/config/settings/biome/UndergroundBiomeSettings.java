package com.pg85.otg.config.settings.biome;

import com.pg85.otg.config.io.SettingsMap;
import com.pg85.otg.config.settingtype.Setting;
import com.pg85.otg.config.settingtype.Settings;
import com.pg85.otg.config.settings.ConfigSection;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Builder
@Getter
public class UndergroundBiomeSettings extends ConfigSection {

    private final boolean isUndergroundBiome;
    private final int undergroundMinY;
    private final int undergroundMaxY;
    private final int undergroundPriority;
    private final float undergroundBiomeRarity;
    private final int undergroundRegionSize;
    private final float undergroundVerticalScale;
    private final float caveCheeseScale;
    private final float caveSpaghetti3dScale;
    private final float caveSpaghetti2dScale;
    private final float caveNoodleScale;
    private final float cavePillarScale;
    private final float minSurfaceTemperature;
    private final float maxSurfaceTemperature;
    private final float minSurfaceWetness;
    private final float maxSurfaceWetness;
    private final String undergroundMaterialRule;
    private final boolean requireColdSurface;
    private final float minClimateTemperature;
    private final float maxClimateTemperature;
    private final float minClimateHumidity;
    private final float maxClimateHumidity;
    private final float climateBlend;
    private final int minSurfaceDepth;
    private final int maxSurfaceDepth;

    // Surface biome settings for underground biome control
    private final int undergroundBiomeStartOffset;
    private final List<String> allowedUndergroundBiomes;
    private final List<String> disallowedUndergroundBiomes;

    @Override
    public String getSectionName() {
        return "Underground Biome Settings";
    }

    @Override
    public String[] getSectionComment() {
        return new String[]{
            "Settings for 3D underground biome placement.",
            "Set IsUndergroundBiome: true to mark this biome as an underground biome.",
            "Underground biomes appear below surface biomes based on Y-range, priority, and surface biome conditions.",
            "",
            "For surface biomes: use UndergroundBiomeStartOffset, AllowedUndergroundBiomes, DisallowedUndergroundBiomes",
            "to control which underground biomes can appear below this surface biome."
        };
    }

    // === Underground biome identity ===

    public static final Setting<Boolean> IS_UNDERGROUND_BIOME = Settings.booleanSetting(
            "IsUndergroundBiome", false,
            t -> ((UndergroundBiomeSettings) t).isUndergroundBiome(),
            "Set to true to mark this biome as an underground biome.",
            "Underground biomes appear below surface biomes based on conditions defined here."
    );

    public static final Setting<Integer> UNDERGROUND_MIN_Y = Settings.intSetting(
            "UndergroundMinY", -64, -2048, 2048,
            t -> ((UndergroundBiomeSettings) t).getUndergroundMinY(),
            "Minimum Y coordinate where this underground biome can appear."
    );

    public static final Setting<Integer> UNDERGROUND_MAX_Y = Settings.intSetting(
            "UndergroundMaxY", 320, -2048, 2048,
            t -> ((UndergroundBiomeSettings) t).getUndergroundMaxY(),
            "Maximum Y coordinate where this underground biome can appear."
    );

    public static final Setting<Integer> UNDERGROUND_PRIORITY = Settings.intSetting(
            "UndergroundPriority", 10, 0, 1000,
            t -> ((UndergroundBiomeSettings) t).getUndergroundPriority(),
            "Priority for this underground biome. Lower value = higher priority.",
            "When multiple underground biomes match the same position, the one with lowest priority wins."
    );

    public static final Setting<Float> UNDERGROUND_BIOME_RARITY = Settings.floatSetting(
            "UndergroundBiomeRarity", 100.0f, 0.0f, 100.0f,
            t -> ((UndergroundBiomeSettings) t).getUndergroundBiomeRarity(),
            "Percentage of the qualifying underground volume this biome fills (coverage).",
            "Driven by a 3D noise field: 100 = fills all qualifying volume,",
            "50 = roughly half (organic blobs with gaps of normal cave between them),",
            "0 = never. Default 100."
    );

    public static final Setting<Integer> UNDERGROUND_REGION_SIZE = Settings.intSetting(
            "UndergroundRegionSize", 96, 8, 1024,
            t -> ((UndergroundBiomeSettings) t).getUndergroundRegionSize(),
            "Approximate size in blocks of the organic regions this biome forms.",
            "Larger = bigger continuous blobs, smaller = more scattered patches. Default 96."
    );

    public static final Setting<Float> UNDERGROUND_VERTICAL_SCALE = Settings.floatSetting(
            "UndergroundVerticalScale", 0.7f, 0.05f, 4.0f,
            t -> ((UndergroundBiomeSettings) t).getUndergroundVerticalScale(),
            "Vertical stretch of the regions.",
            "Below 1.0 stretches blobs vertically (taller columns); above 1.0 flattens them.",
            "Default 0.7."
    );

    // === Per-region cave shaping (Phase 2) ===

    public static final Setting<Float> CAVE_CHEESE_SCALE = Settings.floatSetting(
            "CaveCheeseScale", 1.0f, 0.0f, 8.0f,
            t -> ((UndergroundBiomeSettings) t).getCaveCheeseScale(),
            "Density multiplier for cheese (large cavern) caves inside this biome's region.",
            "1.0 = unchanged, >1 = bigger/more open caverns, <1 = smaller, 0 = none. Default 1.0.");

    public static final Setting<Float> CAVE_SPAGHETTI3D_SCALE = Settings.floatSetting(
            "CaveSpaghetti3dScale", 1.0f, 0.0f, 8.0f,
            t -> ((UndergroundBiomeSettings) t).getCaveSpaghetti3dScale(),
            "Density multiplier for 3D spaghetti tunnels and cave entrances inside this biome's region.",
            "1.0 = unchanged, >1 = more/wider tunnels, 0 = none. Default 1.0.");

    public static final Setting<Float> CAVE_SPAGHETTI2D_SCALE = Settings.floatSetting(
            "CaveSpaghetti2dScale", 1.0f, 0.0f, 8.0f,
            t -> ((UndergroundBiomeSettings) t).getCaveSpaghetti2dScale(),
            "Density multiplier for 2D spaghetti tunnels inside this biome's region.",
            "1.0 = unchanged, >1 = more/wider tunnels, 0 = none. Default 1.0.");

    public static final Setting<Float> CAVE_NOODLE_SCALE = Settings.floatSetting(
            "CaveNoodleScale", 1.0f, 0.0f, 8.0f,
            t -> ((UndergroundBiomeSettings) t).getCaveNoodleScale(),
            "Density multiplier for noodle (thin) caves inside this biome's region.",
            "1.0 = unchanged, >1 = more thin caves, 0 = none. Default 1.0.");

    public static final Setting<Float> CAVE_PILLAR_SCALE = Settings.floatSetting(
            "CavePillarScale", 1.0f, 0.0f, 8.0f,
            t -> ((UndergroundBiomeSettings) t).getCavePillarScale(),
            "Density multiplier for pillars (solid columns that block carving) inside this biome's region.",
            "1.0 = unchanged, >1 = more/thicker pillars, 0 = none. Default 1.0.");

    // === Rock ===

    public static final Setting<String> UNDERGROUND_MATERIAL_RULE = Settings.stringSetting(
            "UndergroundMaterialRule", "",
            t -> ((UndergroundBiomeSettings) t).getUndergroundMaterialRule(),
            "Registry key of a material rule that decides this biome's rock, for example",
            "minecraft:overworld/ice_cave_bands or minecraft:overworld/sulfur_cave_bands.",
            "The rule runs on the stone and deepslate of every block whose biome is this biome,",
            "after the terrain fill and before noise caves are carved. Where it returns no block,",
            "the stone or deepslate stays. Ore veins win over the rule, as in vanilla.",
            "Blocks count as deep inside dry rock: stone_depth floor/ceiling and steep conditions never hold,",
            "water conditions always hold (no water above), and a y_above with add_stone_depth practically",
            "always holds. above_preliminary_surface is not supported: OTG has no preliminary surface",
            "for material rules, so it treats nearly every Y above about -5 as above the surface.",
            "Leave empty for no rule (default)."
    );

    // === Conditions based on surface biome ===

    public static final Setting<Float> MIN_SURFACE_TEMPERATURE = Settings.floatSetting(
            "MinSurfaceTemperature", 0.0f, -2.0f, 2.0f,
            t -> ((UndergroundBiomeSettings) t).getMinSurfaceTemperature(),
            "Minimum BiomeTemperature of the surface biome above for this underground biome to appear.",
            "BiomeTemperature can be negative (vanilla snowy biomes), so -2.0 means no lower limit."
    );

    public static final Setting<Float> MAX_SURFACE_TEMPERATURE = Settings.floatSetting(
            "MaxSurfaceTemperature", 2.0f, -2.0f, 2.0f,
            t -> ((UndergroundBiomeSettings) t).getMaxSurfaceTemperature(),
            "Maximum BiomeTemperature of the surface biome above for this underground biome to appear.",
            "BiomeTemperature can be negative (vanilla snowy biomes), so a negative maximum limits this",
            "underground biome to the coldest surface biomes. Must not be lower than MinSurfaceTemperature."
    );

    public static final Setting<Float> MIN_SURFACE_WETNESS = Settings.floatSetting(
            "MinSurfaceWetness", 0.0f, 0.0f, 1.0f,
            t -> ((UndergroundBiomeSettings) t).getMinSurfaceWetness(),
            "Minimum BiomeWetness of the surface biome above for this underground biome to appear."
    );

    public static final Setting<Float> MAX_SURFACE_WETNESS = Settings.floatSetting(
            "MaxSurfaceWetness", 1.0f, 0.0f, 1.0f,
            t -> ((UndergroundBiomeSettings) t).getMaxSurfaceWetness(),
            "Maximum BiomeWetness of the surface biome above for this underground biome to appear."
    );

    public static final Setting<Boolean> REQUIRE_COLD_SURFACE = Settings.booleanSetting(
            "RequireColdSurface", false,
            t -> ((UndergroundBiomeSettings) t).isRequireColdSurface(),
            "Set to true to allow this underground biome only below cold surface biomes: those with a",
            "BiomeTemperature below 0.15 (where snow falls) or with UseFrozenOceanTemperature: true.",
            "The second part lets frozen oceans whose BiomeTemperature is not cold (Deep Frozen Ocean)",
            "count as cold. Applies on top of MinSurfaceTemperature/MaxSurfaceTemperature. Default false."
    );

    // === Conditions based on the climate noise ===

    /** Climate bounds at these values leave that side of the range open: the climate noise is never sampled for it. */
    public static final float CLIMATE_UNBOUNDED_MIN = -2.0f;
    public static final float CLIMATE_UNBOUNDED_MAX = 2.0f;

    public static final Setting<Float> MIN_CLIMATE_TEMPERATURE = Settings.floatSetting(
            "MinClimateTemperature", CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MAX,
            t -> ((UndergroundBiomeSettings) t).getMinClimateTemperature(),
            "Minimum value of the climate temperature noise for this underground biome to appear.",
            "The noise is vanilla's minecraft:temperature noise (the one vanilla uses to place its biomes),",
            "seeded from the world, with the same scale as vanilla's biome parameters: mostly -1..1,",
            "occasionally beyond. It varies over thousands of blocks and does not depend on Y.",
            "Unlike MinSurfaceTemperature it does not follow the surface biome above, so combine both",
            "when the underground biome should match the surface. -2.0 = no lower limit (default)."
    );

    public static final Setting<Float> MAX_CLIMATE_TEMPERATURE = Settings.floatSetting(
            "MaxClimateTemperature", CLIMATE_UNBOUNDED_MAX, CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MAX,
            t -> ((UndergroundBiomeSettings) t).getMaxClimateTemperature(),
            "Maximum value of the climate temperature noise for this underground biome to appear.",
            "Vanilla's ice caves use -0.8. 2.0 = no upper limit (default)."
    );

    public static final Setting<Float> MIN_CLIMATE_HUMIDITY = Settings.floatSetting(
            "MinClimateHumidity", CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MAX,
            t -> ((UndergroundBiomeSettings) t).getMinClimateHumidity(),
            "Minimum value of the climate humidity noise for this underground biome to appear.",
            "The noise is vanilla's minecraft:vegetation noise, on the same scale as the temperature noise.",
            "It is independent of BiomeWetness and of MinSurfaceWetness/MaxSurfaceWetness.",
            "Vanilla's lush caves use 0.7. -2.0 = no lower limit (default)."
    );

    public static final Setting<Float> MAX_CLIMATE_HUMIDITY = Settings.floatSetting(
            "MaxClimateHumidity", CLIMATE_UNBOUNDED_MAX, CLIMATE_UNBOUNDED_MIN, CLIMATE_UNBOUNDED_MAX,
            t -> ((UndergroundBiomeSettings) t).getMaxClimateHumidity(),
            "Maximum value of the climate humidity noise for this underground biome to appear.",
            "Vanilla's dripstone, sulfur and ice caves use 0.7. 2.0 = no upper limit (default)."
    );

    public static final Setting<Float> CLIMATE_BLEND = Settings.floatSetting(
            "ClimateBlend", 0.05f, 0.0f, 1.0f,
            t -> ((UndergroundBiomeSettings) t).getClimateBlend(),
            "Width, in climate noise units, of the soft edge at each climate limit that is set.",
            "Across the edge the biome's coverage (UndergroundBiomeRarity) fades from full to none, centred",
            "on the limit, so regions thin out near the limit instead of being cut along a straight line.",
            "0 = hard cut. Default 0.05."
    );

    public static final Setting<Integer> MIN_SURFACE_DEPTH = Settings.intSetting(
            "MinSurfaceDepth", 0, 0, 4096,
            t -> ((UndergroundBiomeSettings) t).getMinSurfaceDepth(),
            "Minimum depth in blocks below the solid surface for this underground biome to appear.",
            "The solid surface is the terrain without water: below an ocean it is the sea floor.",
            "When this or MaxSurfaceDepth is set, positions above the solid surface never qualify, and",
            "coverage fades in over the first 16 blocks inside each limit that is set.",
            "Works together with UndergroundMinY/UndergroundMaxY and UndergroundBiomeStartOffset.",
            "0 = no limit (default)."
    );

    public static final Setting<Integer> MAX_SURFACE_DEPTH = Settings.intSetting(
            "MaxSurfaceDepth", 4096, 0, 4096,
            t -> ((UndergroundBiomeSettings) t).getMaxSurfaceDepth(),
            "Maximum depth in blocks below the solid surface for this underground biome to appear.",
            "4096 = no limit (default)."
    );

    // === Surface biome control over underground ===

    public static final Setting<Integer> UNDERGROUND_BIOME_START_OFFSET = Settings.intSetting(
            "UndergroundBiomeStartOffset", 8, 0, 256,
            t -> ((UndergroundBiomeSettings) t).getUndergroundBiomeStartOffset(),
            "How many blocks below the estimated surface height underground biomes start.",
            "Only applies to surface biomes (non-underground). Default: 8."
    );

    public static final Setting<List<String>> ALLOWED_UNDERGROUND_BIOMES = Settings.stringListSetting(
            "AllowedUndergroundBiomes", new String[]{},
            t -> ((UndergroundBiomeSettings) t).getAllowedUndergroundBiomes(),
            "If set, ONLY these underground biomes can appear below this surface biome.",
            "Leave empty to allow all underground biomes that match conditions.",
            "Example: AllowedUndergroundBiomes: LushCaves, DripstoneCaves"
    );

    public static final Setting<List<String>> DISALLOWED_UNDERGROUND_BIOMES = Settings.stringListSetting(
            "DisallowedUndergroundBiomes", new String[]{},
            t -> ((UndergroundBiomeSettings) t).getDisallowedUndergroundBiomes(),
            "Underground biomes listed here will NEVER appear below this surface biome.",
            "Example: DisallowedUndergroundBiomes: DeepDark"
    );

    /** @return cave-type density multipliers ordered {cheese, spaghetti3d, spaghetti2d, noodle, pillar}. */
    public float[] getCaveScales() {
        return new float[] { caveCheeseScale, caveSpaghetti3dScale, caveSpaghetti2dScale, caveNoodleScale, cavePillarScale };
    }

    // === Factory method ===

    public static UndergroundBiomeSettings getUndergroundBiomeSettings(SettingsMap reader) {
        UndergroundBiomeSettingsBuilder builder = UndergroundBiomeSettings.builder();

        builder.isUndergroundBiome(reader.getSetting(IS_UNDERGROUND_BIOME));
        builder.undergroundMinY(reader.getSetting(UNDERGROUND_MIN_Y));
        builder.undergroundMaxY(reader.getSetting(UNDERGROUND_MAX_Y));
        builder.undergroundPriority(reader.getSetting(UNDERGROUND_PRIORITY));
        builder.undergroundBiomeRarity(reader.getSetting(UNDERGROUND_BIOME_RARITY));
        builder.undergroundRegionSize(reader.getSetting(UNDERGROUND_REGION_SIZE));
        builder.undergroundVerticalScale(reader.getSetting(UNDERGROUND_VERTICAL_SCALE));
        builder.caveCheeseScale(reader.getSetting(CAVE_CHEESE_SCALE));
        builder.caveSpaghetti3dScale(reader.getSetting(CAVE_SPAGHETTI3D_SCALE));
        builder.caveSpaghetti2dScale(reader.getSetting(CAVE_SPAGHETTI2D_SCALE));
        builder.caveNoodleScale(reader.getSetting(CAVE_NOODLE_SCALE));
        builder.cavePillarScale(reader.getSetting(CAVE_PILLAR_SCALE));
        float[] temperature = orderedRange(reader, MIN_SURFACE_TEMPERATURE, MAX_SURFACE_TEMPERATURE);
        builder.minSurfaceTemperature(temperature[0]);
        builder.maxSurfaceTemperature(temperature[1]);
        float[] wetness = orderedRange(reader, MIN_SURFACE_WETNESS, MAX_SURFACE_WETNESS);
        builder.minSurfaceWetness(wetness[0]);
        builder.maxSurfaceWetness(wetness[1]);
        builder.undergroundMaterialRule(reader.getSetting(UNDERGROUND_MATERIAL_RULE));
        builder.requireColdSurface(reader.getSetting(REQUIRE_COLD_SURFACE));
        float[] climateTemperature = orderedRange(reader, MIN_CLIMATE_TEMPERATURE, MAX_CLIMATE_TEMPERATURE);
        builder.minClimateTemperature(climateTemperature[0]);
        builder.maxClimateTemperature(climateTemperature[1]);
        float[] climateHumidity = orderedRange(reader, MIN_CLIMATE_HUMIDITY, MAX_CLIMATE_HUMIDITY);
        builder.minClimateHumidity(climateHumidity[0]);
        builder.maxClimateHumidity(climateHumidity[1]);
        builder.climateBlend(reader.getSetting(CLIMATE_BLEND));
        int minDepth = reader.getSetting(MIN_SURFACE_DEPTH);
        int maxDepth = reader.getSetting(MAX_SURFACE_DEPTH);
        if (minDepth > maxDepth) {
            OTGLog.warn(LogCategory.CONFIGS, "{}: {} ({}) is higher than {} ({}), using them the other way round",
                    reader.getName(), MIN_SURFACE_DEPTH.getName(), minDepth, MAX_SURFACE_DEPTH.getName(), maxDepth);
            int swap = minDepth;
            minDepth = maxDepth;
            maxDepth = swap;
        }
        builder.minSurfaceDepth(minDepth);
        builder.maxSurfaceDepth(maxDepth);
        builder.undergroundBiomeStartOffset(reader.getSetting(UNDERGROUND_BIOME_START_OFFSET));
        builder.allowedUndergroundBiomes(reader.getSetting(ALLOWED_UNDERGROUND_BIOMES));
        builder.disallowedUndergroundBiomes(reader.getSetting(DISALLOWED_UNDERGROUND_BIOMES));

        return builder.build();
    }

    /** @return true when any climate limit is set, so the climate noise has to be sampled for this biome. */
    public boolean hasClimateGate() {
        return minClimateTemperature > CLIMATE_UNBOUNDED_MIN || maxClimateTemperature < CLIMATE_UNBOUNDED_MAX
                || minClimateHumidity > CLIMATE_UNBOUNDED_MIN || maxClimateHumidity < CLIMATE_UNBOUNDED_MAX;
    }

    /** @return true when MinSurfaceDepth or MaxSurfaceDepth is set, so the solid surface has to be estimated. */
    public boolean hasSurfaceDepthGate() {
        return minSurfaceDepth > MIN_SURFACE_DEPTH.getDefaultValue() || maxSurfaceDepth < MAX_SURFACE_DEPTH.getDefaultValue();
    }

    /**
     * Reads a min/max pair of surface conditions. A minimum above the maximum would make the underground
     * biome unreachable, so the two are swapped (as elevation pairs are) and a WARN names the file.
     */
    private static float[] orderedRange(SettingsMap reader, Setting<Float> minSetting, Setting<Float> maxSetting) {
        float min = reader.getSetting(minSetting);
        float max = reader.getSetting(maxSetting);
        if (min > max) {
            OTGLog.warn(LogCategory.CONFIGS, "{}: {} ({}) is higher than {} ({}), using them the other way round",
                    reader.getName(), minSetting.getName(), min, maxSetting.getName(), max);
            return new float[] { max, min };
        }
        return new float[] { min, max };
    }
}
