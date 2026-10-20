package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.widget.GameRulesListWidget;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Editor for a single WorldPresetConfig.GameRules instance.
 * Mutates the passed-in rules object in place via GameRulesListWidget.
 * Calls back onSave when user clicks Save; does nothing on Cancel.
 */
public class GameRulesEditorScreen extends Screen {

    private final WorldPresetConfig.GameRules rules;
    private final Screen parent;
    private final Consumer<WorldPresetConfig.GameRules> onSave;

    private GameRulesListWidget listWidget;
    private final List<EditBox> registeredRuleEditBoxes = new ArrayList<>();

    public GameRulesEditorScreen(WorldPresetConfig.GameRules rules,
                                   Screen parent,
                                   Consumer<WorldPresetConfig.GameRules> onSave,
                                   String title) {
        super(Component.literal(title));
        this.rules = rules;
        this.parent = parent;
        this.onSave = onSave;
    }

    @Override
    protected void init() {
        int listX = 10;
        int listY = 30;
        int listW = width - 20;
        int listH = height - 70;

        // Scroll and filter changes only swap the numeric EditBoxes: a full rebuildWidgets()
        // would recreate the list (losing scroll position and search text) and drop focus.
        listWidget = new GameRulesListWidget(listX, listY, listW, listH, rules, this::syncRuleEditBoxes);

        addRenderableWidget(listWidget.getSearchEditBox());
        registeredRuleEditBoxes.clear();
        syncRuleEditBoxes();

        addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
            onSave.accept(rules);
            minecraft.gui.setScreen(parent);
        }).bounds(width / 2 - 100, height - 30, 90, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cancel"), b ->
            minecraft.gui.setScreen(parent)
        ).bounds(width / 2 + 10, height - 30, 90, 20).build());
    }

    private void syncRuleEditBoxes() {
        for (EditBox eb : registeredRuleEditBoxes) removeWidget(eb);
        registeredRuleEditBoxes.clear();
        for (EditBox eb : listWidget.collectActiveEditBoxes()) {
            addRenderableWidget(eb);
            registeredRuleEditBoxes.add(eb);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // List first: 26.3 draws in submission order, so its numeric EditBoxes must come after it
        listWidget.render(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, 10, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int result = listWidget.mouseClickedResult(mouseX, mouseY);
        if (result != 0) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (listWidget.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (listWidget.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (listWidget.mouseScrolled(mouseX, mouseY, dy)) return true;
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
