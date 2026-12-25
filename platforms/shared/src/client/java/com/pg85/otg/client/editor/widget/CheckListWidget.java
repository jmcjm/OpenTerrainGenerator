package com.pg85.otg.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A list with a check box per row and headings between the rows. With the keyboard: Tab to the list, the arrow keys to a
 * row, Space or Enter to tick it.
 */
public class CheckListWidget<T> extends ScrollablePanel implements GuiEventListener, NarratableEntry {

    /**
     * @param value   null for a heading
     * @param tooltip shown over the text of the row; null for the label, if the row has no room for all of it
     */
    public record Row<T>(T value, String label, String remark, Component tooltip) {}

    private final List<Row<T>> rows;
    private final Predicate<T> isChecked;
    private final Consumer<T> onToggle;
    private boolean focused;
    private int cursor;

    public CheckListWidget(int x, int y, int width, int height, List<Row<T>> rows, Predicate<T> isChecked, Consumer<T> onToggle) {
        super(x, y, width, height, 14);
        this.rows = rows;
        this.isChecked = isChecked;
        this.onToggle = onToggle;
        this.cursor = nextRow(-1, 1);
    }

    public int getScroll() { return scrollOffset; }

    public void setScroll(int scroll) {
        this.scrollOffset = scroll;
        clampScroll();
    }

    /** Puts the keyboard on the row and scrolls to it. */
    public void moveTo(T value) {
        for (int i = 0; i < rows.size(); i++) {
            if (value.equals(rows.get(i).value())) cursor = i;
        }
        setScroll(Math.max(0, cursor - 2));
    }

    @Override
    protected int getTotalItemCount() {
        return rows.size();
    }

    public void render(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        graphics.fill(x, y, x + width, y + height, 0xFF1E1E1E);

        graphics.enableScissor(x, y, x + width, y + height);
        int right = x + width - 8;
        for (int i = 0; i < getMaxVisible() && i + scrollOffset < rows.size(); i++) {
            Row<T> row = rows.get(i + scrollOffset);
            int top = y + i * itemHeight;
            if (row.value() == null) {
                graphics.text(font, EditorText.clip(font, row.label(), right - x - 4), x + 4, top + 3, 0xFF8AB4FF);
                continue;
            }
            boolean hovered = mouseX >= x && mouseX < right && mouseY >= top && mouseY < top + itemHeight;
            boolean checked = isChecked.test(row.value());
            boolean atCursor = focused && i + scrollOffset == cursor;
            if (hovered || atCursor) graphics.fill(x, top, x + width, top + itemHeight, 0xFF2A2A2A);
            if (atCursor) graphics.fill(x, top, x + 3, top + itemHeight, 0xFFFFFFFF);
            graphics.fill(x + 6, top + 2, x + 16, top + 12, 0xFF888888);
            graphics.fill(x + 7, top + 3, x + 15, top + 11, 0xFF1E1E1E);
            if (checked) graphics.fill(x + 8, top + 4, x + 14, top + 10, 0xFF55CC55);

            int textX = x + 22;
            // The label keeps at least 60 % of the row.
            String remark = EditorText.clip(font, row.remark(), (right - textX) * 2 / 5);
            int remarkX = right - font.width(remark);
            String label = EditorText.clip(font, row.label(), remarkX - textX - 6);
            graphics.text(font, label, textX, top + 3, checked ? 0xFFFFFFFF : 0xFFAAAAAA);
            graphics.text(font, remark, remarkX, top + 3, 0xFF777777);
            Component tooltip = row.tooltip() != null || label.equals(row.label()) ? row.tooltip() : Component.literal(row.label());
            // Not over the check box, which the tooltip would cover on a small screen.
            if (hovered && mouseX >= textX && tooltip != null) graphics.setTooltipForNextFrame(font, font.split(tooltip, 220), mouseX, mouseY);
        }
        graphics.disableScissor();
        renderScrollbar(graphics);
    }

    /** The next row with a check box, or the same one at the end of the list. */
    private int nextRow(int from, int step) {
        for (int i = from + step; i >= 0 && i < rows.size(); i += step) {
            if (rows.get(i).value() != null) return i;
        }
        return from;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (cursor < 0) return false;
        if (event.isUp() || event.isDown()) {
            cursor = nextRow(cursor, event.isUp() ? -1 : 1);
            // One row more, for the heading above the first.
            scrollOffset = Math.clamp(scrollOffset, Math.max(0, cursor - getMaxVisible() + 1), Math.max(0, cursor - 1));
            clampScroll();
            return true;
        }
        if (event.isSelection()) {
            onToggle.accept(rows.get(cursor).value());
            return true;
        }
        return false;
    }

    @Override
    public ComponentPath nextFocusPath(FocusNavigationEvent event) {
        return focused || cursor < 0 ? null : ComponentPath.leaf(this);
    }

    @Override
    public void setFocused(boolean focused) { this.focused = focused; }

    @Override
    public boolean isFocused() { return focused; }

    @Override
    public ScreenRectangle getRectangle() { return new ScreenRectangle(x, y, width, height); }

    @Override
    public NarrationPriority narrationPriority(NarrationTrigger trigger) {
        return focused ? NarrationPriority.FOCUSED : NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
        if (cursor < 0) return;
        Row<T> row = rows.get(cursor);
        output.add(NarratedElementType.TITLE, Component.translatable("narration.checkbox",
            CommonComponents.optionStatus(Component.literal(row.label()), isChecked.test(row.value()))));
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        if (!isInBounds(mouseX, mouseY)) return false;
        if (handleScrollbarClick(mouseX, mouseY)) return true;
        int index = (int) ((mouseY - y) / itemHeight) + scrollOffset;
        if (index < rows.size() && rows.get(index).value() != null) {
            cursor = index;
            onToggle.accept(rows.get(index).value());
        }
        return true;
    }

    public boolean mouseDragged(double mouseY) {
        return handleScrollbarDrag(0, mouseY);
    }

    public boolean mouseReleased() {
        return handleScrollbarRelease();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return handleMouseScrolled(mouseX, mouseY, delta);
    }
}
