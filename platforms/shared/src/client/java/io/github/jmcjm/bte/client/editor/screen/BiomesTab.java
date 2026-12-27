package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner.BiomeEntry;
import io.github.jmcjm.bte.client.editor.data.BiomeGroupData;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace;
import io.github.jmcjm.bte.client.editor.data.PropertyCategory;
import io.github.jmcjm.bte.client.editor.data.PropertyDefinition;
import io.github.jmcjm.bte.client.editor.data.PropertyValue;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.SettingRow;
import io.github.jmcjm.bte.client.editor.widget.TextButton;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The biomes of the preset: the list, and the pages of the selected one. */
final class BiomesTab extends EditorTab {

    private static final Logger LOG = LoggerFactory.getLogger(BiomesTab.class);
    /** Below this the list and the pages are buttons. */
    private static final int WIDE = 600;
    private static final int LIST_WIDTH = 150;
    /** What makes the shape of a biome comes before the finer settings. */
    private static final Set<String> FIRST_SETTINGS = Set.of("BiomeHeight", "BiomeVolatility");

    enum Page {
        TERRAIN(PropertyCategory.BIOME_TERRAIN), PLACEMENT(PropertyCategory.BIOME_PLACEMENT), LOOK(PropertyCategory.ADVANCED),
        STRUCTURES(PropertyCategory.BIOME_STRUCTURES), MOBS(PropertyCategory.MOBS), OBJECTS(null), RESOURCES(null);

        private final @Nullable PropertyCategory category;

        Page(@Nullable PropertyCategory category) { this.category = category; }

        Component text() { return EditorText.tr("page." + name().toLowerCase(Locale.ROOT)); }
    }

    private final WorkspaceScreen screen;
    private final PresetWorkspace workspace;

    private final EditBox search;
    private final Button filterButton;
    private final TextList<BiomeEntry> biomes = add(new TextList<>());
    private final Button choose;
    private final Button create;
    private final Button clone;
    private final Button delete;
    private final CycleButton<Page> pageButton;
    private final List<TextButton> pageLinks = new ArrayList<>();
    private final EditBox settingSearch;
    private final RowList settings = add(new RowList());
    private final StringWidget hint;
    private final BiomeObjectsPage objects;
    private final BiomeResourcesPage resources;
    private final BiomePreviewColumn preview;

    private @Nullable BiomeGroupData filter;
    private @Nullable BiomeDocument document;
    private Page page = Page.TERRAIN;
    private int settingsWidth;
    private int x, y, width, height;

    BiomesTab(WorkspaceScreen screen) {
        this.screen = screen;
        this.workspace = screen.workspace();
        search = add(EditorText.searchBox(font, EditorText.tr("biomes.search"), text -> fillBiomes(false)));
        filterButton = button(Component.empty(), this::chooseFilter);
        biomes.setOnSelect(this::select);
        choose = button(Component.empty(), this::chooseBiome);
        create = button(EditorText.tr("new"), this::newBiome);
        clone = button(EditorText.tr("clone"), this::cloneBiome);
        delete = button(EditorText.tr("delete"), this::askDelete);
        pageButton = add(CycleButton.builder(Page::text, page).withValues(Page.values()).create(EditorText.tr("page"), (button, value) -> show(value)));
        for (Page each : Page.values()) pageLinks.add(add(TextButton.page(each.text(), () -> page == each, () -> show(each))));
        settingSearch = add(EditorText.searchBox(font, EditorText.tr("biomes.search_settings"), text -> fillSettings(false)));
        hint = add(new StringWidget(EditorText.gray(EditorText.tr("biomes.select")), font));
        objects = new BiomeObjectsPage(screen, this);
        resources = new BiomeResourcesPage(screen, this);
        preview = new BiomePreviewColumn(screen, this);
        fillBiomes(true);
        select(null);
    }

    /** The page of the biome on which a setting stands. */
    static Component pageName(PropertyDefinition definition) {
        for (Page page : Page.values()) {
            if (page.category == definition.category()) return page.text();
        }
        if (definition.category() == PropertyCategory.BIOME_IDENTITY) return Page.TERRAIN.text();
        return Component.empty();
    }

