package com.pg85.otg.client.editor.widget;

import com.pg85.otg.OTG;
import com.pg85.otg.client.editor.data.BiomeFileScanner;
import com.pg85.otg.client.editor.data.BiomeLineParser;
import com.pg85.otg.client.editor.data.BiomeObjects;
import com.pg85.otg.client.editor.data.BiomeObjects.Kind;
import com.pg85.otg.client.editor.data.BiomeObjects.Line;
import com.pg85.otg.client.editor.data.ResourceEntry;
import com.pg85.otg.client.editor.screen.AddObjectScreen;
import com.pg85.otg.client.editor.screen.BOBrowserScreen;
import com.pg85.otg.client.editor.widget.RowListWidget.Row;
import com.pg85.otg.customobject.CustomObject;
import com.pg85.otg.customobject.CustomObjectCollection.ObjectLocation;
import com.pg85.otg.customobject.bo2.BO2;
import com.pg85.otg.customobject.bo3.BO3;
import com.pg85.otg.customobject.resource.IObjectNamingResource.NamedObject;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The custom objects of one biome beside the 3D view of the selected one. Every change goes to the owner of the
 * entries at once; nothing is written here.
 */
public class BiomeObjectsPanel {

    private static final int TEXT = 0xFFAAAAAA;
    private static final int WARNING = 0xFFCC8844;
    private static final int ERROR = 0xFFFF5555;

    /** One object in one line; object is null for a line OTG cannot read or that names nothing. */
    private record Item(Line line, NamedObject object) {}

    private final Font font = Minecraft.getInstance().font;
    private final DimensionPreset preset;
    private final String biomeName;
    private final BiomeLineParser parser;
    private final Consumer<List<ResourceEntry>> onChange;

    private List<ResourceEntry> entries;
    private List<Line> lines;
    private final Deque<List<ResourceEntry>> undo = new ArrayDeque<>();
    private final Map<String, ObjectLocation> locations = new HashMap<>();

    private final RowListWidget<Item> list = new RowListWidget<>(14);
    private final ObjectViewport viewport = new ObjectViewport("Select an object");
    private Item selected;
    private String filter = "";
    private Button removeButton;
    private Button undoButton;
    private int x, y, width, listW, detailX, detailY;

    public BiomeObjectsPanel(DimensionPreset preset, BiomeFileScanner.BiomeEntry biome,
                              List<ResourceEntry> entries, Consumer<List<ResourceEntry>> onChange) {
        this.preset = preset;
        this.biomeName = biome.name();
        this.parser = new BiomeLineParser(biome.name(), biome.path(), preset.getConfig());
        this.entries = entries;
        this.onChange = onChange;
        this.lines = BiomeObjects.read(entries, parser);
    }

    /** Places the panel. Call it from every init() of the screen; list position, search text and selection stay. */
    public void init(Consumer<AbstractWidget> addWidget, int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        listW = Math.max(172, width / 3);

        EditBox search = new EditBox(font, x + 1, y + 12, listW - 2, 16, Component.literal("Search"));
        search.setHint(Component.literal("Search objects..."));
        search.setValue(filter);
        search.setResponder(text -> {
            filter = text;
            updateRows();
        });
        addWidget.accept(search);
        list.setBounds(x, y + 31, listW, height - 31);
        list.setOnSelect(this::select);

        Button addButton = Button.builder(Component.literal("Add..."), btn -> openBrowser()).size(60, 20)
            .tooltip(Tooltip.create(Component.literal("Choose from all objects of the preset."))).build();
        removeButton = Button.builder(Component.literal("Remove"), btn -> removeSelected()).size(60, 20).build();
        undoButton = Button.builder(Component.literal("Undo"), btn -> undo()).size(50, 20).build();
        List<Button> bar = List.of(addButton, removeButton, undoButton);
        detailX = x + listW + 4;
        int rows = ButtonRows.place(bar, detailX, y + height - 20, x + width);
        bar.forEach(addWidget);

        detailY = y + height - 57 - (rows - 1) * ButtonRows.ROW_STEP;
        viewport.setBounds(detailX, y, x + width - detailX, detailY - 4 - y);
        updateRows();
    }

    private void openBrowser() {
        Minecraft minecraft = Minecraft.getInstance();
        BOBrowserScreen[] browser = new BOBrowserScreen[1];
        browser[0] = BOBrowserScreen.forBiome(preset, minecraft.gui.screen(), biomeName, (name, object) ->
            minecraft.gui.setScreen(new AddObjectScreen(browser[0], biomeName, name, object, entries, parser, addition -> {
                filter = "";
                change(addition.entries());
                selectAdded(addition.changed(), name);
                browser[0].setStatus("Added " + name + ". Save writes it.");
            })));
        minecraft.gui.setScreen(browser[0]);
    }

