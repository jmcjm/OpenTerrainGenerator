package io.github.jmcjm.bte.client.editor.widget;

import io.github.jmcjm.bte.client.preview.biome.BiomePreview;
import io.github.jmcjm.bte.client.preview.biome.BiomePreviewView;
import io.github.jmcjm.bte.client.preview.biome.BiomePreviewView.EditedBiome;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** {@link BiomePreviewView} as a widget of a screen, with a frame. */
public final class BiomeView extends AbstractWidget {

    /** What the small and the large view of a biome have in common. */
    public static final class Settings {
        public String seed = "12345";
        public boolean hasObjects = true;

        /** Text is a seed too, as in the game. */
        private long seedNumber() {
            String text = seed.trim();
            try {
                return text.isEmpty() ? 0 : Long.parseLong(text);
            } catch (NumberFormatException e) {
                return text.hashCode();
            }
        }
    }

    private final BiomePreviewView view = new BiomePreviewView();
    private boolean isRunning;

    public BiomeView() {
        super(0, 0, 100, 100, Component.empty());
    }

    public void generate(EditedBiome biome, Settings settings, int size) {
        isRunning = true;
        view.generate(biome, new BiomePreview.Request(settings.seedNumber(), size, settings.hasObjects));
    }

    /** Stops a running job and frees the picture. */
    public void close() {
        if (isRunning) view.close();
        isRunning = false;
    }

    public boolean isRunning() { return isRunning; }

    /** Where the place is and what is left out; empty while there is no picture. */
    public String note() { return view.note() == null ? "" : view.note(); }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        graphics.outline(getX(), getY(), getWidth(), getHeight(), EditorText.GRAY);
        view.setBounds(getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2);
        view.render(graphics);
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        view.mouseDragged(event.x(), event.y(), dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return view.mouseScrolled(x, y, scrollY);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.literal(note()));
    }
}
