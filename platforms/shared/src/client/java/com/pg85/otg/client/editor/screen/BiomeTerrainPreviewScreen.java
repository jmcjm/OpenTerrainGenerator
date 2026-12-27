package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.preview.biome.BiomePreview;
import com.pg85.otg.client.preview.biome.BiomePreviewView;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A biome as it generates, with the values it has in the editor. */
public class BiomeTerrainPreviewScreen extends Screen {

    private final Screen parent;
    private final BiomePreviewView.EditedBiome biome;
    private final BiomePreviewView view = new BiomePreviewView();

    private String seedText = "12345";
    private int size = 64;
    private boolean decorated = true;
    private boolean started = false;

    public BiomeTerrainPreviewScreen(Screen parent, BiomePreviewView.EditedBiome biome) {
        super(Component.literal("Biome Preview — " + biome.name()));
        this.parent = parent;
        this.biome = biome;
    }

    @Override
    protected void init() {
        int barY = height - 25;
        view.setBounds(0, 0, width, height - 30);

        EditBox seedInput = new EditBox(font, 4, barY, 80, 18, Component.literal("Seed"));
        seedInput.setValue(seedText);
        seedInput.setHint(Component.literal("Seed"));
        seedInput.setResponder(text -> seedText = text);
        addRenderableWidget(seedInput);

        int x = 90;
        for (int s : new int[]{64, 128, 256}) {
            Button sizeButton = addRenderableWidget(Button.builder(Component.literal(String.valueOf(s)), b -> {
                size = s;
                regenerate();
                rebuildWidgets();
            }).bounds(x, barY, 32, 20).build());
            sizeButton.active = s != size;
            x += 36;
        }

        addRenderableWidget(Button.builder(Component.literal(decorated ? "Objects: On" : "Objects: Off"), b -> {
            decorated = !decorated;
            regenerate();
            rebuildWidgets();
        }).bounds(x + 4, barY, 70, 20).build());
        x += 78;

        addRenderableWidget(Button.builder(Component.literal("Generate"), b -> regenerate())
            .bounds(x, barY, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
            .bounds(width - 54, barY, 50, 20).build());

        if (!started) {
            started = true;
            regenerate();
        }
    }

    private void regenerate() {
        view.generate(biome, new BiomePreview.Request(seed(), size, decorated));
    }

    private long seed() {
        String text = seedText.trim();
        if (text.isEmpty()) {
            return System.currentTimeMillis();
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return text.hashCode();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        view.render(graphics);
        graphics.centeredText(font, title, width / 2, 4, 0xFFFFFFFF);
        if (view.note() != null) {
            graphics.centeredText(font, EditorText.clip(font, view.note(), width - 8), width / 2, 16, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return view.mouseDragged(event.x(), event.y(), dragX, dragY) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaH, double deltaV) {
        return view.mouseScrolled(mouseX, mouseY, deltaV) || super.mouseScrolled(mouseX, mouseY, deltaH, deltaV);
    }

    @Override
    public void onClose() {
        view.close();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
