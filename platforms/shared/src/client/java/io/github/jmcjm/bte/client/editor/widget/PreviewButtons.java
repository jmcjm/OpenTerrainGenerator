package io.github.jmcjm.bte.client.editor.widget;

import net.minecraft.client.gui.components.Button;

/** The two previews have the same words on every screen, because it is easy to take one for the other. */
public final class PreviewButtons {

    private PreviewButtons() {}

    public static Button.Builder world(Button.OnPress onPress) {
        return Button.builder(EditorText.tr("preview.world"), onPress).tooltip(EditorText.tip("preview.world.tooltip"));
    }

    public static Button.Builder biome(Button.OnPress onPress) {
        return Button.builder(EditorText.tr("preview.biome"), onPress).tooltip(EditorText.tip("preview.biome.tooltip"));
    }
}