    boolean needsPreviewButton() {
        return document != null && !showsPreview();
    }

    private void fillBiomes(boolean keepPlace) {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        biomes.setEntries(workspace.getBiomes().stream()
            .filter(biome -> biome.name().toLowerCase(Locale.ROOT).contains(wanted) && (filter == null || filter.getBiomes().contains(biome.name())))
            .map(biome -> new TextList.Entry<>(biome, Component.literal(biome.name()))).toList());
        biomes.select(document == null ? null : document.getBiome());
        if (!keepPlace) biomes.setScrollAmount(0);
        filterButton.setMessage(EditorText.tr("biomes.group", filter == null ? EditorText.tr("all") : filter.getName()));
    }

    private void select(@Nullable BiomeEntry biome) {
        select(biome, false);
    }

    private void select(@Nullable BiomeEntry biome, boolean keepPlace) {
        document = null;
        Component problem = null;
        if (biome != null) {
            try {
                document = workspace.open(biome);
            } catch (IOException e) {
                LOG.error("Could not open {}", biome.path(), e);
                problem = EditorText.tr("open_failed", biome.name());
            }
        }
        hint.setMessage(problem != null ? problem.copy().withColor(EditorText.RED) : EditorText.gray(EditorText.tr("biomes.select")));
        biomes.select(biome);
        choose.setMessage(EditorText.tr("biomes.current", document == null ? "-" : document.getName()));
        clone.active = delete.active = document != null;
        preview.show(document);
        fillPage(keepPlace);
        if (width > 0) arrange(x, y, width, height);
        screen.updateFooter();
    }

    /** @param object is selected on the page of the objects, or null for the page that was open */
    void show(String biomeName, @Nullable String object) {
        workspace.getBiomes().stream().filter(biome -> biome.name().equals(biomeName)).findFirst().ifPresent(biome -> {
            search.setValue("");
            filter = null;
            select(biome);
            fillBiomes(true);
            biomes.reveal(biome);
            if (object != null) {
                show(Page.OBJECTS);
                objects.show(object);
            }
        });
    }

    void show(Page shown) {
        page = shown;
        // A search shows the settings of all pages, so choosing one ends it.
        settingSearch.setValue("");
        pageButton.setValue(shown);
        fillPage(false);
        arrange(x, y, width, height);
        screen.updateFooter();
    }

    private void fillPage(boolean keepPlace) {
        switch (page) {
            case OBJECTS -> objects.fill(document, keepPlace);
            case RESOURCES -> resources.fill(document, keepPlace);
            default -> fillSettings(keepPlace);
        }
    }

    private void fillSettings(boolean keepPlace) {
        List<RowList.Row> rows = new ArrayList<>();
        if (document != null) {
            BiomeDocument biome = document;
            boolean hasSource = biome.getProperties().stream().anyMatch(property -> workspace.resolve(biome, property).choices().size() > 1);
            String wanted = settingSearch.getValue().toLowerCase(Locale.ROOT);
            if (wanted.isEmpty()) {
                addSettings(rows, biome, hasSource, page.category, "", null);
                // These have no page of their own.
                if (page == Page.TERRAIN) addOtherSettings(rows, biome, hasSource, "");
            } else {
                for (Page each : Page.values()) {
                    if (each.category != null) addSettings(rows, biome, hasSource, each.category, wanted, each.text());
                }
                addOtherSettings(rows, biome, hasSource, wanted);
            }
        }
        settings.setRows(rows, keepPlace);
    }

    private void addOtherSettings(List<RowList.Row> rows, BiomeDocument biome, boolean hasSource, String wanted) {
        addSettings(rows, biome, hasSource, PropertyCategory.BIOME_IDENTITY, wanted, EditorText.tr("biomes.identity"));
        addSettings(rows, biome, hasSource, PropertyCategory.UNCATEGORIZED, wanted, EditorText.tr("biomes.unknown"));
    }