    private void change(List<ResourceEntry> updated) {
        undo.push(entries);
        apply(updated);
    }

    private void undo() {
        if (undo.isEmpty()) return;
        apply(undo.pop());
        select(null);
    }

    private void apply(List<ResourceEntry> updated) {
        entries = updated;
        lines = BiomeObjects.read(entries, parser);
        onChange.accept(entries);
        updateRows();
    }

    private void selectAdded(ResourceEntry entry, String name) {
        items().stream().filter(item -> item.line().entry() == entry && item.object() != null && item.object().name().equals(name))
            .findFirst().ifPresent(this::select);
        list.revealSelected();
    }

    private void removeSelected() {
        if (selected == null || selected.object() == null) return;
        int index = items().indexOf(selected);
        change(BiomeObjects.remove(entries, selected.line(), selected.object()));
        // The next object takes the place of the removed one, so that several can go one after the other.
        List<Item> left = items();
        select(left.isEmpty() ? null : left.get(Math.min(index, left.size() - 1)));
    }

    private void select(Item item) {
        selected = item;
        list.setSelected(item);
        updateButtons();
        if (item == null) {
            viewport.clear();
        } else if (item.object() == null) {
            viewport.showMessage(item.line().error() != null ? "OTG cannot read this line" : "This line names no object");
        } else {
            switch (locate(item.object().name()).origin()) {
                case MINECRAFT_TREE -> viewport.showMessage("A tree of Minecraft, no preview");
                case IGNORED_NAME -> viewport.showMessage("OTG ignores this name");
                case MISSING -> viewport.showMessage("No file with this name");
                default -> viewport.show(item.object().name(), preset.getFolderName());
            }
        }
    }

    private void updateButtons() {
        if (removeButton == null) return;
        removeButton.active = selected != null && selected.object() != null;
        undoButton.active = !undo.isEmpty();
    }

    private ObjectLocation locate(String name) {
        return locations.computeIfAbsent(name, key -> OTG.getEngine().getCustomObjectManager().getGlobalObjects()
            .locate(key, preset.getFolderName(), OTG.getEngine().getOTGRootFolder()));
    }

    /** The objects of the lines that match the search, in the order of the file. */
    private List<Item> items() {
        String wanted = filter.toLowerCase(Locale.ROOT);
        List<Item> items = new ArrayList<>();
        for (Line line : lines) {
            if (line.objects().isEmpty() && line.entry().getLine().toLowerCase(Locale.ROOT).contains(wanted)) {
                items.add(new Item(line, null));
            }
            for (NamedObject object : line.objects()) {
                if (object.name().toLowerCase(Locale.ROOT).contains(wanted)) items.add(new Item(line, object));
            }
        }
        return items;
    }

    private void updateRows() {
        List<Row<Item>> rows = new ArrayList<>();
        Line header = null;
        for (Item item : items()) {
            Line line = item.line();
            if (line != header) {
                header = line;
                String note = line.error() != null ? "error" : line.unused() != null ? "not used" : "";
                int color = line.error() != null ? ERROR : line.unused() != null ? WARNING : 0xFFCCAA33;
                rows.add(new Row<>(line.title(), note, color, null));
            }
            rows.add(row(item));
        }
        list.setRows(rows);
        // Remove must not work on an object the search hides
        if (selected != null && !items().contains(selected)) select(null);
        updateButtons();
    }

    private Row<Item> row(Item item) {
        NamedObject object = item.object();
        if (object == null) {
            return new Row<>(item.line().entry().getLine(), "", item.line().error() != null ? ERROR : TEXT, item);
        }
        String chance = object.chance() == null ? ""
            : BiomeObjects.isStartSwitch(item.line().kind(), parser) ? (BiomeObjects.startsHere(object) ? "" : "branches only")
            : percent(object.chance());
        return switch (locate(object.name()).origin()) {
            case PRESET -> new Row<>(object.name(), chance, item.line().unused() != null ? 0xFF777777 : TEXT, item);
            case GLOBAL -> new Row<>(object.name(), "global " + chance, TEXT, item);
            case MINECRAFT_TREE -> new Row<>(object.name(), "Minecraft " + chance, 0xFF66AA66, item);
            case IGNORED_NAME -> new Row<>(object.name(), "ignored", WARNING, item);
            case MISSING -> new Row<>(object.name(), "no file " + chance, ERROR, item);
        };
    }

