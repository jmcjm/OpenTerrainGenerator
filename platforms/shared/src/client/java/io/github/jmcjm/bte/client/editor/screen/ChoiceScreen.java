package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/** Chooses from a list with a search box: one entry, or several with a tick. */
final class ChoiceScreen<T> extends EditorScreen {

    private static final int MAX_WIDTH = 310;

    private final List<TextList.Entry<T>> entries;
    private final T current;
    private final Consumer<List<T>> onChoose;
    private final boolean isMultiple;
    private final Set<T> ticked = new LinkedHashSet<>();

    private EditBox search;
    private AbstractWidget list;
    private Button done;
    private Button cancel;
    private boolean isPlaced;

    private ChoiceScreen(Component title, Screen parent, List<TextList.Entry<T>> entries, T current, boolean isMultiple, Consumer<List<T>> onChoose) {
        super(title, parent);
        this.entries = entries;
        this.current = current;
        this.isMultiple = isMultiple;
        this.onChoose = onChoose;
    }

    /** @param current is selected at first, or null */
    static <T> ChoiceScreen<T> one(Component title, Screen parent, List<TextList.Entry<T>> entries, T current, Consumer<T> onChoose) {
        return new ChoiceScreen<>(title, parent, entries, current, false, chosen -> onChoose.accept(chosen.getFirst()));
    }

    static <T> ChoiceScreen<T> several(Component title, Screen parent, List<TextList.Entry<T>> entries, Consumer<List<T>> onChoose) {
        return new ChoiceScreen<>(title, parent, entries, null, true, onChoose);
    }

    static List<TextList.Entry<String>> names(List<String> names) {
        return names.stream().map(name -> new TextList.Entry<>(name, Component.literal(name))).toList();
    }

    @Override
    protected void create() {
        addTitle();
        search = addRenderableWidget(EditorText.searchBox(font, EditorText.tr("search"), text -> fill(false)));
        if (isMultiple) list = addRenderableWidget(new RowList());
        else list = addRenderableWidget(textList());
        done = button(isMultiple ? EditorText.tr("add") : CommonComponents.GUI_DONE, this::finish);
        cancel = button(CommonComponents.GUI_CANCEL, this::onClose);
        fill(true);
        if (list instanceof TextList<?>) select();
        setInitialFocus(search);
    }

    private TextList<T> textList() {
        TextList<T> list = new TextList<>();
        list.setOnSelect(value -> done.active = true);
        list.setOnOpen(value -> finish());
        return list;
    }

    @SuppressWarnings("unchecked")
    private void select() {
        ((TextList<T>) list).select(current);
        done.active = current != null;
    }

    @SuppressWarnings("unchecked")
    private void fill(boolean isFirst) {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        List<TextList.Entry<T>> shown = entries.stream()
            .filter(entry -> entry.text().stream().anyMatch(line -> line.getString().toLowerCase(Locale.ROOT).contains(wanted))).toList();
        if (isMultiple) {
            ((RowList) list).setRows(shown.stream().map(this::tickRow).toList(), false);
            done.active = !ticked.isEmpty();
        } else {
            TextList<T> texts = (TextList<T>) list;
            texts.setEntries(shown);
            if (!isFirst) texts.setScrollAmount(0);
            done.active = texts.getSelectedValue() != null;
        }
    }

    private RowList.Row tickRow(TextList.Entry<T> entry) {
        RowList.Row row = new RowList.Row(Component.empty());
        Checkbox box = Checkbox.builder(entry.text().getFirst(), font).selected(ticked.contains(entry.value()))
            .onValueChange((widget, isTicked) -> {
                if (isTicked) ticked.add(entry.value());
                else ticked.remove(entry.value());
                done.active = !ticked.isEmpty();
            }).build();
        return row.addWide(box);
    }

    @SuppressWarnings("unchecked")
    private void reveal() {
        ((TextList<T>) list).reveal(current);
    }

    @SuppressWarnings("unchecked")
    private void finish() {
        List<T> chosen = isMultiple ? new ArrayList<>(ticked) : Collections.singletonList(((TextList<T>) list).getSelectedValue());
        if (chosen.isEmpty() || chosen.getFirst() == null) return;
        minecraft.gui.setScreen(parent);
        onChoose.accept(chosen);
    }

    @Override
    protected void arrange() {
        int w = Math.min(MAX_WIDTH, width - 2 * MARGIN);
        int x = (width - w) / 2;
        int top = contentTop();
        search.setRectangle(w, 20, x, top);
        ((AbstractSelectionList<?>) list).updateSizeAndPosition(w, contentBottom() - top - ROW, x, top + ROW);
        if (!isPlaced && !isMultiple) reveal();
        isPlaced = true;
        placeFooter(0, 150, List.of(done, cancel));
    }
}
