package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settings.biome.*;
import io.github.jmcjm.bte.config.settings.biome.generated.BiomePlacementSettings;
import io.github.jmcjm.bte.config.settings.biome.generated.BiomeStructureTagSettings;
import io.github.jmcjm.bte.config.settings.preset.*;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.config.settingtype.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.*;

public class PropertyExtractor {

    private static final Logger LOG = LoggerFactory.getLogger(PropertyExtractor.class);

    private static final Map<Class<? extends ConfigSection>, PropertyCategory> PRESET_SETTING_CLASSES = new LinkedHashMap<>();
    static {
        PRESET_SETTING_CLASSES.put(DimensionPresetInfo.class, PropertyCategory.WORLD);
        PRESET_SETTING_CLASSES.put(VisualSettings.class, PropertyCategory.WORLD);
        PRESET_SETTING_CLASSES.put(GenerationSettings.class, PropertyCategory.BIOME_DISTRIBUTION);
        PRESET_SETTING_CLASSES.put(TerrainSettings.class, PropertyCategory.TERRAIN);
        PRESET_SETTING_CLASSES.put(BlockSettings.class, PropertyCategory.TERRAIN);
        PRESET_SETTING_CLASSES.put(CarverSettings.class, PropertyCategory.CAVES_RAVINES);
        PRESET_SETTING_CLASSES.put(NoiseCaveSettings.class, PropertyCategory.CAVES_RAVINES);
        PRESET_SETTING_CLASSES.put(StructureSettings.class, PropertyCategory.STRUCTURES);
        PRESET_SETTING_CLASSES.put(SpawnSettings.class, PropertyCategory.STRUCTURES);
        PRESET_SETTING_CLASSES.put(ResourceSettings.class, PropertyCategory.STRUCTURES);
        PRESET_SETTING_CLASSES.put(DimensionSettings.class, PropertyCategory.DIMENSIONS);
        PRESET_SETTING_CLASSES.put(DimensionTravelSettings.class, PropertyCategory.DIMENSIONS);
        PRESET_SETTING_CLASSES.put(PortalSettings.class, PropertyCategory.DIMENSIONS);
        PRESET_SETTING_CLASSES.put(ImageSettings.class, PropertyCategory.ADVANCED);
        PRESET_SETTING_CLASSES.put(PlayerRuleSettings.class, PropertyCategory.GAME_RULES);
        PRESET_SETTING_CLASSES.put(GameRuleSettings.class, PropertyCategory.GAME_RULES);
    }

    private static final Map<Class<? extends ConfigSection>, PropertyCategory> BIOME_SETTING_CLASSES = new LinkedHashMap<>();
    static {
        BIOME_SETTING_CLASSES.put(BiomeTerrainSettings.class, PropertyCategory.BIOME_TERRAIN);
        BIOME_SETTING_CLASSES.put(SurfaceSettings.class, PropertyCategory.BIOME_TERRAIN);
        BIOME_SETTING_CLASSES.put(IdentitySettings.class, PropertyCategory.BIOME_IDENTITY);
        BIOME_SETTING_CLASSES.put(BiomeTagSettings.class, PropertyCategory.BIOME_IDENTITY);
        BIOME_SETTING_CLASSES.put(BiomePlacementSettings.class, PropertyCategory.BIOME_PLACEMENT);
        BIOME_SETTING_CLASSES.put(BiomeVisualSettings.class, PropertyCategory.ADVANCED);
        BIOME_SETTING_CLASSES.put(BiomeStructureSettings.class, PropertyCategory.BIOME_STRUCTURES);
        BIOME_SETTING_CLASSES.put(BiomeStructureTagSettings.class, PropertyCategory.BIOME_STRUCTURES);
        BIOME_SETTING_CLASSES.put(MobSettings.class, PropertyCategory.MOBS);
        BIOME_SETTING_CLASSES.put(UndergroundBiomeSettings.class, PropertyCategory.ADVANCED);
    }

    public static Map<String, PropertyDefinition> extractBiomeDefinitions() {
        return extractDefinitions(BIOME_SETTING_CLASSES, "biome .bc files");
    }

    public static Map<String, PropertyDefinition> extractPresetDefinitions() {
        return extractDefinitions(PRESET_SETTING_CLASSES, "DimensionPresetConfig.ini");
    }

    private static Map<String, PropertyDefinition> extractDefinitions(
            Map<Class<? extends ConfigSection>, PropertyCategory> settingClasses, String label) {
        Map<String, PropertyDefinition> definitions = new LinkedHashMap<>();
        for (var entry : settingClasses.entrySet()) {
            Map<String, Setting<?>> settings = ConfigSection.getSettings(entry.getKey());
            PropertyCategory category = entry.getValue();
            // The map has no order; the class has the one in which related settings stand together.
            for (Field field : entry.getKey().getDeclaredFields()) {
                Setting<?> setting = settings.get(field.getName());
                if (setting == null) continue;
                PropertyDefinition def = fromSetting(setting, category);
                if (def != null) {
                    definitions.put(setting.getName(), def);
                }
            }
        }
        LOG.info("Extracted {} property definitions for {}", definitions.size(), label);
        return definitions;
    }

    private static PropertyDefinition fromSetting(Setting<?> setting, PropertyCategory category) {
        PropertyType type = mapType(setting);
        if (type == null) {
            LOG.warn("Unknown setting type for '{}': {}", setting.getName(), setting.getClass().getSimpleName());
            type = PropertyType.STRING;
        }

        String min = setting.getMinValue() != null ? setting.getMinValue().toString() : null;
        String max = setting.getMaxValue() != null ? setting.getMaxValue().toString() : null;
        List<String> enumValues = setting.getEnumValues();
        // The text of a list is for the JSON schema: with quotes, which would become part of the items in a file.
        String defaultValue = setting instanceof StringListSetting list ? list.write(list.getDefaultValue()) : setting.getDefaultValueAsString();
        String comment = setting.getDescription() != null
            ? String.join(" ", setting.getDescription())
            : null;

        return new PropertyDefinition(setting.getName(), type, category, defaultValue, min, max, enumValues, comment, text -> asRead(setting, text));
    }

    /** The value in the form in which BTE writes it, or the text itself if BTE cannot read it. */
    private static <T> String asRead(Setting<T> setting, String text) {
        try {
            return setting.write(setting.read(text));
        } catch (InvalidConfigException | RuntimeException e) {
            return text;
        }
    }

    private static PropertyType mapType(Setting<?> setting) {
        return switch (setting) {
            case BooleanSetting s -> PropertyType.BOOLEAN;
            case IntSetting s -> PropertyType.INT;
            case LongSetting s -> PropertyType.LONG;
            case FloatSetting s -> PropertyType.FLOAT;
            case DoubleSetting s -> PropertyType.DOUBLE;
            case StringSetting s -> PropertyType.STRING;
            case OptionalIntSetting s -> PropertyType.STRING;
            case StringListSetting s -> PropertyType.STRING_LIST;
            case EnumSetting<?> s -> PropertyType.ENUM;
            case MaterialSetting s -> PropertyType.BLOCK;
            case ColorSetting s -> PropertyType.COLOR;
            default -> null;
        };
    }
}
