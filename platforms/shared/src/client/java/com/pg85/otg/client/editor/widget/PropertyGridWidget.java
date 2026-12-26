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

    private int x, y, width, height;
    private boolean visible;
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

    public PropertyGridWidget(PropertyGridMode mode) {
        this.mode = mode;
    }

    public void hide() {
        visible = false;
        closeDropdown();
    }

    public boolean isVisible() { return visible; }

    public void setOnValueChanged(Consumer<PropertyValue> callback) { this.onValueChanged = callback; }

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

    /** Places the grid and shows the properties. It stays on the tab, search text and row where it was. */
    public void init(Font font, int x, int y, int width, int height, List<PropertyValue> properties) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.visible = true;
        this.allProperties = properties;
        closeDropdown();
        PropertyCategory shownCategory = selectedCategory();

        categories = properties.stream()
            .map(p -> p.getDefinition().category())
            .distinct()
            .collect(Collectors.toList());

        tabs = new CategoryTabsWidget(x, y, width, 18);
        tabs.setCategories(categories.stream().map(PropertyCategory::getDisplayName).collect(Collectors.toList()));
        tabs.setSelectedIndex(Math.max(0, categories.indexOf(shownCategory)));
        tabs.setOnSelect(idx -> { scrollOffset = 0; rebuildRows(font); });

        int searchY = y + tabs.getRenderedHeight() + 4;
        searchBox = new SearchBoxWidget(font, x + 4, searchY, Math.min(200, width - 8), 16, "Search properties...");
        searchBox.getEditBox().setValue(searchFilter);
        searchBox.setOnTextChanged(text -> { searchFilter = text; scrollOffset = 0; rebuildRows(font); });

        clampScroll();
        rebuildRows(font);
    }

    private void rebuildRows(Font font) {
        activeEditBoxes.clear();

        List<PropertyValue> filtered = filteredProperties();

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
        if (!visible) return;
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
        if (!visible) return false;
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

        if (tabs.mouseClicked(mouseX, mouseY)) return true;
        for (PropertyRowWidget row : visibleRows) {
            if (row.mouseClicked(mouseX, mouseY)) return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!visible) return false;
        if (activeDropdown != null && activeDropdown.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }

        if (mouseX < x || mouseX > x + width || mouseY < y || mouseY > y + height) return false;
        closeDropdown();
        Font font = Minecraft.getInstance().font;
        scrollOffset -= (int) delta;
        clampScroll();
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

    private PropertyCategory selectedCategory() {
        return categories.isEmpty() ? null : categories.get(tabs.getSelectedIndex());
    }

    private List<PropertyValue> filteredProperties() {
        PropertyCategory selectedCat = selectedCategory();
        return allProperties.stream()
            .filter(p -> p.getDefinition().category() == selectedCat)
            .filter(p -> searchFilter.isEmpty() || p.getDefinition().name().toLowerCase().contains(searchFilter.toLowerCase()))
            .collect(Collectors.toList());
    }

    private void clampScroll() {
        scrollOffset = Math.clamp(scrollOffset, 0, Math.max(0, filteredProperties().size() - getMaxVisibleRows()));
    }

    private int rowsTop() {
        return y + tabs.getRenderedHeight() + 26;
    }

    private int getMaxVisibleRows() {
        return Math.max(1, (y + height - BOTTOM_MARGIN - rowsTop()) / PropertyRowWidget.ROW_HEIGHT);
    }

    public EditBox getSearchEditBox() { return searchBox.getEditBox(); }
}
