package com.pg85.otg.client.editor.screen;

import com.mojang.blaze3d.Blaze3D;
import com.pg85.otg.OTG;
import com.pg85.otg.OTGEngine;
import com.pg85.otg.client.editor.data.PresetVersions;
import com.pg85.otg.client.editor.data.WorldPresetFileScanner;
import com.pg85.otg.client.editor.widget.CheckListWidget;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.presets.PresetPacker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Packs DimensionPresets and WorldPresets into a jar: choose them, enter the details, and see where the jar is. */
public class PackPresetsScreen extends Screen {

    private static final Logger LOG = LoggerFactory.getLogger(PackPresetsScreen.class);
    private static final int BUTTON_WIDTH = 90;

    private enum Step { CHOOSE, DETAILS, WORKING, QUESTION, DONE }

    /** @param source the jar it was unpacked from, or null */
    private record Entry(Path path, String label, String source, Set<String> needs) {}

    private record Answer(String key, Runnable action) {}

    private final Screen parent;
    private final List<Entry> dimensionPresets = new ArrayList<>();
    private final List<Entry> worldPresets = new ArrayList<>();
    private final Set<Entry> chosen = new LinkedHashSet<>();

    private Step step = Step.CHOOSE;
    private CheckListWidget<Entry> list;
    private int listScroll;
    private Entry showFirst;
    private Component error;

    private List<PresetPacker.Preset> presets = List.of();
    private Set<Entry> describedEntries = Set.of();
    private String name = "";
    private String version = "";
    private String id = "";
    private String author = "";
    private Path logo;
    private final Map<String, Path> languages = new LinkedHashMap<>();
    private Button packButton;
    private EditBox idBox;

    private Component question;
    private List<Answer> answers = List.of();
    private Step backFromQuestion;
    private Path jar;

    /** @param preselected a preset folder or WorldPreset file, or null */
    public PackPresetsScreen(Screen parent, Path preselected) {
        super(Component.translatable("otg.pack.title"));
        this.parent = parent;
        findPresets();
        Stream.concat(dimensionPresets.stream(), worldPresets.stream())
            .filter(entry -> entry.path().equals(preselected)).findFirst().ifPresent(entry -> {
                toggle(entry);
                showFirst = entry;
            });
    }

    /** The presets of OTG are not in the list: a jar cannot replace them, OTG always uses its own. */
    private void findPresets() {
        OTGEngine engine = OTG.getEngine();
        Map<String, String> sources = engine.getPresetSources();
        for (DimensionPreset preset : engine.getDimensionPresetLoader().getAllDimensionPresets()) {
            if (!PresetPacker.belongsToOTG(preset.getFolder())) {
                String displayName = preset.getConfig().getPresetInfo().getDisplayName();
                dimensionPresets.add(new Entry(preset.getFolder(), displayName == null || displayName.isBlank() ? preset.getFolderName() : displayName,
                    sources.get(Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.getFolderName()), Set.of()));
            }
        }
        dimensionPresets.sort(Comparator.comparing(Entry::label, String.CASE_INSENSITIVE_ORDER));
        for (var world : WorldPresetFileScanner.scan(engine.getOTGRootFolder())) {
            if (!PresetPacker.belongsToOTG(world.path())) {
                worldPresets.add(new Entry(world.path(), world.displayName(),
                    sources.get(Constants.WORLD_PRESETS_FOLDER + "/" + world.path().getFileName()), needs(world.config())));
            }
        }
    }

    private static Set<String> needs(WorldPresetConfig world) {
        if (world == null) return Set.of();
        Stream<WorldPresetConfig.OTGDimension> custom = world.Dimensions == null ? Stream.empty() : world.Dimensions.stream();
        return Stream.concat(Stream.of(world.Overworld, world.Nether, world.End), custom)
            .filter(dimension -> dimension != null && dimension.hasPreset())
            .map(dimension -> dimension.PresetFolderName).collect(Collectors.toSet());
    }

