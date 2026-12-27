package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;

public class OutdatedSettings {
    // Set a category for this biome, used by vanilla for... something
    // Accepts one of the following values:
    //   none, taiga, extreme_hills, jungle, mesa, plains, savanna, icy, the_end,
    //   beach, forest, ocean, desert, river, swamp, mushroom, nether.
    // TemplateForBiome biomes inherit this from the targeted biomes.
    public static final Setting<String> BIOME_CATEGORY = Settings.stringSetting(
            "BiomeCategory",
            "plains"

    );
    // OTG 1.12's second grass and foliage colour. They keep 1.12's meaning, which differs from the 1.16
    // GrassColorControl/FoliageColorControl, so they are written back under their own name.
    public static final Setting<String> GRASS_COLOR_2 = Settings.stringSetting("GrassColor2", "0xFFFFFF");
    public static final Setting<String> FOLIAGE_COLOR_2 = Settings.stringSetting("FoliageColor2", "0xFFFFFF");
    public static final Setting<Boolean> IS_TEMPLATE_FOR_BIOME = Settings.booleanSetting(
            "TemplateForBiome",
            false,
            t -> ((IdentitySettings)t).isTemplateForBiome(),
            "Set this to true if this biome config is used with non-OTG biomes, configured in the DimensionPresetConfig via TemplateBiome()",
            "OTG generates the terrain for the biome as configured in this file and spawns resources, but also allows the biome to spawn ",
            "its own resources and mobs and apply its settings. Because of this, the following OTG settings cannot be used:",
            "- Colors, Mob spawning, particles, sounds, vanilla structures, wetness, temperature.",
            "What can be configured: ",
            " - Biome generator settings.",
            " - Terrain settings.",
            " - Resources. Non-OTG biome resources are currently spawned after all OTG resources in the resourcequeue.",
            " - OTG settings not mentioned above that are handled by OTG and don't rely on MC logic."
    );
}
