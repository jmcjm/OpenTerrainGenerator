package io.github.jmcjm.bte.client.editor.widget;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.settings.ConfigSection;
import io.github.jmcjm.bte.config.settings.preset.DimensionTravelSettings;
import io.github.jmcjm.bte.config.settings.preset.PlayerRuleSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/** The dimension rules and game rules of a world preset or of one dimension. A rule without a value stays as the layer below has it. */
public final class GameRuleRows {

    /** As it stands in the file: an empty text turns off what a weaker layer sets. An empty box leaves it. */
    private static final String OFF = "\"\"";
    private static final int WIDTH = 60;
    private static final int TEXT_WIDTH = 140;
    /** Related ones stand together, as in the class. */
    private static final List<Field> DIMENSION_RULES = Arrays.stream(WorldPresetConfig.DimensionRules.class.getFields()).toList();
    private static final List<Field> GAME_RULES = Arrays.stream(WorldPresetConfig.GameRules.class.getFields())
        .sorted(Comparator.comparing(Field::getName)).toList();
    private static final Map<Class<?>, Function<String, Object>> PARSERS = Map.of(
        Integer.class, Integer::valueOf, Double.class, Double::valueOf, String.class, text -> text.equals(OFF) ? "" : text);
    /** The help texts of the presets, which have the same settings. */
    private static final Map<String, String> HELP = new HashMap<>();
    static {
        Stream.of(DimensionTravelSettings.class, PlayerRuleSettings.class).flatMap(section -> ConfigSection.getSettings(section).values().stream())
            .forEach(setting -> HELP.put(setting.getName(), String.join(" ", setting.getDescription())));
    }

    private enum Choice { DEFAULT, ON, OFF }

    private GameRuleRows() {}

    public static List<RowList.Row> of(WorldPresetConfig.DimensionRules dimensionRules, WorldPresetConfig.GameRules gameRules, String search, Runnable onEdit) {
        List<RowList.Row> rows = new ArrayList<>();
        addBlock(rows, "rules.dimension", dimensionRules, DIMENSION_RULES, search, onEdit);
        addBlock(rows, "tab.game_rules", gameRules, GAME_RULES, search, onEdit);
        return rows;
    }

    private static void addBlock(List<RowList.Row> rows, String heading, Object rules, List<Field> fields, String search, Runnable onEdit) {
        String wanted = search.toLowerCase(Locale.ROOT);
        List<RowList.Row> found = fields.stream().filter(field -> field.getName().toLowerCase(Locale.ROOT).contains(wanted))
            .map(field -> row(rules, field, onEdit)).toList();
        if (found.isEmpty()) return;
        rows.add(RowList.Row.heading(EditorText.tr(heading)));
        rows.addAll(found);
    }

    public static int count(WorldPresetConfig.@Nullable GameRules rules) {
        return count(rules, GAME_RULES);
    }

    public static int count(WorldPresetConfig.@Nullable DimensionRules rules) {
        return count(rules, DIMENSION_RULES);
    }

    private static int count(@Nullable Object rules, List<Field> fields) {
        return rules == null ? 0 : (int) fields.stream().filter(field -> get(rules, field) != null).count();
    }

    private static RowList.Row row(Object rules, Field field, Runnable onEdit) {
        Component name = Component.literal(field.getName());
        MutableComponent help = Component.literal(HELP.getOrDefault(field.getName(), ""));
        if (field.getType() == String.class) help.append(" ").append(EditorText.tr("rules.turn_off"));
        RowList.Row row = new RowList.Row(name).tooltip(help);
        Object value = get(rules, field);
        if (field.getType() == Boolean.class) {
            Choice choice = value == null ? Choice.DEFAULT : (Boolean) value ? Choice.ON : Choice.OFF;
            return row.add(CycleButton.builder(GameRuleRows::text, choice).withValues(Choice.values()).displayOnlyValue().create(name, (button, chosen) -> {
                set(rules, field, chosen == Choice.DEFAULT ? null : chosen == Choice.ON);
                onEdit.run();
            }), WIDTH);
        }
        EditBox[] box = new EditBox[1];
        box[0] = EditorText.box(Minecraft.getInstance().font, name, value == null ? "" : value.equals("") ? OFF : value.toString(), text -> {
            try {
                Object typed = text.isBlank() ? null : PARSERS.get(field.getType()).apply(text.trim());
                box[0].setTextColor(EditBox.DEFAULT_TEXT_COLOR);
                set(rules, field, typed);
                onEdit.run();
            } catch (NumberFormatException e) {
                box[0].setTextColor(EditorText.RED);
            }
        });
        box[0].setHint(EditorText.gray(text(Choice.DEFAULT)));
        return row.add(box[0], field.getType() == String.class ? TEXT_WIDTH : WIDTH);
    }

    private static Component text(Choice choice) {
        return switch (choice) {
            case DEFAULT -> EditorText.tr("rules.default");
            case ON -> CommonComponents.OPTION_ON;
            case OFF -> CommonComponents.OPTION_OFF;
        };
    }

    private static @Nullable Object get(Object rules, Field field) {
        try {
            return field.get(rules);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object rules, Field field, @Nullable Object value) {
        try {
            field.set(rules, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
