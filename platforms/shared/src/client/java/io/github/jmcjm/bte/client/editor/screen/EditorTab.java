package io.github.jmcjm.bte.client.editor.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A tab that makes its widgets once and places them itself; hidden ones stay invisible instead of going away. */
abstract class EditorTab implements Tab {

    static final int GAP = EditorScreen.GAP;

    protected final Font font = Minecraft.getInstance().font;
    private final List<AbstractWidget> widgets = new ArrayList<>();

    protected <T extends AbstractWidget> T add(T widget) {
        widgets.add(widget);
        return widget;
    }

    protected Button button(Component text, Runnable action) {
        return add(Button.builder(text, button -> action.run()).build());
    }

    protected static void place(AbstractWidget widget, int x, int y, int width, int height) {
        widget.setRectangle(width, height, x, y);
        widget.setVisible(true);
    }

    protected void hideAll() {
        widgets.forEach(widget -> widget.setVisible(false));
    }

    /** The place without the margin. Called on every resize and when the tab is opened. */
    protected abstract void arrange(int x, int y, int width, int height);

    /** The tab comes to the front. */
    protected void opened() {}

    /** The screen closes for good. */
    protected void closed() {}

    @Override
    public void visitChildren(Consumer<AbstractWidget> consumer) {
        widgets.forEach(consumer);
    }

    @Override
    public void doLayout(ScreenRectangle area) {
        arrange(area.left() + EditorScreen.MARGIN, area.top() + EditorScreen.MARGIN,
            area.width() - 2 * EditorScreen.MARGIN, area.height() - 2 * EditorScreen.MARGIN);
    }

    @Override
    public Layout getLayout() {
        return new FrameLayout();
    }
}
