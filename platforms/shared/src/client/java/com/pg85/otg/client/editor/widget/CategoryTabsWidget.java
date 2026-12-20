package com.pg85.otg.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;

import java.util.List;
import java.util.function.IntConsumer;

public class CategoryTabsWidget {

    private static final int PADDING = 16;
    private static final int TIGHT_PADDING = 6;
    private static final int GAP = 2;

    private final int x, y, height;
    private final int maxWidth;
    private List<String> categories;
    private int selectedIndex = 0;
    private IntConsumer onSelect;
    /** Per tab: x, y, width. Tabs shrink their padding and then wrap onto more rows to stay within maxWidth. */
    private int[][] tabRects = new int[0][];
    private int rows = 1;

    public CategoryTabsWidget(int x, int y, int maxWidth, int height) {
        this.x = x;
        this.y = y;
        this.maxWidth = maxWidth;
        this.height = height;
    }

    public void setCategories(List<String> categories) {
        this.categories = categories;
        layout(Minecraft.getInstance().font);
    }
    public void setSelectedIndex(int index) { this.selectedIndex = index; }
    public void setOnSelect(IntConsumer onSelect) { this.onSelect = onSelect; }
    public int getSelectedIndex() { return selectedIndex; }

    private void layout(Font font) {
        rows = 1;
        if (categories == null) {
            tabRects = new int[0][];
            return;
        }
        int total = 0;
        for (String label : categories) total += font.width(label) + PADDING + GAP;
        int padding = total - GAP > maxWidth ? TIGHT_PADDING : PADDING;

        tabRects = new int[categories.size()][];
        int tabX = x;
        int tabY = y;
        for (int i = 0; i < categories.size(); i++) {
            int tabW = font.width(categories.get(i)) + padding;
            if (tabX > x && tabX + tabW > x + maxWidth) {
                tabX = x;
                tabY += height + GAP;
                rows++;
            }
            tabRects[i] = new int[]{tabX, tabY, tabW};
            tabX += tabW + GAP;
        }
    }

    public void render(GuiGraphicsExtractor graphics) {
        if (categories == null) return;
        Font font = Minecraft.getInstance().font;

        for (int i = 0; i < categories.size(); i++) {
            String label = categories.get(i);
            int tabX = tabRects[i][0], tabY = tabRects[i][1], tabW = tabRects[i][2];
            int textX = tabX + (tabW - font.width(label)) / 2;

            if (i == selectedIndex) {
                graphics.fill(tabX, tabY, tabX + tabW, tabY + height, 0xFF2A3A2A);
                graphics.outline(tabX, tabY, tabW, height, 0xFF4A7A4A);
                graphics.text(font, label, textX, tabY + (height - 8) / 2, 0xFF66CC66);
            } else {
                graphics.fill(tabX, tabY, tabX + tabW, tabY + height, 0xFF2A2A2A);
                graphics.outline(tabX, tabY, tabW, height, 0xFF444444);
                graphics.text(font, label, textX, tabY + (height - 8) / 2, 0xFF888888);
            }
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (categories == null) return false;
        for (int i = 0; i < categories.size(); i++) {
            int tabX = tabRects[i][0], tabY = tabRects[i][1], tabW = tabRects[i][2];
            if (mouseX >= tabX && mouseX < tabX + tabW && mouseY >= tabY && mouseY <= tabY + height) {
                selectedIndex = i;
                if (onSelect != null) onSelect.accept(i);
                return true;
            }
        }
        return false;
    }

    /** Height of all tab rows together. */
    public int getRenderedHeight() { return rows * height + (rows - 1) * GAP; }
}
