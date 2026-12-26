package com.pg85.otg.client.editor.screen;

import com.pg85.otg.OTG;
import com.pg85.otg.client.editor.data.DimensionPresetOperations;
import com.pg85.otg.client.editor.data.PresetReloader;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.ScrollableListWidget;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.registry.WorldPresetRegistrar;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists DimensionPresets. Unlike {@link ManageWorldPresetsScreen}: Edit opens {@link WorldSettingsScreen},
 * DefaultPreset cannot be deleted, and Delete warns about WorldPreset YAMLs referencing the preset.
 */
public class ManageDimensionPresetsScreen extends Screen {

    private final Screen parent;
    private List<DimensionPreset> presets = new ArrayList<>();
    private int selectedIdx = -1;
    // Folder name to select after the next reload (set before returning to this
    // screen, e.g. from the create wizard / world settings editor).
    private String pendingSelectFolder;
    private final ScrollableListWidget listWidget = new ScrollableListWidget(16);
    private String statusMessage;

    public ManageDimensionPresetsScreen(Screen parent) {
        super(Component.literal("Manage DimensionPresets"));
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
        boolean selectsNew = pendingSelectFolder != null;
        reloadEntries();

        int listX = 10;
        int listY = 30;
        int listW = listWidth();
        int listH = height - 86;

        listWidget.setBounds(listX, listY, listW, listH);
        listWidget.setItems(labels());
        listWidget.setSelectedIndex(selectedIdx);
        if (selectsNew) listWidget.reveal(selectedIdx);
        listWidget.setOnSelect(idx -> {
            selectedIdx = idx;
            rebuildWidgets();
        });

        int btnY = height - 52; // above Back, which starts at height - 30
        int bx = 10;
        addRenderableWidget(Button.builder(Component.literal("New"), b ->
            minecraft.gui.setScreen(new DimensionPresetWizardScreen(this))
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
        deleteBtn.active = canDelete();
        addRenderableWidget(deleteBtn);
        bx += 60;

        addRenderableWidget(Button.builder(Component.translatable("otg.pack.button"), b ->
            minecraft.gui.setScreen(new PackPresetsScreen(this, validSelected() ? presets.get(selectedIdx).getFolder() : null))
        ).bounds(bx, btnY, 56, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
            .bounds(width - 80, height - 30, 70, 20).build());
    }

    public void selectByFolder(String folderName) {
        this.pendingSelectFolder = folderName;
    }

    private void reloadEntries() {
        presets = new ArrayList<>(OTG.getEngine().getDimensionPresetLoader().getAllDimensionPresets());
        if (pendingSelectFolder != null) {
            for (int i = 0; i < presets.size(); i++) {
                if (pendingSelectFolder.equals(presets.get(i).getFolderName())) {
                    selectedIdx = i;
                    break;
                }
            }
            pendingSelectFolder = null;
        }
        if (selectedIdx >= presets.size()) selectedIdx = -1;
    }

    private List<String> labels() {
        List<String> out = new ArrayList<>();
        for (var p : presets) {
            String display = p.getConfig().getPresetInfo().getDisplayName();
            if (display == null || display.isBlank()) display = p.getFolderName();
            out.add(display);
        }
        return out;
    }

    private boolean validSelected() {
        return selectedIdx >= 0 && selectedIdx < presets.size();
    }

    private boolean canDelete() {
        if (!validSelected()) return false;
        return !Constants.DEFAULT_PRESET_NAME.equals(presets.get(selectedIdx).getFolderName());
    }

    private void doEdit() {
        if (!validSelected()) return;
        minecraft.gui.setScreen(new WorldSettingsScreen(presets.get(selectedIdx), 0));
    }

    private void doClone() {
        if (!validSelected()) return;
        var preset = presets.get(selectedIdx);
        String origDisplay = preset.getConfig().getPresetInfo().getDisplayName();
        if (origDisplay == null || origDisplay.isBlank()) origDisplay = preset.getFolderName();
        String newDisplay = origDisplay + " (copy)";

        // Derive a registry id that isn't already taken — otherwise the loader
        // silently drops the clone (e.g. cloning the same preset twice).
        List<String> existingRegistry = OTG.getEngine().getDimensionPresetLoader()
            .getAllDimensionPresets().stream().map(DimensionPreset::getRegistryName).toList();
        String registryName = DimensionPresetOperations.resolveUniqueRegistryName(
            existingRegistry, WorldPresetRegistrar.normalizeId(newDisplay));

        Path source = preset.getFolder();
        Path otgRoot = OTG.getEngine().getOTGRootFolder();
        Path result = DimensionPresetOperations.cloneFrom(source, otgRoot, newDisplay, registryName);
        if (result != null) {
            statusMessage = "Cloned to " + result.getFileName();
            PresetReloader.reload();
            selectByFolder(result.getFileName().toString());
            rebuildWidgets();
        } else {
            statusMessage = "Clone failed";
        }
    }

    private void doDelete() {
        if (!canDelete()) return;
        var preset = presets.get(selectedIdx);
        String folderName = preset.getFolderName();

        Path otgRoot = OTG.getEngine().getOTGRootFolder();
        List<Path> referencingYamls = DimensionPresetOperations.findWorldPresetsReferencing(otgRoot, folderName);

        Component message;
        if (!referencingYamls.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append(referencingYamls.size())
                .append(" WorldPreset YAML(s) reference this preset and will break if deleted:\n");
            for (int i = 0; i < Math.min(3, referencingYamls.size()); i++) {
                sb.append("- ").append(referencingYamls.get(i).getFileName()).append("\n");
            }
            if (referencingYamls.size() > 3) {
                sb.append("...and ").append(referencingYamls.size() - 3).append(" more\n");
            }
            sb.append("\nDelete ").append(folderName).append(" anyway?");
            message = Component.literal(sb.toString());
        } else {
            message = Component.literal("Delete DimensionPreset \"" + folderName + "\"? This removes the entire folder.");
        }

        minecraft.gui.setScreen(new ConfirmScreen(
            confirmed -> {
                if (confirmed) {
                    if (DimensionPresetOperations.delete(preset.getFolder())) {
                        statusMessage = "Deleted " + folderName;
                        selectedIdx = -1;
                        PresetReloader.reload();
                    } else {
                        statusMessage = "Delete failed";
                    }
                }
                minecraft.gui.setScreen(this);
            },
            Component.literal("Delete DimensionPreset"),
            message,
            Component.literal("Delete"),
            Component.literal("Cancel")
        ));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);

        listWidget.render(g);

        if (validSelected()) {
            var preset = presets.get(selectedIdx);
            var info = preset.getConfig().getPresetInfo();
            int sx = detailsX();
            int sy = 40;
            g.text(font, EditorText.clip(font, "Folder:       " + preset.getFolderName(), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "DisplayName:  " + nullSafe(info.getDisplayName()), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "RegistryName: " + nullSafe(info.getRegistryName()), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "Author:       " + nullSafe(info.getAuthor()), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            g.text(font, EditorText.clip(font, "Description:  " + nullSafe(info.getDescription()), width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 12;
            var biomeList = preset.getBiomeConfigList();
            int biomeCount = biomeList == null ? 0 : biomeList.size();
            g.text(font, EditorText.clip(font, "Biomes:       " + biomeCount, width - sx - 10), sx, sy, 0xFFCCCCCC);
            sy += 16;
            if (Constants.DEFAULT_PRESET_NAME.equals(preset.getFolderName())) {
                g.text(font, EditorText.clip(font, "(DefaultPreset — cannot be deleted)", width - sx - 10), sx, sy, 0xFFAAAA44);
            }
        }

        if (statusMessage != null) {
            g.text(font, EditorText.clip(font, statusMessage, width - 100), 10, height - 12, 0xFFAAAA44);
        }
    }

    private static String nullSafe(String s) {
        return s == null ? "" : s;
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
