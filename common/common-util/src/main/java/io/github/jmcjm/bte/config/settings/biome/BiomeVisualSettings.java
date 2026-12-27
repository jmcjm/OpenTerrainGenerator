package io.github.jmcjm.bte.config.settings.biome;

import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settingtype.Setting;
import io.github.jmcjm.bte.config.settingtype.Settings;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settings.preset.VisualSettings;
import io.github.jmcjm.bte.constants.settings.GrassColorModifier;
import io.github.jmcjm.bte.util.Color;
import io.github.jmcjm.bte.util.biome.BiomeColorRule;
import io.github.jmcjm.bte.util.biome.ColorSet;
import lombok.Builder;
import lombok.Getter;

import java.util.Objects;

@Builder
@Getter
public class BiomeVisualSettings extends ConfigSection {
    private final VisualSettings parent;
    private final Color skyColor;
    private final Color waterColor;
    private final ColorSet waterColorControl;
    private final Color grassColor;
    private final ColorSet grassColorControl;
    private final GrassColorModifier grassColorModifier;
    private final Color foliageColor;
    private final ColorSet foliageColorControl;
    // GrassColor2 / FoliageColor2 exactly as the file writes them, or null when it does not.
    private final String legacyGrassColor2;
    private final String legacyFoliageColor2;
    private final Color fogColor;
    private final float fogDensity;
    private final Color waterFogColor;
    private final String particleType;
    private final String music;
    private final int musicMinDelay;
    private final int musicMaxDelay;
    private final boolean replaceCurrentMusic;
    private final String ambientSound;
    private final String moodSound;
    private final int moodSoundDelay;
    private final int moodSearchRange;
    private final double moodOffset;
    private final String additionsSound;
    private final double additionsTickChance;
    private final float particleProbability;
    private final float biomeTemperature;
    private final float biomeWetness;

    @Override
    public String getSectionName() {
        return "Biome Visual Settings";
    }

