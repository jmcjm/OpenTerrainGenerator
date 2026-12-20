package com.pg85.otg.client.editor.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class UnsavedChangesPrompt {

    private UnsavedChangesPrompt() {}

    /** Asks before leaving an editor with unsaved changes; "Keep editing" goes back to the editor as it was. */
    static void confirmLeave(Screen editor, String what, Runnable leave) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new ConfirmScreen(
            confirmed -> {
                if (confirmed) {
                    leave.run();
                } else {
                    minecraft.gui.setScreen(editor);
                }
            },
            Component.literal("Discard unsaved changes?"),
            Component.literal("You have unsaved changes in " + what + ". Discard them?"),
            Component.literal("Discard"),
            Component.literal("Keep editing")
        ));
    }
}