    /** A WorldPreset brings its DimensionPresets along; they can be left out again. */
    private void toggle(Entry entry) {
        error = null;
        if (!chosen.remove(entry)) {
            chosen.add(entry);
            dimensionPresets.stream().filter(preset -> entry.needs().contains(preset.path().getFileName().toString())).forEach(chosen::add);
        }
    }

    private void show(Step next) {
        step = next;
        rebuildWidgets();
    }

    @Override
    protected void init() {
        list = null;
        packButton = null;
        idBox = null;
        switch (step) {
            case CHOOSE -> initChoose();
            case DETAILS -> initDetails();
            case WORKING -> { }
            case QUESTION -> {
                int x = width / 2 - ((answers.size() + 1) * (BUTTON_WIDTH + 6) - 6) / 2;
                for (Answer answer : answers) {
                    addButton(answer.key(), x, answer.action());
                    x += BUTTON_WIDTH + 6;
                }
                addButton("gui.back", x, this::onClose);
            }
            case DONE -> {
                addButton("otg.pack.open_folder", 10, () -> Blaze3D.openPath(jar.getParent()));
                addButton("gui.done", width - 10 - BUTTON_WIDTH, this::onClose);
            }
        }
    }

    private Button addButton(String key, int x, Runnable action) {
        return addRenderableWidget(Button.builder(Component.translatable(key), button -> action.run())
            .bounds(x, height - 28, BUTTON_WIDTH, 20).build());
    }

    private void initChoose() {
        addButton("gui.back", 10, this::onClose);
        if (dimensionPresets.isEmpty() && worldPresets.isEmpty()) return;

        List<CheckListWidget.Row<Entry>> rows = new ArrayList<>();
        addRows(rows, "otg.pack.world_presets", worldPresets);
        addRows(rows, "otg.pack.dimension_presets", dimensionPresets);
        Button next = Button.builder(Component.translatable("otg.pack.next"), button -> readChosen())
            .bounds(width - 10 - BUTTON_WIDTH, height - 28, BUTTON_WIDTH, 20).build();
        next.active = !chosen.isEmpty();
        list = addWidget(new CheckListWidget<>(10, 34, width - 20, height - 34 - 52, rows, chosen::contains, entry -> {
            toggle(entry);
            next.active = !chosen.isEmpty();
        }));
        if (showFirst == null) {
            list.setScroll(listScroll);
        } else {
            list.moveTo(showFirst);
            showFirst = null;
        }
        addRenderableWidget(next);
    }

    private static void addRows(List<CheckListWidget.Row<Entry>> rows, String heading, List<Entry> entries) {
        if (entries.isEmpty()) return;
        rows.add(new CheckListWidget.Row<>(null, Component.translatable(heading).getString(), "", null));
        for (Entry entry : entries) {
            String fileName = entry.path().getFileName().toString();
            String remark = fileName.equals(entry.label()) ? "" : fileName;
            Component tooltip = null;
            if (entry.source() != null) {
                remark = Component.translatable("otg.pack.from_jar", entry.source()).getString();
                tooltip = Component.literal(entry.label() + "\n").append(Component.translatable("otg.pack.from_jar.tooltip", entry.source()));
            }
            rows.add(new CheckListWidget.Row<>(entry, entry.label(), remark, tooltip));
        }
    }

    private void readChosen() {
        if (list != null) listScroll = list.getScroll();
        List<Path> paths = Stream.concat(dimensionPresets.stream(), worldPresets.stream()).filter(chosen::contains).map(Entry::path).toList();
        work(Step.CHOOSE, () -> {
            List<PresetPacker.Preset> read = new ArrayList<>();
            for (Path path : paths) read.add(PresetPacker.read(path));
            return read;
        }, read -> {
            presets = read;
            List<PresetPacker.Preset> withoutVersion = read.stream().filter(preset -> preset.version() == null).toList();
            if (withoutVersion.isEmpty()) {
                fillDetails();
                show(Step.DETAILS);
            } else {
                ask(Step.CHOOSE, Component.translatable("otg.pack.no_version", fileNames(withoutVersion)),
                    new Answer("otg.pack.write_version", () -> work(Step.CHOOSE, () -> {
                        PresetVersions.write(withoutVersion.stream().map(preset -> new PresetPacker.Outdated(preset, 1, 0)).toList());
                        return null;
                    }, written -> readChosen())));
            }
        });
    }

