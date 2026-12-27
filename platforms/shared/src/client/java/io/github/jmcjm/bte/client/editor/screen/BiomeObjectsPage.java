package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.data.BiomeLineParser;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Kind;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Line;
import io.github.jmcjm.bte.client.editor.data.ObjectFiles;
import io.github.jmcjm.bte.client.editor.data.ResourceEntry;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.FactsView;
import io.github.jmcjm.bte.client.editor.widget.FactsView.Fact;
import io.github.jmcjm.bte.client.editor.widget.ObjectView;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextButton;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectCollection.ObjectLocation;
import io.github.jmcjm.bte.customobject.CustomObjectCollection.ObjectOrigin;
import io.github.jmcjm.bte.customobject.bo2.BO2;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource.NamedObject;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The custom objects of a biome: each line that names some, opened to its objects, beside the 3D view of the selected one. */
final class BiomeObjectsPage {

    private static final int GAP = EditorScreen.GAP;
    private static final int WARNING = 0xFFFFAA00;

    /** @param object null for a line BTE cannot read or that names nothing */
    private record Item(ResourceEntry entry, @Nullable NamedObject object) {}

    private final WorkspaceScreen screen;
    private final Font font;
    private final EditBox search;
    private final Button undo;
    private final Button add;
    private final RowList rows = new RowList();
    private final ObjectView view;
    private final StringWidget name;
    private final FactsView facts;
    private final MultiLineTextWidget problemText;
    private final Button showInObjects;

    private @Nullable BiomeDocument document;
    private @Nullable BiomeLineParser parser;
    private List<Line> lines = List.of();
    private final Set<ResourceEntry> open = new HashSet<>();
    private @Nullable Item selected;
    private RowList.@Nullable Row selectedRow;
    private final Deque<List<ResourceEntry>> history = new ArrayDeque<>();
    private final Map<String, ObjectLocation> locations = new HashMap<>();
    /** The place of the view and what stands below it. */
    private int x, y, width, height;
    private boolean isWide;

    BiomeObjectsPage(WorkspaceScreen screen, EditorTab tab) {
        this.screen = screen;
        this.font = tab.font;
        search = tab.add(EditorText.searchBox(font, EditorText.tr("search"), text -> refresh(false)));
        undo = tab.button(EditorText.tr("undo"), this::undo);
        add = tab.button(EditorText.tr("objects.add"), this::addObject);
        tab.add(rows);
        view = tab.add(new ObjectView(true));
        name = tab.add(new StringWidget(Component.empty(), font));
        facts = tab.add(new FactsView());
        problemText = tab.add(new MultiLineTextWidget(Component.empty(), font));
        showInObjects = tab.button(EditorText.tr("objects.show"), () -> screen.showObject(selected.object().name()));
    }

    void fill(@Nullable BiomeDocument shown, boolean keepPlace) {
        String selectedObject = null;
        if (shown != document) {
            // After Save the same biome comes with new lines.
            if (keepPlace && selected != null && selected.object() != null) selectedObject = selected.object().name();
            document = shown;
            parser = shown == null ? null : new BiomeLineParser(shown.getName(), shown.getBiome().path(), screen.preset().getConfig());
            open.clear();
            history.clear();
            select(null);
        }
        refresh(keepPlace);
        if (selectedObject != null) show(selectedObject);
    }

    /** Selects the first line with this object. */
    void show(String object) {
        show(lines, object);
    }

    private void show(List<Line> among, String object) {
        for (Line line : among) {
            for (NamedObject named : line.objects()) {
                if (!named.name().equalsIgnoreCase(object)) continue;
                open.add(line.entry());
                select(new Item(line.entry(), named));
                refresh(true);
                if (selectedRow != null) rows.reveal(selectedRow);
                return;
            }
        }
    }

    private void refresh(boolean keepPlace) {
        lines = document == null ? List.of() : BiomeObjects.read(document.getResources(), parser);
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        List<RowList.Row> list = new ArrayList<>();
        selectedRow = null;
        for (Line line : lines) {
            List<NamedObject> matching = line.objects().stream().filter(object -> object.name().toLowerCase(Locale.ROOT).contains(wanted)).toList();
            if (matching.isEmpty() && !line.entry().getLine().toLowerCase(Locale.ROOT).contains(wanted)) continue;
            if (line.objects().size() <= 1) {
                list.add(objectRow(line, line.objects().isEmpty() ? null : line.objects().getFirst(), 0));
                continue;
            }
            boolean isOpen = open.contains(line.entry()) || !wanted.isEmpty();
            list.add(lineRow(line, isOpen));
            if (isOpen) (matching.isEmpty() ? line.objects() : matching).forEach(object -> list.add(objectRow(line, object, 1)));
        }
        if (list.isEmpty() && document != null) list.add(RowList.Row.heading(EditorText.tr("objects.none")));
        rows.setRows(list, keepPlace);
        undo.active = !history.isEmpty();
    }

