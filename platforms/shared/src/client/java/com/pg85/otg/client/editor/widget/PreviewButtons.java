package com.pg85.otg.client.editor.widget;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** The two previews have the same words on every screen, because it is easy to take one for the other. */
public final class PreviewButtons {

    private PreviewButtons() {}

    public static Button.Builder world(Button.OnPress onPress) {
        return Button.builder(Component.literal("Preview World"), onPress).size(84, 20)
            .tooltip(Tooltip.create(Component.literal(
                "Makes a temporary world from the whole preset, with all its biomes. Uses the files on disk: save first.")));
    }

    public static Button.Builder biome(Button.OnPress onPress) {
        return Button.builder(Component.literal("Preview Biome"), onPress).size(84, 20)
            .tooltip(Tooltip.create(Component.literal("Shows only the selected biome, with your unsaved changes.")));
    }
}
