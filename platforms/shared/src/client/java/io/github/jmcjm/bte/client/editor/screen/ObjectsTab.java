package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner.BiomeEntry;
import io.github.jmcjm.bte.client.editor.data.BiomeLineParser;
import io.github.jmcjm.bte.client.editor.data.ObjectFiles;
import io.github.jmcjm.bte.client.editor.data.ObjectUses;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.FactsView;
import io.github.jmcjm.bte.client.editor.widget.FactsView.Fact;
import io.github.jmcjm.bte.client.editor.widget.ObjectTree;
import io.github.jmcjm.bte.client.editor.widget.ObjectView;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** All custom objects of the preset, and the biomes that use them. */
final class ObjectsTab extends EditorTab {

    private static final Logger LOG = LoggerFactory.getLogger(ObjectsTab.class);
    private static final int WIDE = 600;
    private static final String ALL = "";

    private final WorkspaceScreen screen;
    private final List<String> paths;
    private final EditBox search;
    private final CycleButton<String> type;
    private final ObjectTree tree;
    private final ObjectView view;
    private final StringWidget help;
    private final StringWidget name;
    private final FactsView facts = add(new FactsView());
    private final StringWidget usesTitle;
    private final TextList<String> uses = add(new TextList<>());
    private final Button usesButton;
    private final Button addToBiome;

    private @Nullable String selected;
    /** Null until all biomes have been read. */
    private @Nullable ObjectUses index;
    private List<String> biomes = List.of();
    private int x, y, width, height;

    ObjectsTab(WorkspaceScreen screen) {
        this.screen = screen;
        paths = ObjectFiles.scan(screen.workspace().getFolder(), BTE.getEngine().getBTERootFolder());
        tree = new ObjectTree(paths);
        search = add(EditorText.searchBox(font, EditorText.tr("objects.search", paths.size()), tree::setSearch));
        type = add(CycleButton.builder((String each) -> each.equals(ALL) ? EditorText.tr("all") : Component.literal(each), ALL)
            .withValues(Stream.concat(Stream.of(ALL), ObjectFiles.TYPES.stream()).toList())
            .create(EditorText.tr("objects.type"), (button, wanted) -> tree.setFilter(path -> wanted.equals(ALL) || ObjectFiles.type(path).equals(wanted))));
        add(tree);
        tree.setOnFile(this::select);
        view = add(new ObjectView(!paths.isEmpty()));
        help = add(new StringWidget(EditorText.gray(EditorText.tr(paths.isEmpty() ? "objects.put_files" : "objects.help")), font));
        name = add(new StringWidget(Component.empty(), font));
        usesTitle = add(new StringWidget(Component.empty(), font));
        uses.setOnSelect(biome -> screen.showBiome(biome, ObjectTree.objectName(selected)));
        usesButton = button(Component.empty(), this::chooseUse);
        addToBiome = button(EditorText.tr("objects.add_to_biome"), this::chooseBiome);
    }

    void show(String objectName) {
        paths.stream().filter(path -> ObjectTree.objectName(path).equalsIgnoreCase(objectName)).findFirst().ifPresent(path -> {
            search.setValue("");
            type.setValue(ALL);
            tree.setFilter(any -> true);
            tree.show(path);
            select(path);
        });
    }

    private void select(String path) {
        selected = path;
        view.viewport().show(ObjectTree.objectName(path), screen.preset().getFolderName());
        describe();
    }

    private void describe() {
        addToBiome.active = selected != null && view.viewport().getObject() != null;
        List<Fact> list = new ArrayList<>();
        biomes = List.of();
        if (selected != null) {
            list.add(new Fact("objects.type", Component.literal(ObjectFiles.type(selected))));
            int slash = selected.lastIndexOf('/');
            list.add(new Fact("objects.folder", Component.literal(slash < 0 ? "Objects" : selected.substring(0, slash))));
            String size = view.viewport().getSize();
            if (size != null) list.add(new Fact("objects.size", Component.literal(size)));
            if (index != null) biomes = index.biomesWith(ObjectTree.objectName(selected), screen.workspace());
        }
        name.setMessage(Component.literal(selected == null ? "" : ObjectTree.objectName(selected)));
        facts.setFacts(list);
        Component title = selected == null ? Component.empty() : index == null ? EditorText.tr("objects.uses.reading")
            : WorkspaceScreen.count("objects.uses", biomes.size());
        usesTitle.setMessage(EditorText.gray(title));
        usesButton.setMessage(selected == null ? EditorText.tr("objects.uses", "-") : title);
        usesButton.active = !biomes.isEmpty();
        uses.setEntries(biomes.stream().map(biome -> new TextList.Entry<>(biome, Component.literal(biome))).toList());
        uses.select(null);
        if (width > 0) arrange(x, y, width, height);
    }