    private RowList.Row lineRow(Line line, boolean isOpen) {
        TextButton text = TextButton.row(Component.literal((isOpen ? "\u25BC " : "\u25B6 ") + commonName(line.objects())),
            EditorText.tr("objects.line", line.title(), line.objects().size()), line.unused() != null ? WARNING : EditorText.WHITE, 0,
            () -> false, () -> {
                if (!open.remove(line.entry())) open.add(line.entry());
                refresh(true);
            });
        text.setTooltip(tooltip(line, null));
        return new RowList.Row(Component.empty()).addWide(text).add(GroupsTab.remove(line.entry().getLine(), () -> change(ResourceEntry.without(document.getResources(), line.entry()))), 20);
    }

    private RowList.Row objectRow(Line line, @Nullable NamedObject object, int indent) {
        Item item = new Item(line.entry(), object);
        Component problem = problem(line, object, null);
        int color = line.error() != null || isMissing(object) ? EditorText.RED : problem != null ? WARNING : EditorText.WHITE;
        MutableComponent right = Component.literal(indent == 0 ? line.title() : "");
        if (object != null && object.chance() != null) right.append(indent == 0 ? "  " : "").append(chance(line, object));
        TextButton text = TextButton.row(Component.literal(object == null ? line.entry().getLine() : object.name()), right, color, indent,
            () -> isSelected(item), () -> select(item));
        text.setTooltip(tooltip(line, problem));
        RowList.Row row = new RowList.Row(Component.empty()).addWide(text).add(GroupsTab.remove(object == null ? line.entry().getLine() : object.name(),
            () -> change(object == null ? ResourceEntry.without(document.getResources(), line.entry()) : BiomeObjects.remove(document.getResources(), line, object))), 20);
        if (isSelected(item)) selectedRow = row;
        return row;
    }

    private boolean isSelected(Item item) {
        return selected != null && selected.entry() == item.entry() && (item.object() == null ? selected.object() == null
            : selected.object() != null && selected.object().argument() == item.object().argument());
    }

    private static Tooltip tooltip(Line line, @Nullable Component problem) {
        MutableComponent text = EditorText.gray(Component.literal(line.entry().getLine()));
        return Tooltip.create(problem == null ? text : problem.copy().append("\n").append(text));
    }

    private Component chance(Line line, NamedObject object) {
        if (BiomeObjects.isStartSwitch(line.kind(), parser)) {
            return BiomeObjects.startsHere(object) ? Component.empty() : EditorText.tr("objects.branches_only");
        }
        return Component.literal(percent(object.chance()));
    }

    private static String percent(double chance) {
        return BigDecimal.valueOf(chance).stripTrailingZeros().toPlainString() + "%";
    }

    /** What the names of a line begin with, or the first name. */
    private static String commonName(List<NamedObject> objects) {
        String common = objects.getFirst().name();
        for (NamedObject object : objects) {
            int same = 0;
            while (same < Math.min(common.length(), object.name().length()) && common.charAt(same) == object.name().charAt(same)) same++;
            common = common.substring(0, same);
        }
        common = common.replaceAll("[_\\- ]+$", "");
        return common.length() >= 3 ? common : objects.getFirst().name() + "...";
    }

    private ObjectLocation locate(String name) {
        return locations.computeIfAbsent(name, key -> BTE.getEngine().getCustomObjectManager().getGlobalObjects()
            .locate(key, screen.preset().getFolderName(), BTE.getEngine().getBTERootFolder()));
    }

    private boolean isMissing(@Nullable NamedObject object) {
        return object != null && locate(object.name()).origin() == ObjectOrigin.MISSING;
    }

    private @Nullable Component problem(Line line, @Nullable NamedObject object, @Nullable CustomObject loaded) {
        if (line.error() != null) return Component.literal(line.error());
        if (line.unused() != null) return Component.literal(line.unused());
        if (object == null) return EditorText.tr("objects.names_nothing");
        return switch (locate(object.name()).origin()) {
            case MISSING -> EditorText.tr("objects.missing");
            case IGNORED_NAME -> EditorText.tr("objects.ignored");
            default -> {
                String misfit = loaded == null ? null : BiomeObjects.misfit(line.kind(), loaded, parser.structureType());
                yield misfit == null ? null : Component.literal(misfit);
            }
        };
    }