    public static final Setting<Color> SKY_COLOR = Settings.colorSetting(
            "SkyColor", "0x7BA5FF",
            t -> ((BiomeVisualSettings) t).getSkyColor(),
            "The color of the sky in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<String> PARTICLE_TYPE = Settings.stringSetting(
            "ParticleType", "",
            t -> ((BiomeVisualSettings) t).getParticleType(),
            "A particle that floats in the air of this biome, for example minecraft:white_ash. ParticleProbability has to be above 0.",
            "Only particles without options can be used: minecraft:dust, for example, cannot."
    );
    public static final Setting<String> MUSIC = Settings.stringSetting(
            "Music", "",
            t -> ((BiomeVisualSettings) t).getMusic(),
            "Music for the biome, takes a resource location. Examples: ",
            "Music: minecraft:music_disc.cat", "Music: minecraft:music.nether.basalt_deltas",
            "When VanillaBiome is set, leave empty to inherit that biome's music (or the dimension's",
            "music if it has none), or use \"none\" to play no music in this biome.",
            "Without VanillaBiome, empty and \"none\" both play the dimension's music."
    );
    public static final Setting<String> AMBIENT_SOUND = Settings.stringSetting(
            "AmbientSound", "",
            t -> ((BiomeVisualSettings) t).getAmbientSound(),
            "Ambient sound for the biome. Example:",
            "AmbientSound: minecraft:ambient.cave",
            "When VanillaBiome is set, leave empty to inherit that biome's ambient sound, or use",
            "\"none\" to disable it. Without VanillaBiome, empty and \"none\" both disable it.",
            "If that biome has no ambient sounds of its own (overworld and end biomes), an empty value",
            "inherits nothing; and if AmbientSound, MoodSound and AdditionsSound are all empty, the",
            "biome sets no ambient sounds at all, so the dimension's apply (the overworld's cave mood",
            "sound, for example)."
    );
    public static final Setting<String> MOOD_SOUND = Settings.stringSetting(
            "MoodSound", "minecraft:ambient.cave",
            t -> ((BiomeVisualSettings) t).getMoodSound(),
            "Mood sound for the biome. Example:",
            "MoodSound: minecraft:ambient.crimson_forest.mood",
            "When VanillaBiome is set, leave empty to inherit that biome's mood sound (including its",
            "delay, search range and offset), or use \"none\" to disable it. Without VanillaBiome,",
            "empty and \"none\" both disable it. See AmbientSound for the case where all three",
            "sounds are empty."
    );
    public static final Setting<String> ADDITIONS_SOUND = Settings.stringSetting(
            "AdditionsSound", "",
            t -> ((BiomeVisualSettings) t).getAdditionsSound(),
            "Additions sound for the biome. Example:",
            "AdditionsSound: minecraft:ambient.soul_sand_valley.additions",
            "When VanillaBiome is set, leave empty to inherit that biome's additions sound (including",
            "its tick chance), or use \"none\" to disable it. Without VanillaBiome, empty and \"none\"",
            "both disable it. See AmbientSound for the case where all three sounds are empty."
    );
    public static final Setting<Integer> MUSIC_MIN_DELAY = Settings.intSetting(
            "MusicMinDelay", 0, 0, Integer.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getMusicMinDelay(),
            "Minimum delay in ticks before the music starts playing again."
    );
    public static final Setting<Integer> MUSIC_MAX_DELAY = Settings.intSetting(
            "MusicMaxDelay", 0, 0, Integer.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getMusicMaxDelay(),
            "Maximum delay in ticks before the music starts playing again."
    );
    public static final Setting<Integer> MOOD_SOUND_DELAY = Settings.intSetting(
            "MoodSoundDelay", 6000, 0, Integer.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getMoodSoundDelay(),
            "Delay in ticks before the mood sound starts playing again."
    );
    public static final Setting<Integer> MOOD_SEARCH_RANGE = Settings.intSetting(
            "MoodSearchRange", 8, 0, Integer.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getMoodSearchRange(),
            "How far from the player a mood sound can play"
    );
    public static final Setting<Color> WATER_COLOR = Settings.colorSetting(
            "WaterColor", "0xFFFFFF",
            t -> ((BiomeVisualSettings) t).getWaterColor(),
            "The color of the water in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<Color> GRASS_COLOR = Settings.colorSetting(
            "GrassColor", "0xFFFFFF",
            t -> ((BiomeVisualSettings) t).getGrassColor(),
            "The color of the grass in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<Color> FOLIAGE_COLOR = Settings.colorSetting(
            "FoliageColor", "0xFFFFFF",
            t -> ((BiomeVisualSettings) t).getFoliageColor(),
            "The color of the foliage in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<Color> FOG_COLOR = Settings.colorSetting(
            "FogColor", "0x000000",
            t -> ((BiomeVisualSettings) t).getFogColor(),
            "The color of the fog in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<Color> WATER_FOG_COLOR = Settings.colorSetting(
            "WaterFogColor", "0x000000",
            t -> ((BiomeVisualSettings) t).getWaterFogColor(),
            "The color of the fog above water in this biome. Can be any hexadecimal color value."
    );
    public static final Setting<Double> MOOD_OFFSET = Settings.doubleSetting(
            "MoodOffset", 2.0, 0, Double.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getMoodOffset(),
            "The offset of the sound event"
    );
    public static final Setting<Double> ADDITIONS_TICK_CHANCE = Settings.doubleSetting(
            "AdditionsTickChance", 0, 0, Double.MAX_VALUE,
            t -> ((BiomeVisualSettings) t).getAdditionsTickChance(),
            "The tick chance that the additions sound plays"
    );
    public static final Setting<Float> BIOME_TEMPERATURE = Settings.floatSetting(
            "BiomeTemperature", 0.5f, -2, 2,
            t -> ((BiomeVisualSettings) t).getBiomeTemperature(),
            "Biome temperature. Float value from -2.0 to 2.0.",
            "Negative values are colder than 0.0, like vanilla's snowy biomes (frozen peaks -0.7, snowy taiga -0.5,",
            "snowy slopes -0.3, grove -0.2). Such a biome is permanently covered in snow and its water freezes.",
            "When this value is around 0.2, snow will fall on mountain peaks above about y=120.",
            "When this value is around 0.1, the whole biome will be covered in snow and ice."
    );
    public static final Setting<Float> BIOME_WETNESS = Settings.floatSetting(
            "BiomeWetness", 0.5f, 0, 1,
            t -> ((BiomeVisualSettings) t).getBiomeWetness(),
            "Biome wetness. Float value from 0.0 to 1.0.",
            "Without VanillaBiome, 0.0 makes the biome dry: no rain or snow. With VanillaBiome, rain comes from the vanilla biome."
    );
    public static final Setting<Float> PARTICLE_PROBABILITY = Settings.floatSetting(
            "ParticleProbability", 0f, 0, 1f,
            t -> ((BiomeVisualSettings) t).getParticleProbability(),
            "How often the particle of ParticleType appears, from 0.0 to 1.0. Vanilla uses about 0.118 for the ash of the basalt deltas",
            "and 0.014 for the spores of the warped forest."
    );
    public static final Setting<Float> FOG_DENSITY = Settings.floatSetting(
            "FogDensity", 0.0f, 0f, 1f,
            t -> ((BiomeVisualSettings) t).getFogDensity(),
            "How thick the fog of this biome is, from 0.0 to 1.0. 0.0 keeps the fog of the dimension. Above that the view ends at",
            "520 * (1 - FogDensity) blocks: 260 for 0.5, 52 for 0.9."
    );
    public static final Setting<ColorSet> WATER_COLOR_CONTROL = Settings.colorSetSetting(
            "WaterColorControl",
            t -> ((BiomeVisualSettings) t).getWaterColorControl(),
            "Setting for biomes with more complex colors.",
            "Each column in the world has a noise value from what appears to be -1 to 1.",
            "Values near 0 are more common than values near -1 and 1. This setting is",
            "used to change the water color based on the noise value for the column.",
            "Syntax: Color,MaxNoise,[AnotherColor,MaxNoise[,...]]",
            "Example: " + BiomeVisualSettings.WATER_COLOR_CONTROL + ": 0xFFFFFF,-0.8,0x000000,0.0",
            "  When the noise is below -0.8, the water will be white, between -0.8 and 0",
            "  the water will be black, and above 0 the water will be the normal " + BiomeVisualSettings.WATER_COLOR + "."
    );
    public static final Setting<ColorSet> GRASS_COLOR_CONTROL = Settings.colorSetSetting(
            "GrassColorControl",
            t -> ((BiomeVisualSettings) t).getGrassColorControl(),
            "Setting for biomes with more complex colors. See "+WATER_COLOR_CONTROL+" for more info."
    );
    public static final Setting<ColorSet> FOLIAGE_COLOR_CONTROL = Settings.colorSetSetting(
            "FoliageColorControl",
            t -> ((BiomeVisualSettings) t).getFoliageColorControl(),
            "Setting for biomes with more complex colors. See "+WATER_COLOR_CONTROL+" for more info."
    );
    public static final Setting<GrassColorModifier> GRASS_COLOR_MODIFIER = Settings.enumSetting(
            "GrassColorModifier", GrassColorModifier.None,
            t -> ((BiomeVisualSettings) t).getGrassColorModifier(),
            "The modifier for the grass color. Can be None, Swamp or DarkForest."
    );
    public static final Setting<Boolean> REPLACE_CURRENT_MUSIC = Settings.booleanSetting(
            "ReplaceCurrentMusic", false,
            t -> ((BiomeVisualSettings) t).isReplaceCurrentMusic(),
            "If true, the music in this biome will replace the current music."
    );


