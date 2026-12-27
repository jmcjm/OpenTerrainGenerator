package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

/** A button without a frame: a page name that is underlined like a tab, or a row that is selected like in the game's lists. */
public final class TextButton extends Button {

    private final BooleanSupplier isSelected;
    private final boolean isRow;
    private Component right = Component.empty();
    private int color = EditorText.WHITE;
    private int indent;

    private TextButton(Component text, boolean isRow, BooleanSupplier isSelected, Runnable action) {
        super(0, 0, Minecraft.getInstance().font.width(text) + 2, isRow ? 20 : 14, text, button -> action.run(), DEFAULT_NARRATION);
        this.isRow = isRow;
        this.isSelected = isSelected;
    }

    public static TextButton page(Component text, BooleanSupplier isSelected, Runnable action) {
        return new TextButton(text, false, isSelected, action);
    }

    public static TextButton row(Component text, Component right, int color, int indent, BooleanSupplier isSelected, Runnable action) {
        TextButton button = new TextButton(text, true, isSelected, action);
        button.right = right;
        button.color = color;
        button.indent = indent * 12;
        return button;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        boolean selected = isSelected.getAsBoolean();
        if (!isRow) {
            graphics.text(font, getMessage(), getX() + 1, getY() + 2, selected || isHighlighted() ? EditorText.WHITE : EditorText.GRAY);
            if (selected) graphics.fill(getX(), getBottom() - 1, getRight(), getBottom(), EditorText.WHITE);
            return;
        }
        int left = getX() + indent;
        if (selected || isHighlighted()) {
            graphics.fill(left, getY(), getRight(), getBottom(), selected ? EditorText.WHITE : 0xFF808080);
            graphics.fill(left + 1, getY() + 1, getRight() - 1, getBottom() - 1, 0xFF000000);
        }
        int rightX = getRight() - 4 - font.width(right);
        graphics.text(font, right, rightX, getY() + 6, EditorText.GRAY);
        graphics.text(font, EditorText.clip(font, getMessage().getString(), rightX - left - 8), left + 4, getY() + 6, color);
    }
}