    /** @param heading stands above the settings, if there are any */
    private void addSettings(List<RowList.Row> rows, BiomeDocument biome, boolean hasSource, PropertyCategory category, String wanted, @Nullable Component heading) {
        List<PropertyValue> found = biome.getProperties().stream()
            .filter(property -> property.getDefinition().category() == category && property.getDefinition().name().toLowerCase(Locale.ROOT).contains(wanted))
            .sorted(Comparator.comparing(property -> !FIRST_SETTINGS.contains(property.getDefinition().name()))).toList();
        if (heading != null && !found.isEmpty()) rows.add(RowList.Row.heading(heading));
        found.forEach(property -> rows.add(row(biome, property, hasSource)));
    }

    private RowList.Row row(BiomeDocument biome, PropertyValue property, boolean hasSource) {
        int valueWidth = SettingRow.valueWidth(property.getDefinition(), 70, settingsWidth - (hasSource ? 2 * SettingRow.SOURCE_WIDTH : 0));
        return SettingRow.ofBiome(property, valueWidth, hasSource, () -> workspace.resolve(biome, property),
            source -> workspace.setSource(biome, property.getDefinition(), source), screen::edited);
    }

    private void chooseFilter() {
        List<TextList.Entry<String>> names = new ArrayList<>(List.of(new TextList.Entry<>("", EditorText.tr("all"))));
        names.addAll(ChoiceScreen.names(workspace.getGroups().stream().map(BiomeGroupData::getName).toList()));
        AskScreen.show(ChoiceScreen.one(EditorText.tr("groups.choose"), screen, names, filter == null ? "" : filter.getName(), name -> {
            filter = workspace.getGroups().stream().filter(group -> group.getName().equals(name)).findFirst().orElse(null);
            fillBiomes(false);
        }));
    }

    private void chooseBiome() {
        AskScreen.show(ChoiceScreen.one(EditorText.tr("biomes.choose"), screen, workspace.getBiomes().stream()
            .map(biome -> new TextList.Entry<>(biome, Component.literal(biome.name()))).toList(),
            document == null ? null : document.getBiome(), this::select));
    }

    private void newBiome() {
        askName("biomes.new", "", workspace::createBiome);
    }

    private void cloneBiome() {
        BiomeDocument source = document;
        askName("biomes.clone", source.getName() + "_copy", name -> workspace.cloneBiome(source, name));
    }

    private interface BiomeMaker {
        BiomeEntry make(String name) throws IOException;
    }

    private void askName(String title, String suggested, BiomeMaker maker) {
        AskScreen.show(new NameScreen(EditorText.tr(title), screen, suggested, name ->
            workspace.getBiomes().stream().anyMatch(biome -> biome.name().equalsIgnoreCase(name)) ? EditorText.tr("name.taken")
                : name.matches("[^\\\\/:*?\"<>|,()]*[^\\\\/:*?\"<>|,(). ]") ? null : EditorText.tr("name.characters"),
            name -> {
                try {
                    show(maker.make(name).name(), null);
                    screen.edited();
                } catch (IOException e) {
                    LOG.error("Could not make the biome {}", name, e);
                    AskScreen.show(AskScreen.notice(screen, EditorText.tr("create_failed", name), Component.literal(String.valueOf(e.getMessage()))));
                }
            }));
    }

    private void askDelete() {
        BiomeEntry biome = document.getBiome();
        List<String> groups = workspace.groupsOf(biome.name()).stream().map(BiomeGroupData::getName).toList();
        Component text = EditorText.tr("biomes.delete.text", workspace.getFolder().relativize(biome.path()).toString());
        if (!groups.isEmpty()) text = text.copy().append("\n").append(EditorText.tr("biomes.delete.groups", String.join(", ", groups)));
        AskScreen.show(AskScreen.confirm(screen, EditorText.tr("delete.title", biome.name()), text, EditorText.tr("delete"), () -> {
            AskScreen.show(screen);
            // The next biome in the list takes the place of the deleted one.
            List<BiomeEntry> shown = biomes.children().isEmpty() ? List.of() : workspace.getBiomes();
            int index = shown.indexOf(biome);
            try {
                workspace.deleteBiome(biome);
                List<BiomeEntry> left = workspace.getBiomes();
                select(left.isEmpty() ? null : left.get(Math.clamp(index, 0, left.size() - 1)));
                fillBiomes(true);
                screen.edited();
            } catch (IOException e) {
                LOG.error("Could not delete {}", biome.path(), e);
                AskScreen.show(AskScreen.notice(screen, EditorText.tr("delete_failed", biome.name()), Component.literal(String.valueOf(e.getMessage()))));
            }
        }));
    }

