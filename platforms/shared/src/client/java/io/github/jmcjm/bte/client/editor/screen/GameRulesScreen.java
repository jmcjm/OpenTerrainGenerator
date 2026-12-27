package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.GameRuleRows;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/** The game rules of one dimension. */
final class GameRulesScreen extends EditorScreen {

    private final WorldPresetConfig.GameRules rules;
    private final Consumer<WorldPresetConfig.GameRules> onDone;
    private EditBox search;
    private RowList rows;
    private Button done;
    private Button cancel;

    /** @param rules is changed; give it a copy */
    GameRulesScreen(Component title, Screen parent, WorldPresetConfig.GameRules rules, Consumer<WorldPresetConfig.GameRules> onDone) {
        super(title, parent);
        this.rules = rules;
        this.onDone = onDone;
    }

    @Override
    protected void create() {
        addTitle();
        search = addRenderableWidget(EditorText.searchBox(font, EditorText.tr("search"), this::fill));
        rows = addRenderableWidget(new RowList());
        done = button(CommonComponents.GUI_DONE, () -> {
            onDone.accept(rules);
            onClose();
        });
        cancel = button(CommonComponents.GUI_CANCEL, this::onClose);
        fill("");
    }

    private void fill(String wanted) {
        rows.setRows(GameRuleRows.of(rules, wanted, () -> {}), false);
    }

    @Override
    protected void arrange() {
        int w = Math.min(310, width - 2 * MARGIN);
        int x = (width - w) / 2;
        search.setRectangle(w, 20, x, contentTop());
        rows.updateSizeAndPosition(w, contentBottom() - contentTop() - ROW, x, contentTop() + ROW);
        placeFooter(0, 150, List.of(done, cancel));
    }
}