    private void chooseUse() {
        AskScreen.show(ChoiceScreen.one(usesButton.getMessage(), screen, ChoiceScreen.names(biomes), null,
            biome -> screen.showBiome(biome, ObjectTree.objectName(selected))));
    }

    private void chooseBiome() {
        List<BiomeEntry> all = screen.workspace().getBiomes();
        AskScreen.show(ChoiceScreen.one(EditorText.tr("objects.choose_biome", ObjectTree.objectName(selected)), screen,
            all.stream().map(biome -> new TextList.Entry<>(biome, Component.literal(biome.name()))).toList(), null, biome -> addTo(biome)));
    }

    private void addTo(BiomeEntry entry) {
        try {
            addTo(screen.workspace().open(entry));
        } catch (IOException e) {
            LOG.error("Could not open {}", entry.path(), e);
            AskScreen.show(AskScreen.notice(screen, EditorText.tr("open_failed", entry.name()), Component.literal(String.valueOf(e.getMessage()))));
        }
    }

    private void addTo(BiomeDocument biome) {
        BiomeLineParser parser = new BiomeLineParser(biome.getName(), biome.getBiome().path(), screen.preset().getConfig());
        AskScreen.show(new AddObjectScreen(screen, screen.preset(), biome, parser, selected, (addition, object) -> {
            biome.setResources(addition.entries());
            screen.edited();
        }));
    }

    @Override
    protected void opened() {
        describe();
        // The biomes on disk may have changed since the last time; the old answer stays until the new one is there.
        List<BiomeEntry> entries = screen.workspace().getBiomes();
        var config = screen.preset().getConfig();
        Util.ioPool().execute(() -> {
            ObjectUses read = ObjectUses.read(entries, config);
            Minecraft.getInstance().execute(() -> {
                index = read;
                describe();
            });
        });
    }

    @Override
    protected void closed() {
        view.viewport().release();
    }

    @Override
    protected void arrange(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        hideAll();
        boolean isWide = width >= WIDE;
        int left = isWide ? EditorScreen.grow(width, 180, 0.12, 260) : width * 2 / 5;
        int typeWidth = isWide ? 64 : 60;
        place(search, x, y, left - typeWidth - GAP, 20);
        place(type, x + left - typeWidth, y, typeWidth, 20);
        tree.setVisible(true);
        tree.updateSizeAndPosition(left, height - 24, x, y + 24);

        int middleX = x + left + 2 * GAP;
        if (isWide) {
            int rightWidth = EditorScreen.grow(width, 140, 0.12, 220);
            int rightX = x + width - rightWidth;
            place(view, middleX, y, rightX - 2 * GAP - middleX, height - 13);
            place(help, middleX, y + height - 9, rightX - 2 * GAP - middleX, 9);
            name.setVisible(true);
            EditorScreen.placeLabel(name, rightX, y, rightWidth);
            facts.place(rightX, y + 13, rightWidth, 60);
            int usesY = y + facts.getHeight() + 21;
            place(usesTitle, rightX, usesY, rightWidth, 9);
            uses.setVisible(true);
            uses.updateSizeAndPosition(rightWidth, y + height - 24 - usesY - 12, rightX, usesY + 12);
            place(addToBiome, rightX, y + height - 20, rightWidth, 20);
        } else {
            int middleWidth = x + width - middleX;
            place(view, middleX, y, middleWidth, height - 24 - 40);
            name.setVisible(true);
            EditorScreen.placeLabel(name, middleX, y + height - 60, middleWidth);
            facts.place(middleX, y + height - 50, middleWidth, 26);
            int half = (middleWidth - GAP) / 2;
            place(usesButton, middleX, y + height - 20, half, 20);
            place(addToBiome, middleX + half + GAP, y + height - 20, middleWidth - half - GAP, 20);
        }
    }
}
