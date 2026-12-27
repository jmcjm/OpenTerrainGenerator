package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.PropertyCategory;
import io.github.jmcjm.bte.client.editor.data.PropertyDefinition;
import io.github.jmcjm.bte.client.editor.data.PropertyValue;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.SettingRow;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The settings of the preset itself, by category; a search goes through all of them. */
final class SettingsTab extends EditorTab {

    private static final int CATEGORY_WIDTH = 130;
    private static final int NARROW_CATEGORY_WIDTH = 104;
    private static final int MAX_WIDTH = 900;

    private final WorkspaceScreen screen;
    private final EditBox search;
    private final TextList<PropertyCategory> categories = add(new TextList<>());
    private final RowList rows = add(new RowList());
    private int rowsWidth;

    SettingsTab(WorkspaceScreen screen) {
        this.screen = screen;
        search = add(EditorText.searchBox(font, EditorText.tr("search"), text -> fill(false)));
        List<PropertyCategory> all = screen.workspace().getSettings().stream().map(property -> property.getDefinition().category())
            .distinct().sorted().toList();
        categories.setEntries(all.stream().map(category -> new TextList.Entry<>(category, name(category))).toList());
        categories.select(all.isEmpty() ? null : all.getFirst());
        categories.setOnSelect(category -> {
            if (search.getValue().isEmpty()) fill(false);
            else search.setValue("");
        });
    }

    static Component name(PropertyCategory category) {
        return EditorText.tr("category." + category.name().toLowerCase(Locale.ROOT));
    }

    private void fill(boolean keepPlace) {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        List<RowList.Row> shown = new ArrayList<>();
        PropertyCategory heading = null;
        for (PropertyValue property : screen.workspace().getSettings().stream()
                .sorted((a, b) -> a.getDefinition().category().compareTo(b.getDefinition().category())).toList()) {
            PropertyDefinition definition = property.getDefinition();
            if (wanted.isEmpty() ? definition.category() != categories.getSelectedValue()
                : !definition.name().toLowerCase(Locale.ROOT).contains(wanted)) continue;
            if (!wanted.isEmpty() && heading != definition.category()) {
                heading = definition.category();
                shown.add(RowList.Row.heading(name(heading)));
            }
            shown.add(SettingRow.of(property, SettingRow.valueWidth(definition, 100, rowsWidth), screen::edited).note(Component.literal(SettingRow.description(definition))));
        }
        rows.setRows(shown, keepPlace);
    }

    @Override
    protected void opened() {
        fill(true);
    }

    @Override
    protected void arrange(int x, int y, int width, int height) {
        // Names and values would stand too far apart.
        int unused = Math.max(0, width - MAX_WIDTH);
        x += unused / 2;
        width -= unused;
        int left = width < 500 ? NARROW_CATEGORY_WIDTH : CATEGORY_WIDTH;
        place(search, x, y, left, 20);
        categories.updateSizeAndPosition(left, height - 24, x, y + 24);
        int rowsX = x + left + 2 * GAP;
        int newWidth = x + width - rowsX;
        rows.updateSizeAndPosition(newWidth, height, rowsX, y);
        if (newWidth != rowsWidth) {
            rowsWidth = newWidth;
            fill(true);
        }
    }
}
