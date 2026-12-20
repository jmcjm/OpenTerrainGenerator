package com.pg85.otg.client.editor.widget;

import com.pg85.otg.client.editor.data.PropertyCategory;
import com.pg85.otg.client.editor.data.PropertyValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class PropertyGridWidget {

    private static final int BOTTOM_MARGIN = 4;

    private final int x, y, width, height;
    private final PropertyGridMode mode;

    private List<PropertyValue> allProperties = List.of();
    private CategoryTabsWidget tabs;
    private SearchBoxWidget searchBox;

    private List<PropertyCategory> categories = List.of();
    private List<PropertyRowWidget> visibleRows = List.of();
    private int scrollOffset = 0;
    private String searchFilter = "";
    private Consumer<PropertyValue> onValueChanged;

    private List<EditBox> activeEditBoxes = new ArrayList<>();

    // Dropdown state — only one open at a time
    private DropdownWidget activeDropdown;
    private PropertyRowWidget dropdownOwner;

    public PropertyGridWidget(int x, int y, int width, int height, PropertyGridMode mode) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.mode = mode;
    }

    public void setOnValueChanged(Consumer<PropertyValue> callback) { this.onValueChanged = callback; }
    public List<EditBox> getActiveEditBoxes() { return activeEditBoxes; }

    /** Swaps the registered EditBoxes after a scroll or tab change. */
    public void syncEditBoxes(List<EditBox> registered,
                               java.util.function.Consumer<EditBox> removeAction,
                               java.util.function.Consumer<EditBox> addAction) {
        for (EditBox eb : registered) removeAction.accept(eb);
        registered.clear();
        for (EditBox eb : activeEditBoxes) {
            addAction.accept(eb);
            registered.add(eb);
        }
    }

    public void init(Font font, List<PropertyValue> properties) {
        this.allProperties = properties;

        categories = properties.stream()
            .map(p -> p.getDefinition().category())
            .distinct()
            .collect(Collectors.toList());

        tabs = new CategoryTabsWidget(x, y, width, 18);
        tabs.setCategories(categories.stream().map(PropertyCategory::getDisplayName).collect(Collectors.toList()));
        tabs.setOnSelect(idx -> { scrollOffset = 0; rebuildRows(font); });

        int searchY = y + tabs.getRenderedHeight() + 4;
        searchBox = new SearchBoxWidget(font, x + 4, searchY, Math.min(200, width - 8), 16, "Search properties...");
        searchBox.setOnTextChanged(text -> { searchFilter = text; scrollOffset = 0; rebuildRows(font); });

        rebuildRows(font);
    }

    private void rebuildRows(Font font) {
        activeEditBoxes.clear();

        PropertyCategory selectedCat = categories.isEmpty() ? null : categories.get(tabs.getSelectedIndex());
        List<PropertyValue> filtered = allProperties.stream()
            .filter(p -> p.getDefinition().category() == selectedCat)
            .filter(p -> searchFilter.isEmpty() || p.getDefinition().name().toLowerCase().contains(searchFilter.toLowerCase()))
            .collect(Collectors.toList());

        int rowY = rowsTop();
        int maxRows = getMaxVisibleRows();

        visibleRows = new ArrayList<>();
        for (int i = scrollOffset; i < filtered.size() && visibleRows.size() < maxRows; i++) {
            PropertyValue pv = filtered.get(i);
            PropertyRowWidget row = new PropertyRowWidget(pv, mode.showOverride(), mode.showMerge(), mode.showOpv());
            int ry = rowY + visibleRows.size() * PropertyRowWidget.ROW_HEIGHT;
            row.init(font, x, ry, width);
            row.setOnValueChanged(val -> {
                pv.setValue(val);
                if (onValueChanged != null) onValueChanged.accept(pv);
            });
            row.setOnDropdownRequested(this::openDropdown);
            if (row.getEditBox() != null) {
                activeEditBoxes.add(row.getEditBox());
            }
            visibleRows.add(row);
        }
    }

    /** Shows the properties' current values in the visible rows' edit boxes. */
    public void refreshValues() {
        for (PropertyRowWidget row : visibleRows) row.refreshValue();
    }

    /**
     * Grid background, tabs and rows. Call before the screen's widgets are extracted:
     * the 26.3 GUI draws in submission order, so anything submitted after the row
     * EditBoxes would cover them.
     */
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (tabs == null) return;
        graphics.fill(x, y, x + width, y + height, 0xFF222222);
        tabs.render(graphics);

        graphics.enableScissor(x, rowsTop(), x + width, y + height - BOTTOM_MARGIN);
        for (PropertyRowWidget row : visibleRows) {
            row.render(graphics, mouseX, mouseY);
        }
        graphics.disableScissor();
    }

    /** Dropdown overlay. Call after the screen's widgets so it covers the row EditBoxes. */
    public void renderOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (activeDropdown != null) {
            activeDropdown.render(graphics, mouseX, mouseY);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (activeDropdown != null) {
            String selected = activeDropdown.mouseClicked(mouseX, mouseY);
            if (selected != null && dropdownOwner != null) {
                dropdownOwner.getProperty().setValue(selected);
                if (onValueChanged != null) onValueChanged.accept(dropdownOwner.getProperty());
            }
            // Close dropdown on any click (inside = selected, outside = cancelled)
            closeDropdown();
            return true;
        }

        if (tabs == null) return false;
        if (tabs.mouseClicked(mouseX, mouseY)) return true;
        for (PropertyRowWidget row : visibleRows) {
            if (row.mouseClicked(mouseX, mouseY)) return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (activeDropdown != null && activeDropdown.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }

        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) return false;
        closeDropdown();
        Font font = Minecraft.getInstance().font;
        int maxScroll = Math.max(0, getFilteredCount() - getMaxVisibleRows());
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) delta));
        rebuildRows(font);
        return true;
    }

    private void openDropdown(PropertyRowWidget row) {
        var vals = row.getProperty().getDefinition().enumValues();
        if (vals == null || vals.isEmpty()) return;
        dropdownOwner = row;
        activeDropdown = new DropdownWidget(
            row.getEnumBoxX(), row.getEnumBoxY(),
            row.getEnumBoxWidth(), vals,
            row.getProperty().getValue()
        );
    }

    private void closeDropdown() {
        activeDropdown = null;
        dropdownOwner = null;
    }

    public boolean hasActiveDropdown() { return activeDropdown != null; }

    private int getFilteredCount() {
        PropertyCategory selectedCat = categories.isEmpty() ? null : categories.get(tabs.getSelectedIndex());
        return (int) allProperties.stream()
            .filter(p -> p.getDefinition().category() == selectedCat)
            .filter(p -> searchFilter.isEmpty() || p.getDefinition().name().toLowerCase().contains(searchFilter.toLowerCase()))
            .count();
    }

    private int rowsTop() {
        return y + tabs.getRenderedHeight() + 26;
    }

    private int getMaxVisibleRows() {
        return Math.max(1, (y + height - BOTTOM_MARGIN - rowsTop()) / PropertyRowWidget.ROW_HEIGHT);
    }

    public EditBox getSearchEditBox() { return searchBox.getEditBox(); }
}
