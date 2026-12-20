package com.pg85.otg.client.editor.widget;

import net.minecraft.client.gui.Font;

public final class EditorText {

    private static final String ELLIPSIS = "...";

    private EditorText() {}

    /** Cuts text that is wider than maxWidth and ends it with an ellipsis. */
    public static String clip(Font font, String text, int maxWidth) {
        if (text == null || font.width(text) <= maxWidth) return text;
        int room = maxWidth - font.width(ELLIPSIS);
        if (room <= 0) return "";
        return font.plainSubstrByWidth(text, room) + ELLIPSIS;
    }
}
