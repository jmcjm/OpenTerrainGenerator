package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.data.BiomeLineParser;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Addition;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Kind;
import io.github.jmcjm.bte.client.editor.data.BiomeObjects.Target;
import io.github.jmcjm.bte.client.editor.data.ObjectFiles;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.ObjectTree;
import io.github.jmcjm.bte.client.editor.widget.ObjectView;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.presets.DimensionPreset;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;

/** Chooses an object, and by which kind of line, in which line and with which chance it comes into a biome. */
final class AddObjectScreen extends EditorScreen {

    private final DimensionPreset preset;
    private final BiomeDocument biome;
    private final BiomeLineParser parser;
    private final @Nullable String firstPath;
    private final BiConsumer<Addition, String> onAdd;

    private EditBox search;
    private ObjectTree tree;
    private ObjectView view;
    private CycleButton<Kind> kindButton;
    private Button targetButton;
    private CycleButton<Boolean> startButton;
    private StringWidget chanceLabel;
    private EditBox chance;
    private StringWidget triesLabel;
    private EditBox tries;
    private MultiLineTextWidget remark;
    private Button add;
    private Button done;

    private boolean hasObjects;
    private String objectName;
    private Kind kind = Kind.CUSTOM_OBJECT;
    private List<Target> targets = List.of();
    private Target target;
    private @Nullable Addition result;
    private @Nullable Component added;

    /**
     * @param path  an object that is already chosen, or null
     * @param onAdd gets the new lines and the name of the object
     */
    AddObjectScreen(Screen parent, DimensionPreset preset, BiomeDocument biome, BiomeLineParser parser, @Nullable String path, BiConsumer<Addition, String> onAdd) {
        super(EditorText.tr("objects.add.title", biome.getName()), parent);
        this.preset = preset;
        this.biome = biome;
        this.parser = parser;
        this.firstPath = path;
        this.onAdd = onAdd;
    }

    @Override
    protected void create() {
        addTitle();
        List<String> paths = ObjectFiles.scan(preset.getFolder(), BTE.getEngine().getBTERootFolder());
        hasObjects = !paths.isEmpty();
        tree = new ObjectTree(paths);
        search = addRenderableWidget(EditorText.searchBox(font, EditorText.tr("search"), tree::setSearch));
        addRenderableWidget(tree);
        tree.setOnFile(this::choose);
        view = addRenderableWidget(new ObjectView(hasObjects));
        kindButton = addRenderableWidget(CycleButton.builder((Kind each) -> Component.literal(each.function), kind).withValues(Kind.values())
            .create(EditorText.tr("objects.place_as"), (button, value) -> choose(value)));
        targetButton = button(Component.empty(), this::chooseTarget);
        startButton = addRenderableWidget(CycleButton.booleanBuilder(EditorText.tr("objects.start.yes"), EditorText.tr("objects.start.no"), true)
            .displayOnlyValue().create(EditorText.tr("objects.chance"), (button, value) -> chance.setValue(value ? "100" : "0")));
        chanceLabel = addRenderableWidget(new StringWidget(EditorText.gray(EditorText.tr("objects.chance_percent")), font));
        chance = addRenderableWidget(EditorText.box(font, EditorText.tr("objects.chance_percent"), "100", text -> update()));
        triesLabel = addRenderableWidget(new StringWidget(EditorText.gray(EditorText.tr("objects.tries")), font));
        tries = addRenderableWidget(EditorText.box(font, EditorText.tr("objects.tries"), "1", text -> update()));
        remark = addRenderableWidget(new MultiLineTextWidget(Component.empty(), font));
        add = button(EditorText.tr("add"), this::add);
        done = button(CommonComponents.GUI_DONE, this::onClose);
        choose(kind);
        if (firstPath != null) {
            tree.show(firstPath);
            choose(firstPath);
        }
    }

    private void choose(String path) {
        objectName = ObjectTree.objectName(path);
        added = null;
        view.viewport().show(objectName, preset.getFolderName());
        boolean isBo4 = view.viewport().getObject() instanceof BO4;
        if (isBo4 != (kind == Kind.CUSTOM_STRUCTURE)) choose(isBo4 ? Kind.CUSTOM_STRUCTURE : Kind.CUSTOM_OBJECT);
        else update();
    }