    void openPreview() {
        preview.openLarge();
    }

    void edited() {
        preview.edited();
    }

    /** @param isInFront the tab and its screen are what the player sees */
    void tick(boolean isInFront) {
        preview.tick(isInFront && showsPreview());
    }

    private boolean showsPreview() {
        return width >= WIDE && page != Page.OBJECTS && page != Page.RESOURCES;
    }

    /** The screen comes back from another one. */
    void returned() {
        preview.takeSettings();
    }

    @Override
    protected void opened() {
        if (filter != null && !workspace.getGroups().contains(filter)) filter = null;
        fillBiomes(true);
        if (document != null) select(document.getBiome(), true);
    }

    @Override
    protected void closed() {
        objects.close();
        preview.close();
    }

    @Override
    protected void arrange(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        hideAll();
        boolean isWide = width >= WIDE;
        int listWidth = EditorScreen.grow(width, LIST_WIDTH, 0.11, 230);
        int previewWidth = BiomePreviewColumn.width(width);
        int pageX = x;
        int top;
        if (isWide) {
            place(search, x, y, listWidth, 20);
            place(filterButton, x, y + 24, listWidth, 20);
            biomes.setVisible(true);
            biomes.updateSizeAndPosition(listWidth, height - 72, x, y + 48);
            int each = (listWidth - 2 * GAP) / 3;
            place(create, x, y + height - 20, each, 20);
            place(clone, x + each + GAP, y + height - 20, each, 20);
            place(delete, x + 2 * (each + GAP), y + height - 20, each, 20);
            pageX = x + listWidth + 2 * GAP;
            top = y + 20;
        } else {
            int small = 40;
            int rest = width - 3 * (small + GAP) - GAP;
            place(choose, x, y, rest * 3 / 5, 20);
            place(pageButton, x + rest * 3 / 5 + GAP, y, rest - rest * 3 / 5, 20);
            int buttonX = x + rest + 2 * GAP;
            for (Button button : List.of(create, clone, delete)) {
                place(button, buttonX, y, small, 20);
                buttonX += small + GAP;
            }
            top = y + 24;
        }
        int pageWidth = x + width - pageX;
        int pageHeight = y + height - top;
        if (document == null) {
            place(hint, pageX + 2, top + 4, pageWidth, 9);
            return;
        }
        if (isWide) {
            // The same places on every page, also where the preview does not stand beside them.
            int room = pageWidth - previewWidth - GAP - pageLinks.stream().mapToInt(TextButton::getWidth).sum();
            int space = Math.clamp(room / (pageLinks.size() - 1), 1, 10);
            int linkX = pageX;
            for (TextButton link : pageLinks) {
                place(link, linkX, y, link.getWidth(), 14);
                linkX += link.getWidth() + space;
            }
        }
        switch (page) {
            case OBJECTS -> objects.arrange(pageX, top, pageWidth, pageHeight, isWide ? previewWidth : 0);
            case RESOURCES -> resources.arrange(pageX, top, pageWidth, pageHeight);
            default -> {
                if (isWide) {
                    preview.arrange(x + width - previewWidth, y, previewWidth, height);
                    pageWidth -= previewWidth + 2 * GAP;
                }
                place(settingSearch, pageX, top, pageWidth, 20);
                settings.setVisible(true);
                settings.updateSizeAndPosition(pageWidth, pageHeight - 24, pageX, top + 24);
                if (settingsWidth != pageWidth) {
                    settingsWidth = pageWidth;
                    fillSettings(true);
                }
            }
        }
    }
}
