package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.data.BiomeFileScanner;
import com.pg85.otg.client.editor.data.ResourceEntry;
import com.pg85.otg.client.editor.widget.BiomeObjectsPanel;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/** Frame around the objects of one biome. */
public class BiomeObjectsScreen extends Screen {

    private final Screen parent;
    private final BiomeObjectsPanel panel;

    public BiomeObjectsScreen(Screen parent, DimensionPreset preset, BiomeFileScanner.BiomeEntry biome,
                              List<ResourceEntry> entries, Consumer<List<ResourceEntry>> onChange) {
        super(Component.literal("Objects of " + biome.name()));
        this.parent = parent;
        this.panel = new BiomeObjectsPanel(preset, biome, entries, onChange);
    }

    @Override
    protected void init() {
        panel.init(this::addRenderableWidget, 4, 17, width - 8, height - 46);
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> onClose())
            .bounds(width - 54, height - 24, 50, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // The panel first: 26.3 draws in submission order, so the widgets must come after it
        panel.render(graphics);
        super.extractRenderState(graphics);
        graphics.centeredText(font, EditorText.clip(font, title.getString(), width - 8), width / 2, 4, 0xFFFFFFFF);
        graphics.text(font, "Save in the Biome Editor writes the changes.", 6, height - 18, 0xFF888888);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return panel.mouseClicked(event.x(), event.y()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaH, double deltaV) {
        return panel.mouseScrolled(mouseX, mouseY, deltaV) || super.mouseScrolled(mouseX, mouseY, deltaH, deltaV);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return panel.mouseDragged(event.x(), event.y(), dragX, dragY) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return panel.mouseReleased() || super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        panel.release();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