    private void select(@Nullable Item item) {
        selected = item;
        showInObjects.active = false;
        name.setMessage(Component.empty());
        facts.setFacts(List.of());
        problemText.setMessage(Component.empty());
        if (item == null) {
            view.viewport().clear();
            return;
        }
        Line line = BiomeObjects.read(document.getResources(), parser).stream().filter(each -> each.entry() == item.entry()).findFirst().orElse(null);
        if (line == null) return;
        ObjectLocation location = item.object() == null ? null : locate(item.object().name());
        if (location == null || location.file() == null) {
            view.viewport().showMessage(EditorText.tr(location != null && location.origin() == ObjectOrigin.MINECRAFT_TREE
                ? "objects.minecraft_tree" : "objects.no_picture").getString());
        } else {
            view.viewport().show(item.object().name(), screen.preset().getFolderName());
        }
        CustomObject loaded = view.viewport().getObject();
        showInObjects.active = location != null && location.origin() == ObjectOrigin.PRESET;

        name.setMessage(Component.literal(item.object() == null ? line.title() : item.object().name()));
        List<Fact> list = new ArrayList<>();
        if (loaded != null) list.add(new Fact("objects.type", Component.literal(loaded.getClass().getSimpleName())));
        list.add(new Fact("objects.line_kind", Component.literal(line.title())));
        Component chance = chanceText(line, item.object(), loaded);
        if (chance != null) list.add(new Fact("objects.chance", chance));
        if (location != null && location.origin() == ObjectOrigin.GLOBAL) list.add(new Fact("objects.folder", Component.literal("GlobalObjects")));
        facts.setFacts(list);
        Component problem = problem(line, item.object(), loaded);
        if (problem != null) problemText.setMessage(problem.copy().withColor(WARNING));
        if (width > 0) arrangeView();
    }

    private @Nullable Component chanceText(Line line, @Nullable NamedObject object, @Nullable CustomObject loaded) {
        if (object == null) return null;
        if (line.kind() == Kind.CUSTOM_OBJECT) {
            if (loaded instanceof BO3 bo3) {
                int tries = bo3.getConfig().getFrequency();
                return EditorText.tr(tries == 1 ? "objects.chance.bo3.one" : "objects.chance.bo3", tries, percent(bo3.getConfig().getRarity()));
            }
            return loaded instanceof BO2 bo2 ? EditorText.tr("objects.chance.bo2", bo2.getRarity() + "%") : null;
        }
        if (!BiomeObjects.isStartSwitch(line.kind(), parser)) return Component.literal(percent(object.chance()));
        return EditorText.tr(BiomeObjects.startsHere(object) ? "objects.chance.start" : "objects.chance.branches");
    }

    private void change(List<ResourceEntry> updated) {
        history.push(document.getResources());
        apply(updated);
    }

    private void undo() {
        if (!history.isEmpty()) apply(history.pop());
    }

    private void apply(List<ResourceEntry> updated) {
        document.setResources(updated);
        if (selected != null && !updated.contains(selected.entry())) select(null);
        refresh(true);
        screen.edited();
    }

    private void addObject() {
        AskScreen.show(new AddObjectScreen(screen, screen.preset(), document, parser, null, (addition, object) -> {
            change(addition.entries());
            search.setValue("");
            show(lines.stream().filter(line -> line.entry() == addition.changed()).toList(), object);
        }));
    }

    /** @param wideView the width of the picture in a wide window, or 0 */
    void arrange(int x, int y, int width, int height, int wideView) {
        boolean isWide = wideView > 0;
        int viewWidth = isWide ? wideView : width * 2 / 5;
        int listWidth = width - viewWidth - 2 * GAP;
        int addWidth = isWide ? 80 : 46;
        add.setMessage(EditorText.tr(isWide ? "objects.add" : "objects.add.short"));
        EditorTab.place(search, x, y, listWidth - addWidth - 40 - 2 * GAP, 20);
        EditorTab.place(undo, x + listWidth - addWidth - 40 - GAP, y, 40, 20);
        EditorTab.place(add, x + listWidth - addWidth, y, addWidth, 20);
        rows.setVisible(true);
        rows.updateSizeAndPosition(listWidth, height - 24, x, y + 24);

        this.x = x + width - viewWidth;
        this.y = y;
        this.width = viewWidth;
        this.height = height;
        this.isWide = isWide;
        arrangeView();
        EditorTab.place(showInObjects, this.x, y + height - 20, viewWidth, 20);
    }

    private void arrangeView() {
        int viewHeight = isWide ? height - 24 - 90 : Math.min(width, height - 24 - 60);
        EditorTab.place(view, x, y, width, viewHeight);
        int top = y + viewHeight + 4;
        name.setVisible(true);
        EditorScreen.placeLabel(name, x, top, width);
        int bottom = y + height - 24;
        facts.place(x, top + 11, width, bottom - top - 11);
        top += 13 + facts.getHeight();
        int rows = (bottom - top) / 9;
        problemText.setVisible(rows > 0);
        problemText.setMaxWidth(width).setMaxRows(Math.max(1, rows)).setPosition(x, top);
    }

    void close() {
        view.viewport().release();
    }
}
