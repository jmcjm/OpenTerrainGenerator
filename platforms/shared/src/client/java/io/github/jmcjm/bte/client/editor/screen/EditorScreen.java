package io.github.jmcjm.bte.client.editor.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The frame of all editor screens: title, darker middle with a line above and below, buttons at the bottom. */
abstract class EditorScreen extends Screen {

    static final int MARGIN = 6;
    static final int GAP = 4;
    static final int ROW = 24;
    private static final int TITLE_HEIGHT = 24;
    static final int FOOTER_HEIGHT = 33;

    protected final HeaderAndFooterLayout layout;
    protected final Screen parent;

    protected EditorScreen(Component title, Screen parent) {
        this(title, parent, FOOTER_HEIGHT);
    }

    protected EditorScreen(Component title, Screen parent, int footerHeight) {
        super(title);
        this.parent = parent;
        this.layout = new HeaderAndFooterLayout(this, TITLE_HEIGHT, footerHeight);
    }

    /** Makes the widgets once; {@link #arrange()} places them, also after a resize, so they keep text, place and focus. */
    protected abstract void create();

    protected abstract void arrange();

    @Override
    protected final void init() {
        create();
        repositionElements();
    }

    protected void addTitle() {
        layout.addTitleHeader(title, font);
        layout.visitWidgets(this::addRenderableWidget);
    }

    @Override
    protected final void repositionElements() {
        layout.arrangeElements();
        arrange();
    }

    /** A part of a wide screen that takes a share of what the window has more than 640. */
    static int grow(int contentWidth, int smallest, double share, int largest) {
        return Math.clamp(smallest + (int) ((contentWidth - 628) * share), smallest, largest);
    }

    protected int contentTop() { return layout.getHeaderHeight() + MARGIN; }
    protected int contentBottom() { return height - layout.getFooterHeight() - MARGIN; }

    protected Button button(Component text, Runnable action) {
        return addRenderableWidget(Button.builder(text, button -> action.run()).build());
    }

    /** A centered row of buttons in the footer, 0 being the lowest; they share the width when it is short. */
    protected void placeFooter(int rowFromBottom, int buttonWidth, List<? extends AbstractWidget> buttons) {
        int y = height - 26 - rowFromBottom * ROW;
        int free = width - 2 * MARGIN - (buttons.size() - 1) * GAP;
        int each = Math.min(buttonWidth, free / buttons.size());
        int x = (width - buttons.size() * each - (buttons.size() - 1) * GAP) / 2;
        for (AbstractWidget button : buttons) {
            button.setRectangle(each, 20, x, y);
            x += each + GAP;
        }
    }

    /** Labels of a form stand above their box. */
    protected static void placeLabel(StringWidget label, int x, int y, int width) {
        label.setMaxWidth(width);
        label.setPosition(x, y);
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
        super.extractMenuBackground(graphics);
        int top = layout.getHeaderHeight();
        boolean inWorld = minecraft.level != null;
        // Twice, because once leaves small text hard to read on the bright parts of the panorama.
        for (int i = 0; i < 2; i++) {
            graphics.blit(GuiPipeline.TEXTURED, inWorld ? INWORLD_MENU_LIST_BACKGROUND : MENU_LIST_BACKGROUND,
                0, top, 0, 0, width, layout.getContentHeight(), 32, 32);
        }
        extractSeparators(graphics);
    }

    protected void extractSeparators(GuiGraphicsExtractor graphics) {
        extractListSeparators(graphics, layout, 2);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
