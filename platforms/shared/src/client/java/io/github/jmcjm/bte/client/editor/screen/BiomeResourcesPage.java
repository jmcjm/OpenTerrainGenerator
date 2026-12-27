package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.data.ResourceEntry;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** The resource lines of a biome, in the order in which the game places them. */
final class BiomeResourcesPage {

    private static final int LABEL_WIDTH = 78;
    private static final int GAP = EditorScreen.GAP;

    private final WorkspaceScreen screen;
    private final Font font;
    private final Button kindButton;
    private final EditBox search;
    private final Button add;
    private final RowList rows = new RowList();
    private final StringWidget note;

    private @Nullable BiomeDocument document;
    private String kind = "";

    BiomeResourcesPage(WorkspaceScreen screen, EditorTab tab) {
        this.screen = screen;
        this.font = tab.font;
        kindButton = tab.button(Component.empty(), this::chooseKind);
        search = tab.add(EditorText.searchBox(font, EditorText.tr("search"), text -> fill(document, false)));
        add = tab.button(EditorText.tr("resources.add"), this::addLine);
        tab.add(rows);
        note = tab.add(new StringWidget(EditorText.gray(EditorText.tr("resources.order")), font));
    }

    void fill(@Nullable BiomeDocument shown, boolean keepPlace) {
        document = shown;
        kindButton.setMessage(EditorText.tr("resources.show", kind.isEmpty() ? EditorText.tr("all") : kind));
        List<ResourceEntry> visible = visible();
        List<RowList.Row> list = new ArrayList<>();
        for (int i = 0; i < visible.size(); i++) {
            ResourceEntry before = i > 0 ? visible.get(i - 1) : null;
            ResourceEntry after = i < visible.size() - 1 ? visible.get(i + 1) : null;
            list.add(row(visible.get(i), before, after));
        }
        rows.setRows(list, keepPlace);
    }

    private List<ResourceEntry> visible() {
        if (document == null) return List.of();
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        return document.getResources().stream().filter(entry -> !entry.isDeleted()
            && (kind.isEmpty() || kind.equals(entry.getFunctionName().trim())) && entry.getLine().toLowerCase(Locale.ROOT).contains(wanted)).toList();
    }

    private RowList.Row row(ResourceEntry entry, @Nullable ResourceEntry before, @Nullable ResourceEntry after) {
        String line = entry.getLine();
        int bracket = line.indexOf('(') + 1;
        String end = line.endsWith(")") ? ")" : "";
        String name = entry.getFunctionName().trim();
        RowList.Row row = new RowList.Row(Component.literal(name)).labelWidth(LABEL_WIDTH);
        row.addWide(EditorText.box(font, Component.literal(name), line.substring(bracket, line.length() - end.length()), text -> {
            entry.setLine(line.substring(0, bracket) + text + end);
            screen.edited();
        }));
        row.add(arrow("\u25B2", "resources.up", before, () -> move(entry, before, 0)), 20);
        row.add(arrow("\u25BC", "resources.down", after, () -> move(entry, after, 1)), 20);
        row.add(GroupsTab.remove(name, () -> change(list -> list.set(list.indexOf(entry), ResourceEntry.without(List.of(entry), entry).getFirst()))), 20);
        return row;
    }

    private static Button arrow(String text, String tooltip, @Nullable ResourceEntry neighbour, Runnable action) {
        Button button = Button.builder(Component.literal(text), widget -> action.run()).tooltip(EditorText.tip(tooltip)).build();
        button.active = neighbour != null;
        return button;
    }

    /** Lines that the search hides count too, so the line goes past its visible neighbour. */
    private void move(ResourceEntry entry, ResourceEntry neighbour, int offset) {
        change(list -> {
            list.remove(entry);
            list.add(list.indexOf(neighbour) + offset, entry);
        });
    }

    private void change(Consumer<List<ResourceEntry>> edit) {
        List<ResourceEntry> list = new ArrayList<>(document.getResources());
        edit.accept(list);
        document.setResources(list);
        fill(document, true);
        screen.edited();
    }

    private void chooseKind() {
        List<TextList.Entry<String>> kinds = new ArrayList<>(List.of(
            new TextList.Entry<>("", EditorText.tr("all"))));
        kinds.addAll(ChoiceScreen.names(document.getResources().stream().filter(entry -> !entry.isDeleted()).map(entry -> entry.getFunctionName().trim()).distinct().sorted().toList()));
        AskScreen.show(ChoiceScreen.one(EditorText.tr("resources.choose"), screen, kinds, kind, chosen -> {
            kind = chosen;
            fill(document, false);
        }));
    }

    private void addLine() {
        List<String> names = BiomeConfig.RESOURCE_QUEUE_RESOURCES.keySet().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        AskScreen.show(ChoiceScreen.one(EditorText.tr("resources.add.title"), screen, ChoiceScreen.names(names), null, name -> {
            kind = "";
            search.setValue("");
            change(list -> list.add(ResourceEntry.added(name + "()")));
            rows.setScrollAmount(Double.MAX_VALUE);
        }));
    }

    void arrange(int x, int y, int width, int height) {
        int addWidth = 65;
        int kindWidth = Math.min(110, width / 3);
        EditorTab.place(kindButton, x, y, kindWidth, 20);
        EditorTab.place(search, x + kindWidth + GAP, y, width - kindWidth - addWidth - 2 * GAP, 20);
        EditorTab.place(add, x + width - addWidth, y, addWidth, 20);
        rows.setVisible(true);
        rows.updateSizeAndPosition(width, height - 36, x, y + 24);
        EditorTab.place(note, x + 2, y + height - 9, width, 9);
    }
}
