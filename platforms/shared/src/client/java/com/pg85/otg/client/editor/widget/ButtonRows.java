package com.pg85.otg.client.editor.widget;

import net.minecraft.client.gui.components.AbstractWidget;

import java.util.List;

public final class ButtonRows {

    public static final int GAP = 4;
    public static final int ROW_STEP = 22;

    private ButtonRows() {}

    /**
     * Places widgets left to right from x and starts a new row when the next one would pass maxRight.
     * The last row sits at bottomY and earlier rows stack above it, so a bar keeps its bottom edge.
     *
     * @return the number of rows used
     */
    public static int place(List<? extends AbstractWidget> widgets, int x, int bottomY, int maxRight) {
        int[] rowOf = new int[widgets.size()];
        int[] xOf = new int[widgets.size()];
        int row = 0;
        int cursor = x;
        for (int i = 0; i < widgets.size(); i++) {
            int w = widgets.get(i).getWidth();
            if (cursor > x && cursor + w > maxRight) {
                row++;
                cursor = x;
            }
            rowOf[i] = row;
            xOf[i] = cursor;
            cursor += w + GAP;
        }
        int rows = row + 1;
        for (int i = 0; i < widgets.size(); i++) {
            widgets.get(i).setPosition(xOf[i], bottomY - (rows - 1 - rowOf[i]) * ROW_STEP);
        }
        return rows;
    }
}
