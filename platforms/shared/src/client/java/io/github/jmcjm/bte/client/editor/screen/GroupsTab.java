package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner;
import io.github.jmcjm.bte.client.editor.data.BiomeGroupData;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.GroupPropertyOverride;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace;
import io.github.jmcjm.bte.client.editor.data.PropertyDefinition;
import io.github.jmcjm.bte.client.editor.data.PropertyType;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.SettingRow;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;

/** The biome groups: where their biomes come, which biomes are in them, and the values that they set for these biomes. */
final class GroupsTab extends EditorTab {

    private static final int GROUP_WIDTH = 130;
    private static final int VALUES_WIDTH = 170;
    private static final int MAX_WIDTH = 1100;
    /** Below this the biomes and the values take turns, and the list of groups is a button. */
    private static final int WIDE = 560;

    /** What the value of a group does; one button for the two flags of .btstudio.json. */
    private enum Mode { REPLACE, ADD, ALWAYS }

    private record NumberBox(StringWidget label, EditBox box) {}

    private final WorkspaceScreen screen;
    private final PresetWorkspace workspace;
    private final TextList<BiomeGroupData> groups = add(new TextList<>());
    private final Button choose;
    private final CycleButton<Boolean> page;
    private final Button create;
    private final Button delete;
    private final List<NumberBox> numbers;
    private final EditBox search;
    private final Button addBiomes;
    private final RowList biomes = add(new RowList());
    private final StringWidget valuesTitle;
    private final RowList values = add(new RowList());
    private final Button addValue;
    /** What Save does with the values. */
    private final MultiLineTextWidget note;
    private final StringWidget hint;

    private BiomeGroupData selected;
    private boolean isShowing;
    private int x, y, width, height;

    GroupsTab(WorkspaceScreen screen) {
        this.screen = screen;
        this.workspace = screen.workspace();
        groups.setOnSelect(this::select);
        choose = button(Component.empty(), this::chooseGroup);
        page = add(CycleButton.booleanBuilder(EditorText.tr("groups.values"), EditorText.tr("groups.biomes"), false)
            .create(EditorText.tr("page"), (button, value) -> arrange(x, y, width, height)));
        create = button(EditorText.tr("new"), this::newGroup);
        delete = button(EditorText.tr("delete"), this::askDelete);
        numbers = List.of(
            number("depth", value -> selected.setGenerationDepth((int) value), true),
            number("rarity", value -> selected.setRarity((int) value), true),
            number("min_temp", value -> selected.setMinTemp(value), false),
            number("max_temp", value -> selected.setMaxTemp(value), false));
        search = add(EditorText.searchBox(font, EditorText.tr("groups.search"), text -> fillBiomes(false)));
        addBiomes = button(EditorText.tr("groups.add_biomes"), this::addBiomes);
        valuesTitle = add(new StringWidget(EditorText.gray(EditorText.tr("groups.values.title")), font));
        addValue = button(EditorText.tr("groups.add_value"), this::addValue);
        addValue.setTooltip(EditorText.tip("groups.values.tooltip"));
        note = add(new MultiLineTextWidget(Component.empty(), font).setMaxRows(2));
        hint = add(new StringWidget(EditorText.gray(EditorText.tr("groups.none")), font));
        fillGroups();
        if (!workspace.getGroups().isEmpty()) select(workspace.getGroups().getFirst());
    }

    /** @param files how many biome files Save changes because of their groups */
    void edited(int files) {
        note.setMessage(files == 0 ? EditorText.gray(EditorText.tr("groups.note"))
            : EditorText.tr("groups.note.files", WorkspaceScreen.count("count.files", files)).withColor(EditorText.YELLOW));
    }

    private NumberBox number(String name, DoubleConsumer onEdit, boolean isWhole) {
        Component text = EditorText.tr("groups." + name);
        EditBox[] box = new EditBox[1];
        box[0] = EditorText.box(font, text, "", value -> {
            try {
                double number = value.isBlank() && !isWhole ? 0 : isWhole ? Integer.parseInt(value.trim()) : Double.parseDouble(value.trim());
                box[0].setTextColor(EditBox.DEFAULT_TEXT_COLOR);
                if (isShowing || selected == null) return;
                onEdit.accept(number);
                fillGroups();
                screen.edited();
            } catch (NumberFormatException e) {
                box[0].setTextColor(EditorText.RED);
            }
        });
        box[0].setTooltip(EditorText.tip("groups." + name + ".tooltip"));
        return new NumberBox(add(new StringWidget(EditorText.gray(text), font)), add(box[0]));
    }

    private void fillGroups() {
        groups.setEntries(workspace.getGroups().stream().map(group -> new TextList.Entry<>(group,
            Component.literal(group.getName()), EditorText.tr("groups.line", group.getRarity(), group.getBiomes().size()))).toList());
        groups.select(selected);
    }