    private static String percent(double chance) {
        return BigDecimal.valueOf(chance).stripTrailingZeros().toPlainString() + "%";
    }

    private String chanceText(Item item) {
        NamedObject object = item.object();
        if (object == null) return "";
        CustomObject loaded = viewport.getObject();
        return switch (item.line().kind()) {
            case TREE -> item.line().title() + " per chunk, chance " + percent(object.chance());
            case SAPLING -> item.line().title() + ", chance " + percent(object.chance());
            case CUSTOM_STRUCTURE -> !BiomeObjects.isStartSwitch(Kind.CUSTOM_STRUCTURE, parser)
                ? "CustomStructure, chance " + percent(object.chance()) + " per chunk"
                : BiomeObjects.startsHere(object) ? "Can start here, how often: Frequency in the BO4"
                : "Only its branches may enter this biome";
            case CUSTOM_OBJECT -> {
                if (loaded instanceof BO3 bo3) {
                    int tries = bo3.getConfig().getFrequency();
                    yield "CustomObject, " + tries + (tries == 1 ? " try" : " tries") + " per chunk, chance "
                        + percent(bo3.getConfig().getRarity()) + " (set in the object)";
                }
                yield loaded instanceof BO2 bo2 ? "CustomObject, chance " + bo2.getRarity() + "% (set in the object)" : "CustomObject";
            }
        };
    }

    private String problem(Item item) {
        Line line = item.line();
        if (line.error() != null) return line.error();
        if (line.unused() != null) return line.unused();
        if (item.object() == null) return null;
        return switch (locate(item.object().name()).origin()) {
            case MISSING -> "Neither the preset nor GlobalObjects has this object";
            case IGNORED_NAME -> "A name from old OTG versions, places nothing";
            default -> viewport.getObject() == null ? null
                : BiomeObjects.misfit(line.kind(), viewport.getObject(), parser.structureType());
        };
    }

    public void render(GuiGraphicsExtractor graphics) {
        String unsaved = undo.isEmpty() ? "" : "\u25CF Unsaved";
        graphics.text(font, unsaved, x + listW - 2 - font.width(unsaved), y, 0xFFAA8844);
        int count = lines.stream().mapToInt(line -> line.objects().size()).sum();
        String summary = count + (count == 1 ? " object in " : " objects in ") + lines.size() + (lines.size() == 1 ? " line" : " lines");
        graphics.text(font, EditorText.clip(font, summary, listW - 10 - font.width(unsaved)), x + 2, y, 0xFF888888);

        list.render(graphics);
        viewport.render(graphics);
        if (selected != null) renderDetails(graphics);
    }

    private void renderDetails(GuiGraphicsExtractor graphics) {
        int w = x + width - detailX;
        String problem = problem(selected);
        String first = viewport.getObject() != null ? viewport.getDescription()
            : selected.object() != null ? selected.object().name() : selected.line().title();
        String second = problem != null ? problem : chanceText(selected);
        String third = selected.line().entry().getLine();
        graphics.text(font, EditorText.clip(font, first, w), detailX, detailY, 0xFFCCCCCC);
        graphics.text(font, EditorText.clip(font, second, w), detailX, detailY + 11, problem != null ? WARNING : TEXT);
        graphics.text(font, EditorText.clip(font, third, w), detailX, detailY + 22, 0xFF777777);

        int mouseX = graphics.mouseX(), mouseY = graphics.mouseY();
        if (mouseX >= detailX && mouseX < detailX + w && mouseY >= detailY && mouseY < detailY + 33) {
            String full = mouseY >= detailY + 22 ? third : mouseY >= detailY + 11 ? second : first;
            graphics.setTooltipForNextFrame(font, font.split(Component.literal(full), 300), mouseX, mouseY);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY) {
        return list.mouseClicked(mouseX, mouseY);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return viewport.mouseScrolled(mouseX, mouseY, delta) || list.mouseScrolled(mouseX, mouseY, delta);
    }

    public boolean mouseDragged(double mouseX, double mouseY, double dragX, double dragY) {
        return list.mouseDragged(mouseX, mouseY) || viewport.mouseDragged(mouseX, mouseY, dragX, dragY);
    }

    public boolean mouseReleased() {
        return list.mouseReleased();
    }

    /** Frees the 3D view. Call it when the screen closes. */
    public void release() {
        viewport.release();
    }
}