    private static String fileNames(List<PresetPacker.Preset> presets) {
        return presets.stream().map(PresetPacker.Preset::fileName).collect(Collectors.joining(", "));
    }

    private void fillDetails() {
        // Going back without choosing something else keeps what was entered.
        if (chosen.equals(describedEntries)) return;
        describedEntries = Set.copyOf(chosen);
        name = version = id = author = "";
        try {
            // Without a name there is nothing to take the details from: the jar has several presets.
            PresetPacker.Metadata metadata = PresetPacker.describe(presets, details());
            name = metadata.name();
            version = metadata.version();
            id = metadata.id();
            author = metadata.author();
        } catch (PresetPacker.PackException e) {
            version = "1.0";
            author = presets.stream().map(PresetPacker.Preset::author).filter(text -> !text.isEmpty()).distinct().collect(Collectors.joining(", "));
        }
    }

    private PresetPacker.Details details() {
        return new PresetPacker.Details(name, version, id, author, logo, List.copyOf(languages.values()));
    }

    private void initDetails() {
        addButton("gui.back", 10, this::onClose);
        if (logo != null || !languages.isEmpty()) {
            addButton("otg.pack.remove_files", width / 2 - BUTTON_WIDTH / 2, () -> {
                logo = null;
                languages.clear();
                rebuildWidgets();
            });
        }
        packButton = addButton("otg.pack.pack", width - 10 - BUTTON_WIDTH, () -> pack(false, false));

        EditBox nameBox = addField(0, "otg.pack.name", name, value -> name = value);
        addField(1, "otg.pack.version", version, value -> version = value);
        idBox = addField(2, "otg.pack.id", id, value -> id = value);
        addField(3, "otg.pack.author", author, value -> author = value);
        if (name.isEmpty()) setInitialFocus(nameBox);
        checkDetails();
    }

    private EditBox addField(int row, String key, String value, Consumer<String> onChange) {
        int x = labelWidth() + 16;
        EditBox box = new EditBox(font, x, 24 + row * 22, width - x - 10, 18, Component.translatable(key));
        box.setMaxLength(256);
        box.setValue(value);
        box.moveCursorToStart(false);
        box.setResponder(text -> {
            onChange.accept(text);
            checkDetails();
        });
        return addRenderableWidget(box);
    }

    private int labelWidth() {
        return Stream.of("name", "version", "id", "author").mapToInt(key -> font.width(Component.translatable("otg.pack." + key))).max().orElse(0);
    }

    private void checkDetails() {
        String idFromName = "";
        try {
            idFromName = PresetPacker.describe(presets, details()).id();
            error = null;
        } catch (PresetPacker.PackException e) {
            error = message(e);
        }
        if (idBox != null) idBox.setHint(Component.literal(EditorText.clip(font, idFromName, idBox.getInnerWidth())));
        if (packButton != null) packButton.active = error == null;
    }

    private record Findings(Path target, PresetPacker.Comparison comparison, boolean exists) {}

