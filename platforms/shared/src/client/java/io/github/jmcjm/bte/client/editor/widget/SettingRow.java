package io.github.jmcjm.bte.client.editor.widget;

import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.Source;
import io.github.jmcjm.bte.client.editor.data.OverrideResolver.Resolved;
import io.github.jmcjm.bte.client.editor.data.PropertyDefinition;
import io.github.jmcjm.bte.client.editor.data.PropertyType;
import io.github.jmcjm.bte.client.editor.data.PropertyValue;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** One setting: its name, a widget that fits its type, and for a biome the button that says where the value comes from. */
public final class SettingRow extends RowList.Row {

    public static final int SOURCE_WIDTH = 56;
    private static final double MAX_RANGE_SHOWN = 1_000_000;

    private final PropertyDefinition definition;
    private final AbstractWidget editor;
    private boolean isRefreshing;

    private SettingRow(PropertyDefinition definition, String value, Consumer<String> onEdit) {
        super(Component.literal(definition.name()));
        this.definition = definition;
        this.editor = editor(definition, value, text -> {
            if (!isRefreshing) onEdit.accept(text);
        });
        tooltip(explanation(definition));
    }

    public static SettingRow of(PropertyValue property, int valueWidth, Runnable onEdit) {
        SettingRow row = new SettingRow(property.getDefinition(), property.getValue(), value -> {
            property.setValue(value);
            onEdit.run();
        });
        row.add(row.editor, valueWidth);
        return row;
    }

    /** The value a group sets for its biomes; {@code buttons} stand behind it. */
    public static SettingRow ofGroup(PropertyDefinition definition, String value, Consumer<String> onEdit) {
        SettingRow row = new SettingRow(definition, value, onEdit);
        row.labelAbove();
        row.addWide(row.editor);
        return row;
    }

    /** @param hasSource false when no group sets anything for this biome, so that no row needs the button */
    public static SettingRow ofBiome(PropertyValue property, int valueWidth, boolean hasSource, Supplier<Resolved> resolved, Consumer<Source> onSource, Runnable onEdit) {
        SettingRow row = new SettingRow(property.getDefinition(), property.getValue(), value -> {
            property.setValue(value);
            onEdit.run();
        });
        row.add(row.editor, valueWidth);

        if (!hasSource) return row;
        Resolved now = resolved.get();
        CycleButton<Source> source = CycleButton.builder(SettingRow::sourceName, now.source()).withValues(now.choices()).displayOnlyValue()
            .create(0, 0, SOURCE_WIDTH, 20, EditorText.tr("source", property.getDefinition().name()), (button, value) -> {
                onSource.accept(value);
                row.showSource(property, resolved.get(), button);
                onEdit.run();
            });
        // Without a value of a group there is nothing to choose; the empty place keeps the boxes in one column.
        source.setVisible(now.choices().size() > 1);
        row.add(source, SOURCE_WIDTH);
        row.showSource(property, now, source);
        return row;
    }

    private static Component sourceName(Source source) {
        return EditorText.tr(switch (source) {
            case OWN -> "source.own";
            case GROUP -> "source.group";
            case BOTH -> "source.both";
        });
    }

    private void showSource(PropertyValue property, Resolved resolved, AbstractWidget button) {
        boolean isFromGroup = resolved.source() == Source.GROUP;
        String groups = String.join(", ", resolved.groups());
        boolean isWaiting = resolved.inFile() != null;
        color(isWaiting ? EditorText.YELLOW : isFromGroup ? EditorText.GRAY : EditorText.WHITE);
        button.setTooltip(Tooltip.create(isWaiting ? EditorText.tr("source.waiting", groups, resolved.value()) : switch (resolved.source()) {
            case OWN -> EditorText.tr("source.own.tooltip");
            case GROUP -> EditorText.tr("source.group.tooltip", groups);
            case BOTH -> EditorText.tr("source.both.tooltip", groups, resolved.value());
        }));
        show(isFromGroup && !isWaiting ? resolved.value() : property.getValue());
        if (editor instanceof EditBox box) box.setEditable(!isFromGroup);
        else editor.active = !isFromGroup;
    }

