package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

/** {@link ObjectViewport} as a widget of a screen, with a frame. */
public final class ObjectView extends AbstractWidget {

    private final ObjectViewport viewport;

    /** @param hasObjects whether there is anything to select */
    public ObjectView(boolean hasObjects) {
        super(0, 0, 100, 100, Component.empty());
        viewport = new ObjectViewport(EditorText.tr(hasObjects ? "objects.select" : "objects.preset_has_none").getString());
    }

    public ObjectViewport viewport() { return viewport; }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        graphics.outline(getX(), getY(), getWidth(), getHeight(), EditorText.GRAY);
        viewport.setBounds(getX() + 1, getY() + 1, getWidth() - 2, getHeight() - 2);
        viewport.render(graphics);
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        viewport.mouseDragged(event.x(), event.y(), dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return viewport.mouseScrolled(x, y, scrollY);
    }

    @Override
    public void playDownSound(SoundManager soundManager) {}

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        if (viewport.getDescription() != null) output.add(NarratedElementType.TITLE, Component.literal(viewport.getDescription()));
    }
}
