package com.pg85.otg.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.function.Consumer;

/** A list of rows under headers, each with a second text at the right edge. Headers cannot be selected. */
public class RowListWidget<T> extends ScrollablePanel {

    /** @param value what the row stands for; null makes it a header */
    public record Row<T>(String text, String right, int color, T value) {}

    private List<Row<T>> rows = List.of();
    private T selected;
    private Consumer<T> onSelect = value -> {};

    public RowListWidget(int itemHeight) {
        super(itemHeight);
    }

    public void setRows(List<Row<T>> rows) {
        this.rows = rows;
        clampScroll();
    }

    public void setOnSelect(Consumer<T> onSelect) { this.onSelect = onSelect; }
    public void setSelected(T selected) { this.selected = selected; }

    public void revealSelected() {
        for (int i = 0; i < rows.size(); i++) {
            if (selected != null && selected.equals(rows.get(i).value())) reveal(i);
        }
    }

    @Override
    protected int getTotalItemCount() {
        return rows.size();
    }

    public void render(GuiGraphicsExtractor graphics) {
        if (!visible) return;
        Font font = Minecraft.getInstance().font;
        graphics.fill(x, y, x + width, y + height, 0xFF1E1E1E);
        clampScroll();

        graphics.enableScissor(x, y, x + width, y + height);
        for (int i = 0; i < getMaxVisible() && i + scrollOffset < rows.size(); i++) {
            Row<T> row = rows.get(i + scrollOffset);
            int rowY = y + i * itemHeight;
            int textY = rowY + (itemHeight - 8) / 2;
            boolean header = row.value() == null;
            boolean isSelected = !header && row.value().equals(selected);
            if (header) {
                graphics.fill(x, rowY, x + width, rowY + itemHeight, 0xFF2A2A2A);
            } else if (isSelected) {
                graphics.fill(x, rowY, x + width, rowY + itemHeight, 0xFF2A3A4A);
                graphics.fill(x, rowY, x + 3, rowY + itemHeight, 0xFF4A8AFF);
            }
            int rightX = x + width - 8 - font.width(row.right());
            graphics.text(font, row.right(), rightX, textY, 0xFF888888);
            int textX = x + (header ? 4 : 12);
            graphics.text(font, EditorText.clip(font, row.text(), rightX - 4 - textX), textX, textY,
                isSelected ? 0xFFFFFFFF : row.color());
        }
        graphics.disableScissor();
        renderScrollbar(graphics);
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!isInBounds(mouseX, mouseY)) return false;
        if (handleScrollbarClick(mouseX, mouseY)) return true;
        int row = (int) ((mouseY - y) / itemHeight) + scrollOffset;
        if (row < rows.size() && rows.get(row).value() != null) {
            selected = rows.get(row).value();
            onSelect.accept(selected);
        }
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY) { return handleScrollbarDrag(mouseX, mouseY); }
    public boolean mouseReleased() { return handleScrollbarRelease(); }
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) { return handleMouseScrolled(mouseX, mouseY, delta); }
}
