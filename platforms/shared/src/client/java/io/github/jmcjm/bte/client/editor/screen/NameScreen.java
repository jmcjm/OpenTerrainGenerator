package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.widget.EditorText;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Asks for the name of a new biome or group. */
final class NameScreen extends EditorScreen {

    private final String suggested;
    private final Function<String, @Nullable Component> check;
    private final Consumer<String> onName;
    private EditBox box;
    private StringWidget label;
    private StringWidget problem;
    private Button create;
    private Button cancel;

    /** @param check what is wrong with a name, or null */
    NameScreen(Component title, Screen parent, String suggested, Function<String, @Nullable Component> check, Consumer<String> onName) {
        super(title, parent);
        this.suggested = suggested;
        this.check = check;
        this.onName = onName;
    }

    @Override
    protected void create() {
        addTitle();
        label = addRenderableWidget(new StringWidget(EditorText.gray(EditorText.tr("name")), font));
        box = addRenderableWidget(EditorText.box(font, EditorText.tr("name"), suggested, text -> validate()));
        problem = addRenderableWidget(new StringWidget(Component.empty(), font));
        create = button(EditorText.tr("create"), this::finish);
        cancel = button(CommonComponents.GUI_CANCEL, this::onClose);
        validate();
        setInitialFocus(box);
    }

    private void validate() {
        String name = box.getValue().trim();
        Component wrong = name.isEmpty() ? EditorText.tr("name.empty") : check.apply(name);
        problem.setMessage(wrong == null ? Component.empty() : wrong.copy().withColor(EditorText.RED));
        create.active = wrong == null;
    }

    private void finish() {
        minecraft.gui.setScreen(parent);
        onName.accept(box.getValue().trim());
    }

    @Override
    protected void arrange() {
        int w = Math.min(310, width - 2 * MARGIN);
        int x = (width - w) / 2;
        int y = (contentTop() + contentBottom()) / 2 - 24;
        placeLabel(label, x, y, w);
        box.setRectangle(w, 20, x, y + 11);
        placeLabel(problem, x, y + 36, w);
        placeFooter(0, 150, List.of(create, cancel));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && create.active && getFocused() == box) {
            finish();
            return true;
        }
        return super.keyPressed(event);
    }
}
