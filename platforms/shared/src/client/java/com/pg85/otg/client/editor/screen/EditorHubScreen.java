package com.pg85.otg.client.editor.screen;

import com.pg85.otg.OTG;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.PreviewButtons;
import com.pg85.otg.client.preview.PreviewScreen;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class EditorHubScreen extends Screen {

    private static final Logger LOG = LoggerFactory.getLogger(EditorHubScreen.class);

    private record PresetEntry(String displayName, String folderName, String resourceId, DimensionPreset preset) {}

    private static final int PRESET_ROW_Y = 24;

    private final List<PresetEntry> presets = new ArrayList<>();
    private int presetIndex;
    private String errorMessage;

    public EditorHubScreen() {
        this(0);
    }

    public EditorHubScreen(int presetIndex) {
        super(Component.literal("OTG Editor"));
        this.presetIndex = presetIndex;
    }

    @Override
    protected void init() {
        presets.clear();
        try {
            var engine = OTG.getEngine();
            if (engine != null) {
                for (DimensionPreset preset : engine.getDimensionPresetLoader().getAllDimensionPresets()) {
                    String display = preset.getConfig().getPresetInfo().getDisplayName();
                    if (display == null || display.isBlank()) display = preset.getFolderName();
                    String resId = Constants.MOD_ID_SHORT + ":" + preset.getRegistryName().toLowerCase(Locale.ROOT);
                    presets.add(new PresetEntry(display, preset.getFolderName(), resId, preset));
                }
            }
        } catch (Exception e) {
            LOG.error("Failed to load presets", e);
            errorMessage = "Failed to load presets: " + e.getMessage();
        }

        int cx = width / 2;
        int cardW = 140;
        int gap = 10;
        int leftX = cx - cardW - gap / 2;
        int rightX = cx + gap / 2;
        int bottomY = height - 30;

        // Back button — always present
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> {
            onClose();
        }).bounds(presets.isEmpty() ? cx - cardW / 2 : rightX, bottomY, cardW, 20).build());

        if (presets.isEmpty()) {
            if (errorMessage == null) errorMessage = "No presets found";
            return;
        }

        if (presetIndex >= presets.size()) presetIndex = 0;

        // Laid out to fit 427x240 GUI units (854x480 at GUI scale 2), the smallest window the game allows.
        int y = PRESET_ROW_Y;

        addRenderableWidget(Button.builder(Component.literal("\u25C0"), btn -> {
            presetIndex = (presetIndex - 1 + presets.size()) % presets.size();
            rebuildWidgets();
        }).bounds(leftX, y, 20, 20).build());

        addRenderableWidget(Button.builder(Component.literal("\u25B6"), btn -> {
            presetIndex = (presetIndex + 1) % presets.size();
            rebuildWidgets();
        }).bounds(rightX + cardW - 20, y, 20, 20).build());

        y += 24;

        addRenderableWidget(Button.builder(
            Component.literal("Manage DimensionPresets"),
            btn -> minecraft.gui.setScreen(new ManageDimensionPresetsScreen(this))
        ).bounds(leftX, y, cardW, 20).build());

        addRenderableWidget(Button.builder(
            Component.literal("Manage WorldPresets"),
            btn -> minecraft.gui.setScreen(new ManageWorldPresetsScreen(this))
        ).bounds(rightX, y, cardW, 20).build());

        y += 28;

        int cardH = 40;

        addRenderableWidget(Button.builder(Component.literal("World Settings"), btn -> {
            minecraft.gui.setScreen(new WorldSettingsScreen(getSelectedPreset(), presetIndex));
        }).bounds(leftX, y, cardW, cardH).build());

        addRenderableWidget(Button.builder(Component.literal("Biome Editor"), btn -> {
            minecraft.gui.setScreen(new BiomeEditorScreen(getSelectedPreset(), presetIndex));
        }).bounds(rightX, y, cardW, cardH).build());

        y += cardH + gap;

        addRenderableWidget(Button.builder(Component.literal("Group Settings"), btn -> {
            minecraft.gui.setScreen(new GroupSettingsScreen(getSelectedPreset(), presetIndex));
        }).bounds(leftX, y, cardW, cardH).build());

        addRenderableWidget(Button.builder(Component.literal("BO Store"), btn -> {
            minecraft.gui.setScreen(new BOBrowserScreen(getSelectedPreset(), this));
        }).bounds(rightX, y, cardW, cardH).build());

        y += cardH + 4;

        addRenderableWidget(Button.builder(Component.translatable("otg.pack.title"),
            btn -> minecraft.gui.setScreen(new PackPresetsScreen(this, null))
        ).bounds(leftX, y, 2 * cardW + gap, 20).build());

        addRenderableWidget(PreviewButtons.world(btn -> {
            var p = getSelectedPreset();
            minecraft.gui.setScreen(new PreviewScreen(this, p != null ? p.getFolderName() : null));
        }).bounds(leftX, bottomY, cardW, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);

        // Draw text AFTER super.extractRenderState() so it's on top of blur/background
        graphics.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);

        if (!presets.isEmpty()) {
            // Between the two arrows: 2 x 140 card width + 10 gap, minus the arrows and a margin
            String label = EditorText.clip(font, "Preset: " + presets.get(presetIndex).displayName, 290 - 2 * 24);
            graphics.centeredText(font, label, width / 2, PRESET_ROW_Y + 6, 0xFFFFFFFF);
        }

        if (errorMessage != null) {
            graphics.centeredText(font, errorMessage, width / 2, height / 2, 0xFFFF4444);
        }
    }

    private DimensionPreset getSelectedPreset() {
        return presets.isEmpty() ? null : presets.get(presetIndex).preset;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
