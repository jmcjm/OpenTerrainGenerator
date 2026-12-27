package io.github.jmcjm.bte.client.editor.widget;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The game rules of a world preset or of one dimension. A rule without a value stays as the world has it. */
public final class GameRuleRows {

    private static final int WIDTH = 60;
    private static final List<Field> FIELDS = Arrays.stream(WorldPresetConfig.GameRules.class.getFields())
        .filter(field -> !Modifier.isStatic(field.getModifiers()) && (field.getType() == Boolean.class || field.getType() == Integer.class))
        .sorted(Comparator.comparing(Field::getName)).toList();

    private enum Choice { DEFAULT, ON, OFF }

    private GameRuleRows() {}

    public static List<RowList.Row> of(WorldPresetConfig.GameRules rules, String search, Runnable onEdit) {
        String wanted = search.toLowerCase(Locale.ROOT);
        return FIELDS.stream().filter(field -> field.getName().toLowerCase(Locale.ROOT).contains(wanted))
            .map(field -> row(rules, field, onEdit)).toList();
    }

    public static int count(WorldPresetConfig.@Nullable GameRules rules) {
        return rules == null ? 0 : (int) FIELDS.stream().filter(field -> get(rules, field) != null).count();
    }

    private static RowList.Row row(WorldPresetConfig.GameRules rules, Field field, Runnable onEdit) {
        Component name = Component.literal(field.getName());
        RowList.Row row = new RowList.Row(name);
        Object value = get(rules, field);
        if (field.getType() == Boolean.class) {
            Choice choice = value == null ? Choice.DEFAULT : (Boolean) value ? Choice.ON : Choice.OFF;
            return row.add(CycleButton.builder(GameRuleRows::text, choice).withValues(Choice.values()).displayOnlyValue().create(name, (button, chosen) -> {
                set(rules, field, chosen == Choice.DEFAULT ? null : chosen == Choice.ON);
                onEdit.run();
            }), WIDTH);
        }
        EditBox[] box = new EditBox[1];
        box[0] = EditorText.box(Minecraft.getInstance().font, name, value == null ? "" : value.toString(), text -> {
            try {
                Integer number = text.isBlank() ? null : Integer.valueOf(text.trim());
                box[0].setTextColor(EditBox.DEFAULT_TEXT_COLOR);
                set(rules, field, number);
                onEdit.run();
            } catch (NumberFormatException e) {
                box[0].setTextColor(EditorText.RED);
            }
        });
        box[0].setHint(EditorText.gray(text(Choice.DEFAULT)));
        return row.add(box[0], WIDTH);
    }

    private static Component text(Choice choice) {
        return switch (choice) {
            case DEFAULT -> EditorText.tr("rules.default");
            case ON -> CommonComponents.OPTION_ON;
            case OFF -> CommonComponents.OPTION_OFF;
        };
    }

    private static @Nullable Object get(WorldPresetConfig.GameRules rules, Field field) {
        try {
            return field.get(rules);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(WorldPresetConfig.GameRules rules, Field field, @Nullable Object value) {
        try {
            field.set(rules, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
