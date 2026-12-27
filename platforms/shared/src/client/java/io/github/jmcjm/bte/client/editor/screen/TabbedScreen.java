package io.github.jmcjm.bte.client.editor.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** A screen with the tabs of Create World, the name of what is edited at the left and a remark at the right of them. */
abstract class TabbedScreen extends EditorScreen {

    /** Beside narrower tabs there is no room for texts. */
    private static final int MIN_SIDE_WIDTH = 60;

    private record NamedTab(Component name, EditorTab tab) {}

    private final List<NamedTab> tabs = new ArrayList<>();
    protected final TabManager tabManager = new TabManager(this::addRenderableWidget, this::removeWidget, tab -> {
        ((EditorTab) tab).opened();
        tabChanged();
    }, tab -> {});
    private MenuTabBar tabBar;
    private StringWidget name;
    private StringWidget remark;

    protected TabbedScreen(Component title, Screen parent, int footerHeight) {
        super(title, parent, footerHeight);
    }

    protected <T extends EditorTab> T addTab(Component name, T tab) {
        tabs.add(new NamedTab(name, tab));
        return tab;
    }

    /** Call it when all tabs are there. */
    protected void createTabBar(int selected) {
        MenuTabBar.Builder builder = MenuTabBar.builder(tabManager, width);
        tabs.forEach(tab -> builder.addTab(tab.name(), tab.tab()));
        tabBar = addRenderableWidget(builder.build());
        name = addRenderableWidget(new StringWidget(title, font));
        remark = addRenderableWidget(new StringWidget(Component.empty(), font));
        tabBar.selectTab(selected, false);
    }

    /** Another tab is in front. */
    protected void tabChanged() {}

    protected void selectTab(int index) {
        tabBar.selectTab(index, false);
    }

    /** Puts a mark on a tab that has unsaved changes. */
    protected void markTab(int index, boolean isMarked) {
        Component text = tabs.get(index).name();
        ((TabButton) tabBar.children().get(index)).setMessage(isMarked ? text.copy().append(" *") : text);
    }

    protected void setRemark(Component text) {
        remark.setMessage(text);
        placeTexts();
    }

    @Override
    protected void arrange() {
        tabBar.arrangeElements(width);
        int top = tabBar.getRectangle().bottom();
        layout.setHeaderHeight(top);
        tabManager.setTabArea(new ScreenRectangle(0, top, width, height - layout.getFooterHeight() - top));
        placeTexts();
    }

    private void placeTexts() {
        int left = ((TabButton) tabBar.children().getFirst()).getX();
        int side = left - MARGIN - GAP;
        name.setVisible(side >= MIN_SIDE_WIDTH);
        remark.setVisible(side >= MIN_SIDE_WIDTH);
        placeLabel(name, MARGIN, 8, side);
        placeLabel(remark, 0, 8, side);
        remark.setX(width - MARGIN - remark.getWidth());
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor graphics) {
        super.extractMenuBackground(graphics);
        graphics.blit(GuiPipeline.TEXTURED, CreateWorldScreen.TAB_HEADER_BACKGROUND, 0, 0, 0, 0, width, layout.getHeaderHeight(), 16, 16);
    }

    /** The tab bar draws the line below itself. */
    @Override
    protected void extractSeparators(GuiGraphicsExtractor graphics) {
        graphics.blit(GuiPipeline.TEXTURED, FOOTER_SEPARATOR, 0, height - layout.getFooterHeight(), 0, 0, width, 2, 32, 2);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return tabBar.keyPressed(event) || super.keyPressed(event);
    }

    protected void closeTabs() {
        tabs.forEach(tab -> tab.tab().closed());
    }
}
