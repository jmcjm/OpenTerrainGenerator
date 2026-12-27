package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The game's list of rows with a label and widgets, as on the game rules screen. A row owns its widgets, so a box cannot
 * outlive the thing it edits.
 */
public class RowList extends ContainerObjectSelectionList<RowList.Row> {

    private int rowsHeight;

    public RowList() {
        super(Minecraft.getInstance(), 100, 100, 0, 25);
        centerListVertically = false;
    }

    /** @param keepPlace false for the first rows after another search or page */
    public void setRows(List<? extends Row> rows, boolean keepPlace) {
        double scroll = keepPlace ? scrollAmount() : 0;
        // Or the keyboard would go on writing into a box that is no longer there.
        setFocused(null);
        clearEntries();
        rowsHeight = 0;
        for (Row row : rows) {
            addEntry(row, row.wantedHeight());
            rowsHeight += row.wantedHeight();
        }
        setScrollAmount(scroll);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        // A click on X takes its own row away.
        if (focused instanceof Row row && !children().contains(row)) super.setFocused(null);
        else super.setFocused(focused);
    }

    public void reveal(Row row) {
        scrollToEntry(row);
    }

    @Override
    public void updateSizeAndPosition(int width, int height, int x, int y) {
        double scroll = scrollAmount();
        super.updateSizeAndPosition(width, height, x, y);
        setScrollAmount(scroll);
    }

    /** The game adds up all rows for each of these, once per row: biomes with 20,000 resource lines would take minutes. */
    @Override
    protected int contentHeight() { return rowsHeight + 4; }
    @Override
    public int getNextY() { return getY() + 2 - (int) scrollAmount() + rowsHeight; }

    @Override
    public int getRowWidth() { return maxScrollAmount() > 0 ? width - scrollbarWidth() - 3 : width; }
    @Override
    public int getRowLeft() { return getX(); }
    @Override
    protected int scrollBarX() { return getRight() - scrollbarWidth(); }
    @Override
    protected void extractListBackground(GuiGraphicsExtractor graphics) {}
    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {}

    public static class Row extends ContainerObjectSelectionList.Entry<Row> {

        private static final int GAP = 4;

        protected final Font font = Minecraft.getInstance().font;
        private Component label;
        private Component note = Component.empty();
        private Component tooltip = Component.empty();
        private int color = EditorText.WHITE;
        private boolean isLabelAbove;
        private int labelWidth = -1;
        private @Nullable AbstractWidget wide;
        private final List<AbstractWidget> widgets = new ArrayList<>();

        public Row(Component label) {
            this.label = label;
        }

        public static Row heading(Component text) {
            return new Row(text).color(EditorText.GRAY);
        }

        public Row note(Component text) { note = text; return this; }
        public Row tooltip(Component text) { tooltip = text; return this; }
        public Row color(int argb) { color = argb; return this; }
        public Row labelAbove() { isLabelAbove = true; return this; }
        /** The label has at least this width; without it the wide widget leaves no more than the text needs. */
        public Row labelWidth(int width) { labelWidth = width; return this; }
        public void setLabel(Component label) { this.label = label; }

        /** Widgets stand at the right edge in the order in which they were added. */
        public Row add(AbstractWidget widget, int width) {
            widget.setSize(width, 20);
            widgets.add(widget);
            return this;
        }

        /** This one takes all the room that the label and the other widgets leave. */
        public Row addWide(AbstractWidget widget) {
            wide = widget;
            return add(widget, 40);
        }

        protected int wantedHeight() {
            return isLabelAbove ? 36 : widgets.isEmpty() && note.getString().isEmpty() ? 16 : 25;
        }

        @Override
        public void setX(int x) { super.setX(x); arrange(); }
        @Override
        public void setY(int y) { super.setY(y); arrange(); }
        @Override
        public void setWidth(int width) { super.setWidth(width); arrange(); }

        private int labelRight() {
            return isLabelAbove || widgets.isEmpty() ? getX() + getWidth() : widgets.getFirst().getX() - GAP;
        }

        private void arrange() {
            int others = widgets.stream().filter(widget -> widget != wide).mapToInt(widget -> widget.getWidth() + GAP).sum();
            if (wide != null) {
                int label = isLabelAbove ? 0 : Math.max(labelWidth, labelWidth < 0 ? font.width(this.label) + GAP : 0);
                wide.setWidth(Math.max(40, getWidth() - others - label));
            }
            int x = getX() + getWidth();
            int y = getY() + (isLabelAbove ? 13 : 2);
            for (AbstractWidget widget : widgets.reversed()) {
                x -= widget.getWidth();
                widget.setPosition(x, y);
                x -= GAP;
            }
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            int x = getX() + 2;
            int right = labelRight();
            boolean hasNote = !note.getString().isEmpty();
            int y = getY() + (isLabelAbove ? 3 : widgets.isEmpty() && !hasNote ? 4 : hasNote ? 3 : 8);
            String text = label.getString();
            String shown = EditorText.clip(font, text, right - x);
            graphics.text(font, shown, x, y, color);
            if (hasNote) graphics.text(font, EditorText.clip(font, note.getString(), right - x), x, y + 10, EditorText.GRAY);
            for (AbstractWidget widget : widgets) widget.extractRenderState(graphics);

            if (hovered && graphics.mouseX() < right && (!isLabelAbove || graphics.mouseY() < getY() + 13)) {
                List<Component> tip = new ArrayList<>();
                if (!shown.equals(text)) tip.add(label);
                if (!tooltip.getString().isEmpty()) tip.add(EditorText.gray(tooltip));
                if (!tip.isEmpty()) {
                    graphics.setTooltipForNextFrame(font, tip.stream().flatMap(line -> font.split(line, 220).stream()).toList(),
                        graphics.mouseX(), graphics.mouseY());
                }
            }
        }

        @Override
        public List<? extends GuiEventListener> children() { return widgets; }
        @Override
        public List<? extends NarratableEntry> narratables() { return widgets; }
    }
}
