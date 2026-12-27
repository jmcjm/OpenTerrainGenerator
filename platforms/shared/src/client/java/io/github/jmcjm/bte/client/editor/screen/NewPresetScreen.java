package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.DimensionPresetOperations;
import io.github.jmcjm.bte.client.editor.data.DimensionPresetTemplates;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner;
import io.github.jmcjm.bte.client.editor.data.WorldPresetOperations;
import io.github.jmcjm.bte.client.editor.data.WorldPresetTemplates;
import io.github.jmcjm.bte.client.editor.data.WorldPresetYamlIO;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.registry.WorldPresetRegistrar;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** Makes a preset of either kind as a copy of another one. */
final class NewPresetScreen extends EditorScreen {

    private static final int WIDTH = 310;

    private final StartScreen start;
    private final List<DimensionPresetTemplates.Template> dimensionTemplates = DimensionPresetTemplates.listTemplates();
    private final List<WorldPresetTemplates.Template> worldTemplates = WorldPresetTemplates.listTemplates();
    private final List<String> worldNames = WorldPresetFileScanner.scan(BTE.getEngine().getBTERootFolder()).stream()
        .map(WorldPresetFileScanner.WorldPresetEntry::displayName).toList();

    private boolean isWorld;
    private DimensionPresetTemplates.@Nullable Template dimensionTemplate = dimensionTemplates.isEmpty() ? null : dimensionTemplates.getFirst();
    private WorldPresetTemplates.Template worldTemplate = worldTemplates.getFirst();
    /** Empty as long as it follows the name. */
    private String folder = "";
    private String registryName = "";
    private String author = "";
    private String description = "";
    private String modpack = "";

    private CycleButton<Boolean> type;
    private StringWidget nameLabel;
    private EditBox name;
    private Button template;
    private StringWidget place;
    private Button more;
    private StringWidget moreHint;
    private Button create;
    private Button cancel;

    NewPresetScreen(StartScreen start, boolean isWorld) {
        super(EditorText.tr("start.create"), start);
        this.start = start;
        this.isWorld = isWorld;
    }

    @Override
    protected void create() {
        addTitle();
        type = addRenderableWidget(CycleButton.booleanBuilder(EditorText.tr("new.world"), EditorText.tr("new.dimension"), isWorld)
            .create(EditorText.tr("new.type"), (button, value) -> {
                isWorld = value;
                update();
            }));
        nameLabel = addRenderableWidget(new StringWidget(EditorText.gray(EditorText.tr("name")), font));
        name = addRenderableWidget(EditorText.box(font, EditorText.tr("name"), "", text -> update()));
        name.setMaxLength(128);
        template = button(Component.empty(), this::chooseTemplate);
        place = addRenderableWidget(new StringWidget(Component.empty(), font));
        more = button(EditorText.tr("new.more"), () -> minecraft.gui.setScreen(new MoreScreen()));
        moreHint = addRenderableWidget(new StringWidget(Component.empty(), font));
        create = button(EditorText.tr("new.create"), this::createPreset);
        cancel = button(CommonComponents.GUI_CANCEL, this::onClose);
        update();
        setInitialFocus(name);
    }

    private String displayName() { return name.getValue().trim(); }

    private String folderName() {
        return folder.isBlank() ? DimensionPresetOperations.suggestFolderName(displayName()) : folder.trim();
    }

    /** What is written: the entry, or else the name, in the form that ids have. */
    private String registryName() {
        String normalized = WorldPresetRegistrar.normalizeId(registryName.isBlank() ? displayName() : registryName.trim());
        return normalized == null || normalized.isBlank() ? WorldPresetRegistrar.normalizeId(folderName()) : normalized;
    }

    private Path worldFile() {
        return WorldPresetOperations.resolveUniquePath(BTE.getEngine().getBTERootFolder(), displayName());
    }

    private @Nullable Component problem() {
        if (displayName().isEmpty()) return EditorText.tr("name.empty");
        if (isWorld) return worldNames.stream().anyMatch(displayName()::equalsIgnoreCase) ? EditorText.tr("name.taken") : null;
        if (dimensionTemplate == null) return EditorText.tr("new.no_template");
        List<DimensionPreset> presets = List.copyOf(BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets());
        if (presets.stream().anyMatch(preset -> displayName().equalsIgnoreCase(preset.getConfig().getPresetInfo().getDisplayName()))) return EditorText.tr("name.taken");
        if (!folderName().matches("[^\\\\/:*?\"<>|]*[^\\\\/:*?\"<>|. ]")) return EditorText.tr("new.folder_characters");
        if (Files.exists(BTE.getEngine().getBTERootFolder().resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(folderName()))) {
            return EditorText.tr("new.folder_taken", folderName());
        }
        return presets.stream().anyMatch(preset -> registryName().equalsIgnoreCase(preset.getRegistryName()))
            ? EditorText.tr("new.registry_taken", registryName()) : null;
    }

