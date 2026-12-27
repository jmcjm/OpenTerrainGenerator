package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.PreviewButtons;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;

import java.nio.file.Path;
import java.util.List;

/** The first screen of the editor: all presets of both kinds, and what can be done with them. */
public final class StartScreen extends TabbedScreen {

    private static final int DIMENSIONS = 0, WORLDS = 1;

    private DimensionPresetsTab dimensions;
    private WorldPresetsTab worlds;
    private Button edit;
    private Button create;
    private Button preview;
    private Button clone;
    private Button pack;
    private Button delete;
    private Button back;

    public StartScreen(Screen parent) {
        super(EditorText.tr("title"), parent, FOOTER_HEIGHT + ROW);
    }

    @Override
    protected void create() {
        if (BTE.getEngine() == null) {
            addTitle();
            back = button(CommonComponents.GUI_BACK, this::onClose);
            return;
        }
        edit = button(EditorText.tr("start.edit"), () -> tab().edit());
        create = button(EditorText.tr("start.create"), this::createPreset);
        preview = addRenderableWidget(PreviewButtons.world(button -> preview()).build());
        clone = button(EditorText.tr("clone"), () -> tab().cloneSelected());
        pack = button(EditorText.tr("start.pack"), () -> minecraft.gui.setScreen(new PackPresetsScreen(this, tab().getSelectedPath())));
        delete = button(EditorText.tr("delete"), () -> tab().askDelete());
        back = button(CommonComponents.GUI_BACK, this::onClose);
        dimensions = addTab(EditorText.tr("start.dimensions"), new DimensionPresetsTab(this));
        worlds = addTab(EditorText.tr("start.worlds"), new WorldPresetsTab(this));
        createTabBar(DIMENSIONS);
    }

    private PresetsTab<?> tab() {
        return (PresetsTab<?>) tabManager.getCurrentTab();
    }

    @Override
    protected void tabChanged() {
        if (tab() == worlds) dimensions.hidePicture();
        else if (worlds != null) worlds.hidePicture();
        updateButtons();
    }

    void updateButtons() {
        if (tabManager.getCurrentTab() != null) updateButtons(tab());
    }

    private <T> void updateButtons(PresetsTab<T> tab) {
        T preset = tab.getSelected();
        edit.active = clone.active = preset != null && tab.canEdit(preset);
        preview.active = preset != null && tab.previewFolder(preset) != null;
        delete.active = preset != null && tab.canDelete(preset);
        delete.setTooltip(preset != null && !delete.active ? EditorText.tip("start.delete.default") : null);
    }

    private void preview() {
        preview(tab());
    }

    private <T> void preview(PresetsTab<T> tab) {
        minecraft.gui.setScreen(new PreviewScreen(this, tab.previewFolder(tab.getSelected())));
    }

    private void createPreset() {
        minecraft.gui.setScreen(new NewPresetScreen(this, tab() == worlds));
    }

    /** Selects a preset that was just made. */
    void select(Path path, boolean isWorld) {
        selectTab(isWorld ? WORLDS : DIMENSIONS);
        tab().reload(path);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (tabManager.getCurrentTab() != null) tab().drop(files);
    }

    @Override
    public void removed() {
        super.removed();
        if (dimensions == null) return;
        dimensions.hidePicture();
        worlds.hidePicture();
    }

    /** Presets may have changed while another screen was open. */
    @Override
    public void added() {
        super.added();
        if (tabManager.getCurrentTab() != null) tab().reload(null);
    }

    @Override
    protected void arrange() {
        if (edit == null) {
            placeFooter(0, 150, List.of(back));
            return;
        }
        super.arrange();
        placeFooter(1, 150, List.of(edit, create));
        int[] widths = { 98, 60, 80, 60, 60 };
        List<Button> buttons = List.of(preview, clone, pack, delete, back);
        int x = (width - 358 - 4 * GAP) / 2;
        for (int i = 0; i < widths.length; i++) {
            buttons.get(i).setRectangle(widths[i], 20, x, height - 26);
            x += widths[i] + GAP;
        }
    }
}
