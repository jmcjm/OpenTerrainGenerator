package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.data.BiomeFileScanner;
import com.pg85.otg.client.editor.widget.ScrollableListWidget;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class BiomeSelectDialog extends Screen {

    private final DimensionPreset preset;
    private final Screen parent;
    private final Consumer<String> onSelect;
    private ScrollableListWidget biomeList;
    private List<String> biomeNames;

    public BiomeSelectDialog(DimensionPreset preset, Screen parent, Consumer<String> onSelect) {
        super(Component.literal("Select Biome"));
        this.preset = preset;
        this.parent = parent;
        this.onSelect = onSelect;
    }

    @Override
    protected void init() {
        biomeNames = BiomeFileScanner.scan(preset.getFolder()).stream()
            .map(BiomeFileScanner.BiomeEntry::name)
            .collect(Collectors.toList());

        biomeList = new ScrollableListWidget(width / 4, 30, width / 2, height - 80, 16);
        biomeList.setItems(biomeNames);

        addRenderableWidget(Button.builder(Component.literal("Assign"), btn -> {
            int idx = biomeList.getSelectedIndex();
            if (idx >= 0 && idx < biomeNames.size()) {
                onSelect.accept(biomeNames.get(idx));
                minecraft.gui.setScreen(parent);
            }
        }).bounds(width / 2 - 60, height - 35, 50, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cancel"), btn -> {
            minecraft.gui.setScreen(parent);
        }).bounds(width / 2 + 10, height - 35, 50, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
        biomeList.render(graphics);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        if (biomeList.mouseClicked(mouseX, mouseY)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dH, double dV) {
        if (biomeList.mouseScrolled(mouseX, mouseY, dV)) return true;
        return super.mouseScrolled(mouseX, mouseY, dH, dV);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (biomeList.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (biomeList.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