    private void choose(Kind chosen) {
        kind = chosen;
        kindButton.setValue(chosen);
        targets = BiomeObjects.targets(biome.getResources(), kind, parser);
        setTarget(targets.getFirst());
        boolean isSwitch = BiomeObjects.isStartSwitch(kind, parser);
        startButton.setValue(true);
        chance.setValue(kind == Kind.CUSTOM_STRUCTURE && !isSwitch ? "1" : "100");
        if (width > 0) repositionElements();
    }

    private void setTarget(Target chosen) {
        target = chosen;
        targetButton.setMessage(EditorText.tr("objects.target", chosen.title()));
        targetButton.active = targets.size() > 1;
        update();
        if (width > 0) repositionElements();
    }

    private void chooseTarget() {
        List<TextList.Entry<Target>> entries = targets.stream().map(each -> new TextList.Entry<>(each, Component.literal(each.title()))).toList();
        minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("objects.target.title"), this, entries, target, this::setTarget));
    }

    private void update() {
        if (add == null || target == null) return;
        CustomObject object = view.viewport().getObject();
        result = object == null ? null : BiomeObjects.add(biome.getResources(), kind, target, objectName, chance.getValue(), tries.getValue(), parser);
        String problem = object == null ? null : BiomeObjects.misfit(kind, object, parser.structureType());
        if (problem == null && result != null) problem = result.error();
        add.active = object != null && problem == null;
        remark.setMessage(added != null ? added
            : problem != null ? Component.literal(problem).withColor(EditorText.RED)
            : object == null ? EditorText.gray(EditorText.tr(hasObjects ? "objects.select" : "objects.put_files"))
            : EditorText.gray(EditorText.tr(kind.hasChance() ? "objects.result" : "objects.result.own_chance", result.changed().getLine())));
    }

    /** The screen stays open, so that several objects can be added. */
    private void add() {
        onAdd.accept(result, objectName);
        added = EditorText.tr("objects.added", objectName);
        choose(kind);
        added = null;
    }

    @Override
    protected void arrange() {
        int top = contentTop();
        int bottom = contentBottom();
        int left = width < 600 ? width * 2 / 5 : grow(width - 2 * MARGIN, 200, 0.1, 260);
        search.setRectangle(left, 20, MARGIN, top);
        tree.updateSizeAndPosition(left, bottom - top - ROW, MARGIN, top + ROW);

        int x = MARGIN + left + 2 * GAP;
        int w = width - MARGIN - x;
        boolean isSwitch = BiomeObjects.isStartSwitch(kind, parser);
        boolean hasChance = kind.hasChance() && !isSwitch;
        boolean hasTries = kind == Kind.TREE && target.entry() == null;
        int rows = kind.hasChance() ? 2 : 1;
        int controls = bottom - 29 - rows * ROW;
        view.setRectangle(w, controls - GAP - top, x, top);
        int half = (w - GAP) / 2;
        kindButton.setRectangle(half, 20, x, controls);
        targetButton.setRectangle(w - half - GAP, 20, x + half + GAP, controls);

        startButton.setVisible(isSwitch);
        startButton.setRectangle(w, 20, x, controls + ROW);
        chanceLabel.setVisible(hasChance);
        chance.setVisible(hasChance);
        triesLabel.setVisible(hasTries);
        tries.setVisible(hasTries);
        int labelWidth = Math.min(font.width(chanceLabel.getMessage()), half - 40);
        placeLabel(chanceLabel, x, controls + ROW + 6, labelWidth);
        chance.setRectangle(half - labelWidth - GAP, 20, x + labelWidth + GAP, controls + ROW);
        int triesX = x + half + GAP;
        int triesWidth = Math.min(font.width(triesLabel.getMessage()), half - 40);
        placeLabel(triesLabel, triesX, controls + ROW + 6, triesWidth);
        tries.setRectangle(x + w - triesX - triesWidth - GAP, 20, triesX + triesWidth + GAP, controls + ROW);

        remark.setMaxWidth(w).setMaxRows(3).setPosition(x, bottom - 27);
        placeFooter(0, 150, List.of(add, done));
    }

    @Override
    public void onClose() {
        view.viewport().release();
        super.onClose();
    }
}