    private void pack(boolean isCompared, boolean replace) {
        Path folder = OTG.getEngine().getOTGRootFolder().resolve(Constants.PRESET_JARS_FOLDER).toAbsolutePath().normalize();
        List<PresetPacker.Preset> packed = presets;
        PresetPacker.Details details = details();
        work(Step.DETAILS, () -> {
            PresetPacker.Metadata metadata = PresetPacker.describe(packed, details);
            Path target = folder.resolve(metadata.fileName());
            PresetPacker.Comparison comparison = isCompared ? new PresetPacker.Comparison(List.of(), List.of())
                : PresetPacker.compareWithLastJar(packed, metadata, folder);
            boolean exists = !replace && Files.exists(target);
            if (comparison.outdated().isEmpty() && comparison.unreadableJars().isEmpty() && !exists) PresetPacker.pack(packed, details, target);
            return new Findings(target, comparison, exists);
        }, findings -> {
            List<PresetPacker.Outdated> outdated = findings.comparison().outdated();
            if (!outdated.isEmpty()) {
                ask(Step.DETAILS, Component.translatable("otg.pack.changed", fileNames(outdated.stream().map(PresetPacker.Outdated::preset).toList())),
                    new Answer("otg.pack.raise_version", () -> raiseVersions(outdated)),
                    new Answer("otg.pack.pack_anyway", () -> pack(true, false)));
            } else if (!findings.comparison().unreadableJars().isEmpty()) {
                ask(Step.DETAILS, Component.translatable("otg.pack.unreadable_jar", String.join(", ", findings.comparison().unreadableJars())),
                    new Answer("otg.pack.pack_anyway", () -> pack(true, false)));
            } else if (findings.exists()) {
                ask(Step.DETAILS, Component.translatable("otg.pack.exists", findings.target().getFileName().toString()),
                    new Answer("otg.pack.replace", () -> pack(true, true)));
            } else {
                jar = findings.target();
                LOG.info("Packed {}", jar);
                show(Step.DONE);
            }
        });
    }

    private void raiseVersions(List<PresetPacker.Outdated> outdated) {
        List<Path> paths = presets.stream().map(preset -> preset.isWorldPreset() ? preset.config() : preset.config().getParent()).toList();
        work(Step.DETAILS, () -> {
            PresetVersions.write(outdated);
            List<PresetPacker.Preset> read = new ArrayList<>();
            for (Path path : paths) read.add(PresetPacker.read(path));
            return read;
        }, read -> {
            presets = read;
            version = raisedJarVersion(version.strip(), outdated);
            pack(false, false);
        });
    }

    /** The jar gets a new version too: that of the preset if it had the same one, or else 1.2 becomes 1.3. */
    private static String raisedJarVersion(String version, List<PresetPacker.Outdated> outdated) {
        if (version.isEmpty()) return version; // the jar takes it from the preset
        for (var preset : outdated) {
            if (preset.preset().versionText().equals(version)) return preset.major() + "." + preset.minor();
        }
        int last = version.lastIndexOf('.') + 1;
        return version.substring(0, last) + (Long.parseLong(version.substring(last)) + 1);
    }

    /** Runs the task off the render thread. Whatever goes wrong, the given step comes back and shows it. */
    private <T> void work(Step onError, Callable<T> task, Consumer<T> then) {
        error = null;
        show(Step.WORKING);
        Util.ioPool().execute(() -> {
            Runnable next;
            try {
                T result = task.call();
                next = () -> then.accept(result);
            } catch (Throwable e) {
                next = () -> fail(onError, e);
            }
            Runnable shown = next;
            minecraft.execute(() -> {
                try {
                    shown.run();
                } catch (Throwable e) {
                    fail(onError, e);
                }
            });
        });
    }

    private void fail(Step step, Throwable e) {
        Component text = message(e);
        show(step);
        // After show(), because the details check themselves again there.
        error = text;
    }

    /** @param back the step to go back to, also with Escape */
    private void ask(Step back, Component text, Answer... possible) {
        question = text;
        answers = List.of(possible);
        backFromQuestion = back;
        show(Step.QUESTION);
    }

    private static Component message(Throwable e) {
        if (e instanceof PresetPacker.PackException problem) {
            return Component.translatable("otg.pack.error." + problem.key, Stream.of(problem.args).map(String::valueOf).toArray());
        }
        LOG.error("Could not pack the presets", e);
        return e instanceof IOException && e.getMessage() != null ? Component.translatable("otg.pack.error.disk", e.getMessage())
            : Component.translatable("otg.pack.error.other", e.toString());
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (step != Step.DETAILS) return;
        Component problem = null;
        for (Path file : files) {
            String fileName = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (fileName.endsWith(".png")) {
                logo = file;
            } else if (fileName.endsWith(".json")) {
                try {
                    PresetPacker.checkLanguageFile(file);
                    languages.put(fileName, file);
                } catch (PresetPacker.PackException | IOException e) {
                    problem = message(e);
                }
            } else {
                problem = Component.translatable("otg.pack.error.dropped_file", fileName);
            }
        }
        rebuildWidgets();
        if (problem != null) error = problem;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        switch (step) {
            case CHOOSE -> renderChoose(graphics);
            case DETAILS -> renderDetails(graphics);
            case WORKING -> graphics.centeredText(font, Component.translatable("otg.pack.working"), width / 2, height / 2 - 4, 0xFFFFFFFF);
            case QUESTION -> renderText(graphics, question, height / 3, 0xFFFFFFFF);
            case DONE -> {
                int y = renderText(graphics, Component.translatable("otg.pack.done"), 30, 0xFF55CC55) + 6;
                y = renderText(graphics, Component.literal(jar.toString()), y, 0xFFFFFFFF) + 6;
                renderText(graphics, Component.translatable("otg.pack.done.next"), y, 0xFFAAAAAA);
            }
        }
    }