    private void select(BiomeGroupData group) {
        selected = group;
        groups.select(group);
        choose.setMessage(EditorText.tr("groups.current", group == null ? "-" : group.getName()));
        isShowing = true;
        if (group != null) {
            numbers.get(0).box().setValue(String.valueOf(group.getGenerationDepth()));
            numbers.get(1).box().setValue(String.valueOf(group.getRarity()));
            boolean hasTemperature = group.getMinTemp() != 0 || group.getMaxTemp() != 0;
            numbers.get(2).box().setValue(hasTemperature ? String.valueOf(group.getMinTemp()) : "");
            numbers.get(3).box().setValue(hasTemperature ? String.valueOf(group.getMaxTemp()) : "");
        }
        isShowing = false;
        search.setValue("");
        fillBiomes(false);
        fillValues(false);
        if (width > 0) arrange(x, y, width, height);
    }

    private void fillBiomes(boolean keepPlace) {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        List<RowList.Row> rows = new ArrayList<>();
        if (selected != null) {
            for (String biome : selected.getBiomes()) {
                if (!biome.toLowerCase(Locale.ROOT).contains(wanted)) continue;
                rows.add(new RowList.Row(Component.literal(biome)).add(remove(biome, () -> {
                    selected.getBiomes().remove(biome);
                    fillGroups();
                    fillBiomes(true);
                    screen.edited();
                }), 20));
            }
        }
        biomes.setRows(rows, keepPlace);
    }

    static Button remove(String name, Runnable action) {
        return Button.builder(Component.literal("X"), button -> action.run()).tooltip(EditorText.tip("remove", name)).build();
    }

    private void fillValues(boolean keepPlace) {
        List<RowList.Row> rows = new ArrayList<>();
        if (selected != null) {
            workspace.getGroupValues(selected).forEach((name, value) -> rows.add(valueRow(name, value)));
        }
        values.setRows(rows, keepPlace);
        if (workspace.getValuesProblem() != null) {
            addValue.active = false;
            addValue.setTooltip(Tooltip.create(Component.literal(workspace.getValuesProblem())));
        }
    }

    private RowList.Row valueRow(String name, GroupPropertyOverride value) {
        PropertyDefinition definition = workspace.getBiomeDefinitions().getOrDefault(name,
            new PropertyDefinition(name, PropertyType.STRING, null, "", null, null, null, null));
        SettingRow row = SettingRow.ofGroup(definition, value.value() == null ? "" : value.value(), text -> change(name, text, null));
        List<Mode> modes = definition.type() == PropertyType.STRING_LIST ? List.of(Mode.values()) : List.of(Mode.REPLACE, Mode.ALWAYS);
        Mode mode = value.opv() ? Mode.ALWAYS : value.merge() && modes.contains(Mode.ADD) ? Mode.ADD : Mode.REPLACE;
        row.add(CycleButton.builder((Mode choice) -> EditorText.tr("mode." + choice.name().toLowerCase(Locale.ROOT)), mode).withValues(modes)
            .displayOnlyValue().withTooltip(choice -> EditorText.tip("mode." + choice.name().toLowerCase(Locale.ROOT) + ".tooltip"))
            .create(EditorText.tr("mode"), (button, choice) -> change(name, null, choice)), 50);
        row.add(remove(name, () -> {
            workspace.setGroupValue(selected, name, null);
            fillValues(true);
            screen.edited();
        }), 20);
        return row;
    }

    /** @param text null keeps the value; @param mode null keeps both flags as they are in the file */
    private void change(String name, String text, Mode mode) {
        GroupPropertyOverride old = workspace.getGroupValues(selected).get(name);
        workspace.setGroupValue(selected, name, new GroupPropertyOverride(text != null ? text : old.value(), true,
            mode == null ? old.merge() : mode == Mode.ADD, mode == null ? old.opv() : mode == Mode.ALWAYS));
        screen.edited();
    }

    private void chooseGroup() {
        AskScreen.show(ChoiceScreen.one(EditorText.tr("groups.choose"), screen, workspace.getGroups().stream()
            .map(group -> new TextList.Entry<>(group, Component.literal(group.getName()))).toList(), selected, this::select));
    }

    private void newGroup() {
        AskScreen.show(new NameScreen(EditorText.tr("groups.new"), screen, "", name ->
            workspace.getGroups().stream().anyMatch(group -> group.getName().equalsIgnoreCase(name)) ? EditorText.tr("name.taken")
                : name.matches("[^,()]*") ? null : EditorText.tr("name.characters"),
            name -> {
                BiomeGroupData group = workspace.addGroup(name);
                selected = group;
                fillGroups();
                select(group);
                groups.reveal(group);
                screen.edited();
            }));
    }

    private void askDelete() {
        if (selected == null) return;
        AskScreen.show(AskScreen.confirm(screen, EditorText.tr("groups.delete", selected.getName()), EditorText.tr("groups.delete.text"),
            EditorText.tr("delete"), () -> {
                List<BiomeGroupData> before = workspace.getGroups();
                int index = before.indexOf(selected);
                workspace.deleteGroup(selected);
                List<BiomeGroupData> left = workspace.getGroups();
                selected = left.isEmpty() ? null : left.get(Math.min(index, left.size() - 1));
                fillGroups();
                select(selected);
                screen.edited();
                AskScreen.show(screen);
            }));
    }