    private void update() {
        if (create == null) return;
        Component problem = problem();
        create.active = problem == null;
        template.setMessage(EditorText.tr("new.copy_of", isWorld ? label(worldTemplate) : dimensionTemplate == null ? Component.literal("-") : label(dimensionTemplate)));
        place.setMessage(problem != null ? displayName().isEmpty() ? EditorText.gray(problem) : problem.copy().withColor(EditorText.RED)
            : EditorText.gray(EditorText.tr("new.place", isWorld ? Constants.WORLD_PRESETS_FOLDER + "/" + worldFile().getFileName()
                : Constants.DIMENSION_PRESETS_FOLDER + "/" + folderName() + "/")));
        moreHint.setMessage(EditorText.gray(EditorText.tr(isWorld ? "new.more.world" : "new.more.dimension")));
        if (width > 0) repositionElements();
    }

    private static Component label(DimensionPresetTemplates.Template template) {
        DimensionPreset preset = WorldPresetScreen.preset(template.sourceDir().getFileName().toString());
        return Component.literal(preset == null ? template.label() : WorkspaceScreen.displayName(preset));
    }

    private static Component label(WorldPresetTemplates.Template template) {
        return template.sourcePath() == null ? EditorText.tr("new.empty_world") : Component.literal(template.label());
    }

    private void chooseTemplate() {
        if (isWorld) {
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("new.copy_of.title"), this,
                worldTemplates.stream().map(each -> new TextList.Entry<>(each, label(each))).toList(), worldTemplate, chosen -> {
                    worldTemplate = chosen;
                    update();
                }));
        } else {
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("new.copy_of.title"), this,
                dimensionTemplates.stream().map(each -> new TextList.Entry<>(each, label(each), Component.literal(each.sourceDir().getFileName().toString()))).toList(),
                dimensionTemplate, chosen -> {
                    dimensionTemplate = chosen;
                    update();
                }));
        }
    }

    private void createPreset() {
        if (isWorld) createWorld();
        else createDimension();
    }

    private void createDimension() {
        Path made = DimensionPresetOperations.newFromTemplate(BTE.getEngine().getBTERootFolder(), dimensionTemplate.sourceDir(),
            folderName(), displayName(), registryName(), author.trim(), description.trim());
        if (made != null) PresetReloader.reload();
        DimensionPreset preset = made == null ? null : WorldPresetScreen.preset(made.getFileName().toString());
        if (preset == null) {
            minecraft.gui.setScreen(AskScreen.notice(start, EditorText.tr("create_failed", displayName()), EditorText.tr("see_log")));
            return;
        }
        start.select(preset.getFolder(), false);
        minecraft.gui.setScreen(WorkspaceScreen.open(start, preset));
    }

    private void createWorld() {
        WorldPresetConfig world = WorldPresetTemplates.create(worldTemplate);
        world.Version = 1;
        world.DisplayName = displayName();
        world.Description = description.isBlank() ? null : description.trim();
        world.ModpackName = modpack.isBlank() ? null : modpack.trim();
        Path file = worldFile();
        if (!WorldPresetYamlIO.create(file, worldTemplate.sourcePath(), world)) {
            minecraft.gui.setScreen(AskScreen.notice(start, EditorText.tr("create_failed", displayName()), EditorText.tr("see_log")));
            return;
        }
        start.select(file, true);
        minecraft.gui.setScreen(new WorldPresetScreen(start, file, world));
    }

    @Override
    protected void arrange() {
        int w = Math.min(WIDTH, width - 2 * MARGIN);
        int x = (width - w) / 2;
        int y = contentTop() + Math.max(0, (contentBottom() - contentTop() - 136) / 2);
        type.setRectangle(w, 20, x, y);
        placeLabel(nameLabel, x, y + 25, w);
        name.setRectangle(w, 20, x, y + 35);
        template.setRectangle(w, 20, x, y + 60);
        placeLabel(place, x, y + 84, w);
        more.setRectangle(w, 20, x, y + 99);
        placeLabel(moreHint, x, y + 123, w);
        placeFooter(0, 150, List.of(create, cancel));
    }

    /** What is seldom needed. The entries stay when the kind of preset is changed. */
    private final class MoreScreen extends EditorScreen {

        private RowList rows;
        private Button done;

        MoreScreen() {
            super(EditorText.tr("new.more.title"), NewPresetScreen.this);
        }

        @Override
        protected void create() {
            addTitle();
            rows = addRenderableWidget(new RowList());
            done = button(CommonComponents.GUI_DONE, this::onClose);
            rows.setRows(isWorld ? List.of(
                    row("description", description, "", value -> description = value),
                    row("worlds.modpack", modpack, "", value -> modpack = value))
                : List.of(
                    row("fact.folder", folder, folderName(), value -> folder = value),
                    row("fact.registry_name", registryName, registryName(), value -> registryName = value),
                    row("fact.author", author, "", value -> author = value),
                    row("description", description, "", value -> description = value)), false);
        }

        private RowList.Row row(String key, String value, String automatic, Consumer<String> onEdit) {
            EditBox box = EditorText.box(font, EditorText.tr(key), value, onEdit);
            box.setHint(EditorText.gray(Component.literal(automatic)));
            return new RowList.Row(EditorText.tr(key)).labelWidth(100).addWide(box);
        }

        @Override
        protected void arrange() {
            int w = Math.min(WIDTH, width - 2 * MARGIN);
            rows.updateSizeAndPosition(w, contentBottom() - contentTop(), (width - w) / 2, contentTop());
            placeFooter(0, 150, List.of(done));
        }

        @Override
        public void onClose() {
            NewPresetScreen.this.update();
            super.onClose();
        }
    }
}
