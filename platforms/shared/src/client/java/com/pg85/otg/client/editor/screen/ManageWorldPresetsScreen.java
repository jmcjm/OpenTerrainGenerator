package com.pg85.otg.client.editor.screen;

import com.pg85.otg.OTG;
import com.pg85.otg.client.editor.data.WorldPresetFileScanner;
import com.pg85.otg.client.editor.data.WorldPresetOperations;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.ScrollableListWidget;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.List;

public class ManageWorldPresetsScreen extends Screen {

    private final Screen parent;
    private List<WorldPresetFileScanner.WorldPresetEntry> entries = new ArrayList<>();
    private int selectedIdx = -1;
    /** Entry to select and scroll to on the next init(). */
    private Path pendingSelect;
    private final ScrollableListWidget listWidget = new ScrollableListWidget(16);
    private String statusMessage;

    public ManageWorldPresetsScreen(Screen parent) {
        super(Component.literal("Manage WorldPresets"));
        this.parent = parent;
    }

    /** The list gives up width on small screens so the details beside it stay readable. */
    private int listWidth() {
        return Math.min(240, (width - 30) / 2);
    }

    private int detailsX() {
        return 10 + listWidth() + 20;
    }

    @Override
    protected void init() {
        reloadEntries();

        int listX = 10;
        int listY = 30;
        int listW = listWidth();
        int listH = height - 86;

        listWidget.setBounds(listX, listY, listW, listH);
        listWidget.setItems(labels());
        listWidget.setSelectedIndex(selectedIdx);
        if (pendingSelect != null) {
            listWidget.reveal(selectedIdx);
            pendingSelect = null;
        }
        listWidget.setOnSelect(idx -> {
            selectedIdx = idx;
            rebuildWidgets();
        });

        int btnY = height - 52; // above Back, which starts at height - 30
        int bx = 10;
        addRenderableWidget(Button.builder(Component.literal("New"), b ->
            minecraft.gui.setScreen(new WorldPresetWizardScreen(this))
        ).bounds(bx, btnY, 56, 20).build());
        bx += 60;

        Button cloneBtn = Button.builder(Component.literal("Clone"), b -> doClone())
            .bounds(bx, btnY, 56, 20).build();
        cloneBtn.active = validSelected();
        addRenderableWidget(cloneBtn);
        bx += 60;

        Button editBtn = Button.builder(Component.literal("Edit"), b -> doEdit())
            .bounds(bx, btnY, 56, 20).build();
        editBtn.active = validSelected();
        addRenderableWidget(editBtn);
        bx += 60;

        Button deleteBtn = Button.builder(Component.literal("Delete"), b -> doDelete())
            .bounds(bx, btnY, 56, 20).build();
        deleteBtn.active = selectedIdx >= 0 && selectedIdx < entries.size();
        addRenderableWidget(deleteBtn);
        bx += 60;

        addRenderableWidget(Button.builder(Component.translatable("otg.pack.button"), b ->
            minecraft.gui.setScreen(new PackPresetsScreen(this, validSelected() ? entries.get(selectedIdx).path() : null))
        ).bounds(bx, btnY, 56, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
            .bounds(width - 80, height - 30, 70, 20).build());
    }

    private void reloadEntries() {
        entries = WorldPresetFileScanner.scan(OTG.getEngine().getOTGRootFolder());
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).path().equals(pendingSelect)) selectedIdx = i;
        }
        if (selectedIdx >= entries.size()) selectedIdx = -1;
    }

    public void selectByPath(Path path) {
        pendingSelect = path;
    }

    private List<String> labels() {
        List<String> out = new ArrayList<>();
        for (var e : entries) out.add(e.displayName());
        return out;
    }

    private boolean validSelected() {
        return selectedIdx >= 0 && selectedIdx < entries.size() && entries.get(selectedIdx).valid();
    }

    private void doEdit() {
        if (!validSelected()) return;
        var entry = entries.get(selectedIdx);
        minecraft.gui.setScreen(new WorldPresetEditorScreen(entry.path(), this));
    }

    private void doClone() {
        if (!validSelected()) return;
        var entry = entries.get(selectedIdx);
        String origName = entry.config().DisplayName == null || entry.config().DisplayName.isBlank()
            ? "copy" : entry.config().DisplayName;
        String newName = origName + " (copy)";
        var result = WorldPresetOperations.cloneFrom(entry.path(),
            OTG.getEngine().getOTGRootFolder(), newName);
        if (result != null) {
            statusMessage = "Cloned to " + result.getFileName();
            selectByPath(result);
            rebuildWidgets();
        } else {
            statusMessage = "Clone failed";
        }
    }

    private void doDelete() {
        if (selectedIdx < 0 || selectedIdx >= entries.size()) return;
        var entry = entries.get(selectedIdx);

        boolean matchesActive = isActiveWorldYaml(entry.path());
        Component message = matchesActive
            ? Component.literal("This WorldPreset is active in your current world. "
                + "Deleting won't affect the active world, but you won't be able to recreate it. "
                + "Delete " + entry.path().getFileName() + "?")
            : Component.literal("Delete " + entry.path().getFileName() + "?");

        minecraft.gui.setScreen(new ConfirmScreen(
            confirmed -> {
                if (confirmed) {
                    if (WorldPresetOperations.delete(entry.path())) {
                        statusMessage = "Deleted " + entry.path().getFileName();
                        selectedIdx = -1;
                        reloadEntries();
                    } else {
                        statusMessage = "Delete failed";
                    }
                }
                minecraft.gui.setScreen(this);
            },
            Component.literal("Delete WorldPreset"),
            message,
            Component.literal("Delete"),
            Component.literal("Cancel")
        ));
    }

    private boolean isActiveWorldYaml(Path yamlPath) {
        try {
            var dimMgr = com.pg85.otg.shared.commands.OTGCommandRegistrar.getDimensionManager();
            if (dimMgr == null) return false;
            Path activePath = dimMgr.getActiveWorldPresetConfigPath();
            if (activePath == null) return false;
            return Files.isSameFile(yamlPath, activePath);
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);

        listWidget.render(g);

        if (validSelected()) {
            WorldPresetConfig c = entries.get(selectedIdx).config();
            int sx = detailsX();
            int sy = 40;
            g.text(font, EditorText.clip(font, "DisplayName: " + (c.DisplayName == null ? "" : c.DisplayName), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "Description: " + (c.Description == null ? "" : c.Description), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "Overworld:   " + describeSlot(c.Overworld), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "Nether:      " + describeSlot(c.Nether), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "End:         " + describeSlot(c.End), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            int dimCount = c.Dimensions == null ? 0 : c.Dimensions.size();
            g.text(font, EditorText.clip(font, "Custom Dimensions: " + dimCount, width - sx - 10), sx, sy, 0xFFCCCCCC);
        } else if (selectedIdx >= 0 && selectedIdx < entries.size()) {
            g.text(font, EditorText.clip(font, "(invalid YAML — Edit/Clone disabled)", width - detailsX() - 10), detailsX(), 40, 0xFFFF6666);
        }

        if (statusMessage != null) {
            g.text(font, EditorText.clip(font, statusMessage, width - 100), 10, height - 12, 0xFFAAAA44);
        }
    }

    private String describeSlot(WorldPresetConfig.OTGDimension dim) {
        if (dim == null) return "vanilla";
        if (dim.isNonOTG()) return dim.NonOTGWorldType;
        if (dim.PresetFolderName == null || dim.PresetFolderName.isBlank()) return "vanilla";
        return dim.PresetFolderName;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        if (listWidget.mouseClicked(mouseX, mouseY)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (listWidget.mouseScrolled(mouseX, mouseY, dy)) return true;
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
