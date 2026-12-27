package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** The game's selection list with lines of text. It keeps its place when it gets new rows. */
public class TextList<T> extends ObjectSelectionList<TextList.Row<T>> {

    private static final int LINE = 11;
    private static final int INDENT = 12;

    /**
     * @param text  the first line is white, the others are gray
     * @param right a gray text at the right edge, or null
     */
    public record Entry<T>(T value, List<Component> text, @Nullable Component right, int indent) {
        public Entry(T value, Component... text) {
            this(value, List.of(text), null, 0);
        }
    }

    private Consumer<T> onSelect = value -> {};
    private Consumer<T> onClick = value -> {};
    private Consumer<T> onOpen = value -> {};
    private boolean isSilent;
    private int rowsHeight;

    public TextList() {
        super(Minecraft.getInstance(), 100, 100, 0, 18);
        centerListVertically = false;
    }

    /** Another row was selected, by mouse or keyboard. */
    public void setOnSelect(Consumer<T> onSelect) { this.onSelect = onSelect; }
    /** A click on a row, or Enter; also on the selected one. */
    public void setOnClick(Consumer<T> onClick) { this.onClick = onClick; }
    /** A double click on a row, or Enter. */
    public void setOnOpen(Consumer<T> onOpen) { this.onOpen = onOpen; }

    public void setEntries(List<Entry<T>> entries) {
        T selected = getSelectedValue();
        double scroll = scrollAmount();
        clearEntries();
        rowsHeight = 0;
        for (Entry<T> entry : entries) {
            int height = entry.text().size() == 1 ? 18 : 4 + LINE * entry.text().size();
            addEntry(new Row<>(this, entry), height);
            rowsHeight += height;
        }
        select(selected);
        setScrollAmount(scroll);
    }

    public @Nullable T getSelectedValue() {
        return getSelected() == null ? null : getSelected().entry.value();
    }

    /** Selects without telling the listener; null or an unknown value selects nothing. */
    public void select(@Nullable T value) {
        double scroll = scrollAmount();
        isSilent = true;
        setSelected(row(value));
        isSilent = false;
        setScrollAmount(scroll);
    }

    public void reveal(@Nullable T value) {
        Row<T> row = row(value);
        if (row != null) scrollToEntry(row);
    }

    private @Nullable Row<T> row(@Nullable T value) {
        return value == null ? null : children().stream().filter(row -> row.entry.value().equals(value)).findFirst().orElse(null);
    }

    @Override
    public void setSelected(@Nullable Row<T> row) {
        T before = getSelectedValue();
        super.setSelected(row);
        if (!isSilent && row != null && !Objects.equals(before, row.entry.value())) onSelect.accept(row.entry.value());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void setFocused(@Nullable GuiEventListener focused) {
        // A click may have made new rows; the focus goes to the one that stands for the same thing.
        if (focused instanceof Row<?> row && !children().contains(row)) super.setFocused(row(((Row<T>) row).entry.value()));
        else super.setFocused(focused);
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        // At either end the game's list would drop the selection.
        if (isFocused() && event instanceof FocusNavigationEvent.ArrowNavigation arrow && nextEntry(arrow.direction()) == null) return null;
        return super.nextFocusPath(event);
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

    public static class Row<T> extends ObjectSelectionList.Entry<Row<T>> {

        private final TextList<T> list;
        private final TextList.Entry<T> entry;

        private Row(TextList<T> list, TextList.Entry<T> entry) {
            this.list = list;
            this.entry = entry;
        }

        @Override
        public Component getNarration() {
            return entry.text().getFirst();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (!event.isLeftMouse()) return false;
            list.setSelected(this);
            list.onClick.accept(entry.value());
            if (doubleClick) list.onOpen.accept(entry.value());
            return true;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (!event.isSelection()) return false;
            list.onClick.accept(entry.value());
            list.onOpen.accept(entry.value());
            return true;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            Font font = list.minecraft.font;
            int left = getX() + 5 + entry.indent() * INDENT;
            int right = getX() + getWidth() - 4;
            int y = getY() + (entry.text().size() == 1 ? 5 : 3);
            if (entry.right() != null) {
                right -= font.width(entry.right());
                graphics.text(font, entry.right(), right, y, EditorText.GRAY);
                right -= 4;
            }
            boolean isCut = false;
            for (int i = 0; i < entry.text().size(); i++) {
                String text = entry.text().get(i).getString();
                String shown = EditorText.clip(font, text, right - left);
                isCut |= !shown.equals(text);
                graphics.text(font, shown, left, y, i == 0 ? EditorText.WHITE : EditorText.GRAY);
                y += LINE;
            }
            if (hovered && isCut) {
                graphics.setComponentTooltipForNextFrame(font, entry.text(), graphics.mouseX(), graphics.mouseY());
            }
        }
    }
}