    @SuppressWarnings("unchecked")
    private void show(String value) {
        isRefreshing = true;
        if (editor instanceof EditBox box) show(box, value);
        else ((CycleButton<String>) editor).setValue(listed(options(definition, value), value));
        isRefreshing = false;
    }

    private static void show(EditBox box, String value) {
        if (box.getValue().equals(value)) return;
        box.setMaxLength(Math.max(32767, 2 * value.length()));
        box.setValue(value);
        box.moveCursorToStart(false);
    }

    private static AbstractWidget editor(PropertyDefinition definition, String value, Consumer<String> onEdit) {
        Component name = Component.literal(definition.name());
        List<String> options = options(definition, value);
        if (!options.isEmpty()) {
            return CycleButton.builder(SettingRow::optionName, listed(options, value)).withValues(options).displayOnlyValue()
                .create(name, (button, chosen) -> onEdit.accept(chosen));
        }
        EditBox[] box = new EditBox[1];
        box[0] = EditorText.box(font(), name, value, text -> {
            box[0].setTextColor(isValid(definition, text) ? EditBox.DEFAULT_TEXT_COLOR : EditorText.RED);
            onEdit.accept(text);
        });
        if (!isValid(definition, value)) box[0].setTextColor(EditorText.RED);
        return box[0];
    }

    private static net.minecraft.client.gui.Font font() {
        return net.minecraft.client.Minecraft.getInstance().font;
    }

    /** What a button can choose from, or nothing when the setting needs a box. */
    private static List<String> options(PropertyDefinition definition, String value) {
        List<String> options = switch (definition.type()) {
            case BOOLEAN -> List.of("true", "false");
            case ENUM -> definition.enumValues() == null ? List.of() : definition.enumValues();
            default -> List.of();
        };
        if (options.isEmpty() || value == null || options.stream().anyMatch(value::equalsIgnoreCase)) return options;
        List<String> withUnknown = new ArrayList<>(options);
        withUnknown.addFirst(value);
        return withUnknown;
    }

    private static String listed(List<String> options, String value) {
        return options.stream().filter(option -> option.equalsIgnoreCase(value)).findFirst().orElse(options.getFirst());
    }

    private static Component optionName(String option) {
        return switch (option) {
            case "true" -> CommonComponents.OPTION_ON;
            case "false" -> CommonComponents.OPTION_OFF;
            default -> Component.literal(option);
        };
    }

    /** Whether BTE takes the text as it is; a number outside of the range becomes the nearest one inside. */
    private static boolean isValid(PropertyDefinition definition, String text) {
        try {
            return switch (definition.type()) {
                case INT, LONG -> isInRange(definition, Long.parseLong(text.trim()));
                case FLOAT, DOUBLE -> isInRange(definition, Double.parseDouble(text.trim()));
                default -> true;
            };
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean isInRange(PropertyDefinition definition, double number) {
        return (definition.min() == null || number >= Double.parseDouble(definition.min()))
            && (definition.max() == null || number <= Double.parseDouble(definition.max()));
    }

    /** The description, and the range unless it is only the limit of the number type. */
    private static Component explanation(PropertyDefinition definition) {
        MutableComponent text = Component.literal(description(definition));
        if (definition.min() == null || definition.max() == null || Double.parseDouble(definition.max()) > MAX_RANGE_SHOWN) return text;
        return (text.getString().isEmpty() ? text : text.append("\n")).append(EditorText.tr("range", definition.min(), definition.max()));
    }

    public static String description(PropertyDefinition definition) {
        return definition.comment() == null ? "" : definition.comment().strip();
    }

    /** The width of the value: texts and lists get half of the row, a button as much as its longest option needs. */
    public static int valueWidth(PropertyDefinition definition, int smallest, int rowWidth) {
        // With room for a number such as -46.80000000000001 where the names leave it.
        int least = Math.clamp(rowWidth - 260, smallest, Math.max(smallest, 130));
        return switch (definition.type()) {
            case STRING, STRING_LIST, BLOCK -> Math.max(least, rowWidth / 2);
            case ENUM -> Math.clamp(options(definition, null).stream().mapToInt(option -> font().width(option) + 10).max().orElse(0), least, Math.max(least, rowWidth / 2));
            default -> least;
        };
    }
}
