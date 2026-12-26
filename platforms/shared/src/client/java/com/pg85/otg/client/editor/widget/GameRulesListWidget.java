package com.pg85.otg.client.editor.widget;

import com.pg85.otg.client.editor.data.PropertyType;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Searchable GameRule list; mutates the bound WorldPresetConfig.GameRules in place via reflection. */
public class GameRulesListWidget extends ScrollablePanel {

    private static final Logger LOG = LoggerFactory.getLogger(GameRulesListWidget.class);
    private static final int SEARCH_HEIGHT = 16;
    private static final int SEARCH_MARGIN = 6;

    private WorldPresetConfig.GameRules rules = new WorldPresetConfig.GameRules();
    private final SearchBoxWidget search;
    private final List<Field> allFields;
    private List<Field> visibleFields;
    private final List<GameRuleTriStateWidget> rowWidgets = new ArrayList<>();
    private String filter = "";
    private final Runnable onStructureChanged;

    public GameRulesListWidget(Runnable onStructureChanged) {
        super(GameRuleTriStateWidget.ROW_HEIGHT);
        this.onStructureChanged = onStructureChanged;
        this.allFields = enumerateRuleFields();
        this.visibleFields = new ArrayList<>(allFields);

        var font = Minecraft.getInstance().font;
        this.search = new SearchBoxWidget(font, 0, 0, 0, SEARCH_HEIGHT, "Search rules...");
        this.search.setOnTextChanged(text -> {
            filter = text == null ? "" : text.toLowerCase(Locale.ROOT);
            applyFilter();
            onStructureChanged.run();
        });
    }

    /** The search box stands above the rows, within the given height. */
    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y + SEARCH_HEIGHT + SEARCH_MARGIN, width, height - SEARCH_HEIGHT - SEARCH_MARGIN);
        EditBox box = search.getEditBox();
        box.setPosition(x, y);
        box.setWidth(width - 20);
    }

    public void setRules(WorldPresetConfig.GameRules rules) {
        this.rules = rules;
        rebuildRowWidgets();
    }

    @Override
    protected int getTotalItemCount() {
        return visibleFields.size();
    }

    private void applyFilter() {
        visibleFields = new ArrayList<>();
        for (Field f : allFields) {
            if (filter.isEmpty() || f.getName().toLowerCase(Locale.ROOT).contains(filter)) {
                visibleFields.add(f);
            }
        }
        clampScroll();
        rebuildRowWidgets();
    }

    private void rebuildRowWidgets() {
        rowWidgets.clear();
        for (Field f : visibleFields) {
            PropertyType type = f.getType() == Boolean.class ? PropertyType.BOOLEAN : PropertyType.INT;
            Object value;
            try {
                value = f.get(rules);
            } catch (IllegalAccessException e) {
                value = null;
            }
            Field captured = f;
            rowWidgets.add(new GameRuleTriStateWidget(
                f.getName(), type, value,
                newValue -> setFieldValue(captured, newValue)
            ));
        }
    }

    private void setFieldValue(Field field, Object value) {
        try {
            field.set(rules, value);
        } catch (IllegalAccessException e) {
            LOG.error("Failed to set rule {}: {}", field.getName(), e.getMessage());
        }
    }

    public EditBox getSearchEditBox() {
        return search.getEditBox();
    }

    /** EditBoxes for numeric GameRule inputs currently on-screen. Call after every scroll/filter change. */
    public List<EditBox> collectActiveEditBoxes() {
        List<EditBox> boxes = new ArrayList<>();
        int visibleRows = getMaxVisible();
        int start = scrollOffset;
        int end = Math.min(start + visibleRows, rowWidgets.size());
        for (int i = start; i < end; i++) {
            GameRuleTriStateWidget w = rowWidgets.get(i);
            w.init(x, y + (i - start) * itemHeight, width - 20);
            EditBox eb = w.getEditBox();
            if (eb != null) boxes.add(eb);
        }
        return boxes;
    }

    public void render(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(x, y, x + width, y + height, 0xFF1A1A1A);
        g.enableScissor(x, y, x + width, y + height);

        int visibleRows = getMaxVisible();
        int start = scrollOffset;
        int end = Math.min(start + visibleRows, rowWidgets.size());
        for (int i = start; i < end; i++) {
            GameRuleTriStateWidget w = rowWidgets.get(i);
            w.init(x, y + (i - start) * itemHeight, width - 20);
            w.render(g, mouseX, mouseY);
        }

        g.disableScissor();
        renderScrollbar(g);
    }

    /** Returns: 0 = not handled, 1 = handled (data change), 2 = handled (scroll only, not dirty). */
    public int mouseClickedResult(double mx, double my) {
        int before = scrollOffset;
        if (handleScrollbarClick(mx, my)) {
            if (scrollOffset != before) onStructureChanged.run();
            return 2;
        }
        int visibleRows = getMaxVisible();
        int start = scrollOffset;
        int end = Math.min(start + visibleRows, rowWidgets.size());
        for (int i = start; i < end; i++) {
            if (rowWidgets.get(i).mouseClicked(mx, my)) return 1;
        }
        return 0;
    }

    public boolean mouseDragged(double mx, double my) {
        int before = scrollOffset;
        boolean consumed = handleScrollbarDrag(mx, my);
        if (consumed && scrollOffset != before) {
            onStructureChanged.run();
        }
        return consumed;
    }

    public boolean mouseReleased() {
        return handleScrollbarRelease();
    }

    public boolean mouseScrolled(double mx, double my, double delta) {
        int before = scrollOffset;
        boolean consumed = handleMouseScrolled(mx, my, delta);
        if (consumed && scrollOffset != before) {
            onStructureChanged.run();
        }
        return consumed;
    }

    private static List<Field> enumerateRuleFields() {
        List<Field> fields = new ArrayList<>();
        for (Field f : WorldPresetConfig.GameRules.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType() != Boolean.class && f.getType() != Integer.class) continue;
            f.setAccessible(true);
            fields.add(f);
        }
        fields.sort(Comparator.comparing(Field::getName));
        return fields;
    }
}
