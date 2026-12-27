package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.Consumer;

public final class EditorText {

    public static final int WHITE = 0xFFFFFFFF;
    public static final int GRAY = 0xFFA0A0A0;
    public static final int YELLOW = 0xFFFFFF55;
    public static final int RED = 0xFFFF5555;

    private static final String ELLIPSIS = "...";

    private EditorText() {}

    /** A text of the editor from the language file. */
    public static MutableComponent tr(String key, Object... args) {
        return Component.translatable("otg.editor." + key, args);
    }

    public static MutableComponent gray(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }

    public static Tooltip tip(String key, Object... args) {
        return Tooltip.create(tr(key, args));
    }

    /** Cuts text that is wider than maxWidth and ends it with an ellipsis. */
    public static String clip(Font font, String text, int maxWidth) {
        if (text == null || font.width(text) <= maxWidth) return text;
        int room = maxWidth - font.width(ELLIPSIS);
        if (room <= 0) return "";
        return font.plainSubstrByWidth(text, room) + ELLIPSIS;
    }

    private static final int MAX_LENGTH = 32767;

    /** A box with a value of any length, scrolled to its beginning. */
    public static EditBox box(Font font, Component name, String value, Consumer<String> onEdit) {
        EditBox box = new EditBox(font, 100, 20, name);
        // The game cuts off what is longer, and some presets have ReplacedBlocks beyond any fixed limit.
        box.setMaxLength(Math.max(MAX_LENGTH, 2 * value.length()));
        box.setValue(value);
        box.moveCursorToStart(false);
        box.setResponder(onEdit);
        return box;
    }

    public static EditBox searchBox(Font font, Component hint, Consumer<String> onEdit) {
        EditBox box = new EditBox(font, 100, 20, hint);
        box.setMaxLength(256);
        box.setHint(hint.copy().withStyle(EditBox.SEARCH_HINT_STYLE));
        box.setResponder(onEdit);
        return box;
    }
}