    private void addBiomes() {
        List<String> others = workspace.getBiomes().stream().map(BiomeFileScanner.BiomeEntry::name)
            .filter(name -> !selected.getBiomes().contains(name)).toList();
        AskScreen.show(ChoiceScreen.several(EditorText.tr("groups.add_biomes.title", selected.getName()), screen, ChoiceScreen.names(others), chosen -> {
            selected.getBiomes().addAll(chosen);
            search.setValue("");
            fillGroups();
            fillBiomes(true);
            biomes.setScrollAmount(Double.MAX_VALUE);
            screen.edited();
        }));
    }

    private void addValue() {
        Map<String, GroupPropertyOverride> present = workspace.getGroupValues(selected);
        List<TextList.Entry<PropertyDefinition>> settings = workspace.getBiomeDefinitions().values().stream()
            .filter(definition -> !present.containsKey(definition.name()))
            .map(definition -> new TextList.Entry<>(definition, List.of(Component.literal(definition.name())), BiomesTab.pageName(definition), 0)).toList();
        AskScreen.show(ChoiceScreen.one(EditorText.tr("groups.add_value.title", selected.getName()), screen, settings, null, definition -> {
            String value = definition.defaultValue() == null ? "" : definition.defaultValue();
            workspace.setGroupValue(selected, definition.name(), new GroupPropertyOverride(value, true, false, false));
            fillValues(true);
            values.setScrollAmount(Double.MAX_VALUE);
            screen.edited();
        }));
    }

    @Override
    protected void opened() {
        fillGroups();
        fillBiomes(true);
        fillValues(true);
    }

    @Override
    protected void arrange(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        // Names and values would stand too far apart.
        int unused = Math.max(0, width - MAX_WIDTH);
        x += unused / 2;
        width -= unused;
        int groupWidth = EditorScreen.grow(width, GROUP_WIDTH, 0.2, 200);
        int wideValues = EditorScreen.grow(width, VALUES_WIDTH, 0.4, 330);
        hideAll();
        boolean isWide = width >= WIDE;
        boolean showsValues = isWide || page.getValue();
        boolean showsBiomes = isWide || !page.getValue();
        int top = y;
        int middleX = x;
        int middleWidth = width;
        if (isWide) {
            groups.setVisible(true);
            groups.updateSizeAndPosition(groupWidth, height - 24, x, y);
            int half = (groupWidth - GAP) / 2;
            place(create, x, y + height - 20, half, 20);
            place(delete, x + half + GAP, y + height - 20, half, 20);
            middleX = x + groupWidth + 2 * GAP;
            middleWidth = width - groupWidth - wideValues - 4 * GAP;
        } else {
            int rest = width - 2 * (44 + GAP);
            place(choose, x, y, rest * 3 / 5 - GAP, 20);
            place(page, x + rest * 3 / 5, y, rest - rest * 3 / 5, 20);
            place(create, x + rest + GAP, y, 44, 20);
            place(delete, x + rest + 2 * GAP + 44, y, 44, 20);
            top = y + 24;
        }
        delete.active = selected != null;
        choose.active = !workspace.getGroups().isEmpty();
        if (selected == null) {
            place(hint, middleX, top + 4, middleWidth, 9);
            return;
        }
        int bottom = y + height;
        if (showsBiomes) {
            int each = (middleWidth - 3 * GAP) / 4;
            for (int i = 0; i < 4; i++) {
                NumberBox number = numbers.get(i);
                int numberX = middleX + i * (each + GAP);
                place(number.label(), numberX, top, each, 9);
                place(number.box(), numberX, top + 10, each, 20);
            }
            int addWidth = Math.min(95, middleWidth / 3);
            place(search, middleX, top + 34, middleWidth - addWidth - GAP, 20);
            place(addBiomes, middleX + middleWidth - addWidth, top + 34, addWidth, 20);
            biomes.setVisible(true);
            biomes.updateSizeAndPosition(middleWidth, bottom - top - 58, middleX, top + 58);
        }
        if (showsValues) {
            int valuesX = isWide ? x + width - wideValues : x;
            int valuesWidth = isWide ? wideValues : width;
            int noteHeight = isWide ? 18 : 9;
            place(valuesTitle, valuesX, top, valuesWidth, 9);
            values.setVisible(true);
            values.updateSizeAndPosition(valuesWidth, bottom - top - 38 - noteHeight, valuesX, top + 10);
            note.setVisible(true);
            note.setMaxWidth(valuesWidth).setPosition(valuesX, bottom - 24 - noteHeight);
            place(addValue, valuesX, bottom - 20, valuesWidth, 20);
        }
    }
}