    private int renderText(GuiGraphicsExtractor graphics, Component text, int y, int color) {
        for (var line : font.split(text, width - 20)) {
            graphics.text(font, line, 10, y, color);
            y += 10;
        }
        return y;
    }

    private void renderChoose(GuiGraphicsExtractor graphics) {
        if (list == null) {
            renderText(graphics, Component.translatable("otg.pack.nothing"), 40, 0xFFAAAAAA);
            return;
        }
        graphics.centeredText(font, EditorText.clip(font, Component.translatable("otg.pack.choose").getString(), width - 20), width / 2, 21, 0xFFAAAAAA);
        list.render(graphics);
        if (error != null) {
            renderText(graphics, error, height - 50, 0xFFFF6666);
        } else {
            graphics.centeredText(font, Component.translatable("otg.pack.chosen", chosen.size()), width / 2, height - 22, 0xFFAAAAAA);
        }
    }

    private void renderDetails(GuiGraphicsExtractor graphics) {
        String[] labels = { "name", "version", "id", "author" };
        for (int row = 0; row < labels.length; row++) {
            graphics.text(font, Component.translatable("otg.pack." + labels[row]), 10, 29 + row * 22, 0xFFAAAAAA);
        }
        int bottom = height - 32;
        int y = 114;
        if (error != null) {
            renderText(graphics, error, y, 0xFFFF6666);
            return;
        }
        for (Component line : notes()) {
            for (var part : font.split(line, width - 20)) {
                if (y + 10 > bottom) return;
                graphics.text(font, part, 10, y, 0xFFAAAAAA);
                y += 10;
            }
        }
    }

    private List<Component> notes() {
        List<Component> notes = new ArrayList<>();
        Set<String> missing = PresetPacker.missing(presets);
        if (!missing.isEmpty()) notes.add(Component.translatable("otg.pack.missing", String.join(", ", missing)).withColor(0xFFCC66));
        List<String> foreign = chosen.stream().filter(entry -> entry.source() != null).map(Entry::label).toList();
        if (!foreign.isEmpty()) notes.add(Component.translatable("otg.pack.foreign", String.join(", ", foreign)).withColor(0xFFCC66));
        if (logo == null && languages.isEmpty()) {
            notes.add(Component.translatable("otg.pack.drop"));
        } else {
            List<String> files = new ArrayList<>(languages.keySet());
            if (logo != null) files.addFirst(logo.getFileName().toString());
            notes.add(Component.translatable("otg.pack.files", String.join(", ", files)));
        }
        notes.add(Component.translatable("otg.pack.contains",
            presets.stream().map(preset -> preset.fileName() + " " + preset.versionText()).collect(Collectors.joining(", "))));
        return notes;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (list != null) {
            listScroll = list.getScroll();
            if (list.mouseClicked(event.x(), event.y())) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return list != null && list.mouseDragged(event.y()) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return list != null && list.mouseReleased() || super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        return list != null && list.mouseScrolled(mouseX, mouseY, dy) || super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return step != Step.WORKING;
    }

    /** Goes back one step. */
    @Override
    public void onClose() {
        switch (step) {
            case QUESTION -> show(backFromQuestion);
            case DETAILS -> {
                error = null;
                show(Step.CHOOSE);
            }
            default -> minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
