package io.github.jmcjm.bte.client.editor.screen;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** The game's question screen with any number of answers. The last one is what Escape does. */
final class AskScreen extends ConfirmScreen {

    record Answer(Component text, Runnable action) {}

    private final List<Answer> answers;

    AskScreen(Component title, Component message, Answer... answers) {
        super(yes -> {}, title, message);
        this.answers = List.of(answers);
    }

    /** Yes runs the action, no goes back. */
    static AskScreen confirm(Screen back, Component title, Component message, Component yes, Runnable action) {
        return new AskScreen(title, message, new Answer(yes, action), new Answer(CommonComponents.GUI_CANCEL, () -> show(back)));
    }

    static AskScreen notice(Screen back, Component title, Component message) {
        return new AskScreen(title, message, new Answer(CommonComponents.GUI_BACK, () -> show(back)));
    }

    static void show(Screen screen) {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(screen);
    }

    @Override
    protected void addButtons(LinearLayout buttons) {
        int width = Math.min(150, (this.width - 2 * EditorScreen.MARGIN) / answers.size() - EditorScreen.GAP);
        for (Answer answer : answers) {
            buttons.addChild(Button.builder(answer.text(), button -> answer.action().run()).width(width).build());
        }
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (!hasPressedEscape(event)) return super.keyPressed(event);
        answers.getLast().action().run();
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