    public static BiomeVisualSettings getBiomeVisualSettings(SettingsMap reader, VisualSettings parent) {
        BiomeVisualSettingsBuilder builder = BiomeVisualSettings.builder();

        builder.parent(parent);
        builder.skyColor(reader.getSetting(SKY_COLOR));
        builder.waterColor(reader.getSetting(WATER_COLOR));
        builder.waterColorControl(reader.getSetting(WATER_COLOR_CONTROL));
        builder.grassColor(reader.getSetting(GRASS_COLOR));
        builder.grassColorControl(reader.getSetting(GRASS_COLOR_CONTROL));
        builder.grassColorModifier(reader.getSetting(GRASS_COLOR_MODIFIER));
        builder.foliageColor(reader.getSetting(FOLIAGE_COLOR));
        builder.foliageColorControl(reader.getSetting(FOLIAGE_COLOR_CONTROL));
        builder.fogColor(reader.getSetting(FOG_COLOR));
        builder.fogDensity(reader.getSetting(FOG_DENSITY));
        builder.waterFogColor(reader.getSetting(WATER_FOG_COLOR));
        builder.particleType(reader.getSetting(PARTICLE_TYPE));
        builder.music(reader.getSetting(MUSIC));
        builder.musicMinDelay(reader.getSetting(MUSIC_MIN_DELAY));
        builder.musicMaxDelay(reader.getSetting(MUSIC_MAX_DELAY));
        builder.replaceCurrentMusic(reader.getSetting(REPLACE_CURRENT_MUSIC));
        builder.ambientSound(reader.getSetting(AMBIENT_SOUND));
        builder.moodSound(reader.getSetting(MOOD_SOUND));
        builder.moodSoundDelay(reader.getSetting(MOOD_SOUND_DELAY));
        builder.moodSearchRange(reader.getSetting(MOOD_SEARCH_RANGE));
        builder.moodOffset(reader.getSetting(MOOD_OFFSET));
        builder.additionsSound(reader.getSetting(ADDITIONS_SOUND));
        builder.additionsTickChance(reader.getSetting(ADDITIONS_TICK_CHANCE));
        builder.particleProbability(reader.getSetting(PARTICLE_PROBABILITY));
        builder.biomeTemperature(reader.getSetting(BIOME_TEMPERATURE));
        builder.biomeWetness(reader.getSetting(BIOME_WETNESS));
        if (builder.fogDensity == 0.5 && Objects.equals(builder.fogColor, FOG_COLOR.getDefaultValue()))
        {
            builder.fogDensity = 0.0f;
        }
        if (reader.hasSetting(OutdatedSettings.GRASS_COLOR_2)) {
            builder.legacyGrassColor2(reader.getSetting(OutdatedSettings.GRASS_COLOR_2));
        }
        if (reader.hasSetting(OutdatedSettings.FOLIAGE_COLOR_2)) {
            builder.legacyFoliageColor2(reader.getSetting(OutdatedSettings.FOLIAGE_COLOR_2));
        }

        return builder.build();
    }

    public void writeLegacyColors(SettingsMap writer) {
        if (this.legacyGrassColor2 != null) {
            writer.putSetting(OutdatedSettings.GRASS_COLOR_2, this.legacyGrassColor2);
        }
        if (this.legacyFoliageColor2 != null) {
            writer.putSetting(OutdatedSettings.FOLIAGE_COLOR_2, this.legacyFoliageColor2);
        }
    }

    public BiomeColorRule getGrassColorRule() {
        return BiomeColorRule.of(this.grassColor, this.legacyGrassColor2, OutdatedSettings.GRASS_COLOR_2, this.grassColorControl);
    }

    public BiomeColorRule getFoliageColorRule() {
        return BiomeColorRule.of(this.foliageColor, this.legacyFoliageColor2, OutdatedSettings.FOLIAGE_COLOR_2, this.foliageColorControl);
    }
}
