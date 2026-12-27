package io.github.jmcjm.bte.client.editor.screen;

import com.mojang.blaze3d.Blaze3D;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.PresetVersions;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.PresetPacker;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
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

/** Packs presets of both kinds into a jar: what goes in, and what the jar is called. */
final class PackPresetsScreen extends EditorScreen {

    private static final Logger LOG = LoggerFactory.getLogger(PackPresetsScreen.class);
    private static final int WARNING = 0xFFCC66;

    /** @param source the jar it was unpacked from, or null */
    private record Entry(Path path, boolean isWorld, String label, @Nullable String source, Set<String> needs) {
        String fileName() { return path.getFileName().toString(); }
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Set<Entry> chosen = new LinkedHashSet<>();
    private final @Nullable Path preselected;

    /** What was entered. Everything left empty comes from the presets, and is shown in gray. */
    private String name = "";
    private String version = "";
    private String id = "";
    private String author = "";
    private @Nullable Path logo;
    private final Map<String, Path> languages = new LinkedHashMap<>();

    /** The chosen presets as they are on disk; empty while they are being read. */
    private List<PresetPacker.Preset> presets = List.of();
    private @Nullable Component readProblem;
    private int reading;
    private boolean isWorking;

    private StringWidget contentsTitle;
    private RowList contents;
    private RowList fields;
    private MultiLineTextWidget notes;
    private StringWidget working;
    private final Map<String, EditBox> boxes = new LinkedHashMap<>();
    private Button pack;
    private Button removeFiles;
    private Button back;
    private int listWidth;

    /** @param preselected a preset folder or WorldPreset file, or null */
    PackPresetsScreen(Screen parent, @Nullable Path preselected) {
        super(Component.translatable("bte.pack.title"), parent);
        this.preselected = preselected;
        findPresets();
        entries.stream().filter(entry -> entry.path().equals(preselected)).findFirst().ifPresent(entry -> toggle(entry, true));
    }

    /** The presets of BTE are not in the list: a jar cannot replace them, BTE always uses its own. */
    private void findPresets() {
        BTEEngine engine = BTE.getEngine();
        Map<String, String> sources = engine.getPresetSources();
        for (var world : WorldPresetFileScanner.scan(engine.getBTERootFolder())) {
            if (!PresetPacker.belongsToBTE(world.path())) {
                entries.add(new Entry(world.path(), true, world.displayName(),
                    sources.get(Constants.WORLD_PRESETS_FOLDER + "/" + world.path().getFileName()), needs(world.config())));
            }
        }
        engine.getDimensionPresetLoader().getAllDimensionPresets().stream().filter(preset -> !PresetPacker.belongsToBTE(preset.getFolder()))
            .sorted(Comparator.comparing(WorkspaceScreen::displayName, String.CASE_INSENSITIVE_ORDER))
            .forEach(preset -> entries.add(new Entry(preset.getFolder(), false, WorkspaceScreen.displayName(preset),
                sources.get(Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.getFolderName()), Set.of())));
    }

    private static Set<String> needs(WorldPresetConfig world) {
        if (world == null) return Set.of();
        Stream<WorldPresetConfig.BTEDimension> custom = world.Dimensions == null ? Stream.empty() : world.Dimensions.stream();
        return Stream.concat(Stream.of(world.Overworld, world.Nether, world.End), custom)
            .filter(dimension -> dimension != null && dimension.hasPreset())
            .map(dimension -> dimension.PresetFolderName).collect(Collectors.toSet());
    }

    /**
     * A WorldPreset brings its DimensionPresets along; they can be left out again.
     *
     * @return whether other presets were chosen too
     */
    private boolean toggle(Entry entry, boolean isChosen) {
        if (!isChosen) {
            chosen.remove(entry);
            return false;
        }
        chosen.add(entry);
        return chosen.addAll(entries.stream().filter(other -> !other.isWorld() && entry.needs().contains(other.fileName())).toList());
    }

    @Override
    protected void create() {
        addTitle();
        contentsTitle = addRenderableWidget(new StringWidget(EditorText.gray(Component.translatable(entries.isEmpty() ? "bte.pack.nothing.title" : "bte.pack.contents")), font));
        contents = addRenderableWidget(new RowList());
        fields = addRenderableWidget(new RowList());
        notes = addRenderableWidget(new MultiLineTextWidget(Component.empty(), font));
        working = addRenderableWidget(new StringWidget(Component.translatable("bte.pack.working"), font));
        pack = button(Component.translatable("bte.pack.pack"), () -> pack(false, false));
        removeFiles = button(Component.translatable("bte.pack.remove_files"), () -> {
            logo = null;
            languages.clear();
            check();
        });
        back = button(CommonComponents.GUI_BACK, this::onClose);
        addBox("name", value -> name = value);
        addBox("version", value -> version = value);
        addBox("author", value -> author = value);
        addBox("id", value -> id = value);
        readChosen();
    }

    private void addBox(String key, Consumer<String> onEdit) {
        EditBox box = EditorText.box(font, Component.translatable("bte.pack." + key), "", text -> {
            onEdit.accept(text);
            check();
        });
        box.setMaxLength(256);
        boxes.put(key, box);
    }

    private void fillContents(boolean keepPlace) {
        List<RowList.Row> rows = new ArrayList<>();
        for (Entry entry : entries) {
            Component kind = entry.source() != null ? Component.translatable("bte.pack.from_jar", entry.source())
                : EditorText.tr(entry.isWorld() ? "new.world" : "new.dimension");
            Checkbox box = Checkbox.builder(Component.literal(entry.label()).append("\n").append(EditorText.gray(kind)), font)
                .maxWidth(listWidth - 30).selected(chosen.contains(entry)).onValueChange((widget, isTicked) -> {
                    if (toggle(entry, isTicked)) fillContents(true);
                    readChosen();
                }).build();
            box.setTooltip(entry.source() == null ? Tooltip.create(Component.literal(entry.fileName()))
                : Tooltip.create(Component.translatable("bte.pack.from_jar.tooltip", entry.source())));
            rows.add(new RowList.Row(Component.empty()).addWide(box));
        }
        contents.setRows(rows, keepPlace);
        if (!keepPlace) {
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).path().equals(preselected)) contents.reveal(rows.get(i));
            }
        }
    }

    private List<Path> chosenPaths() {
        return entries.stream().filter(chosen::contains).map(Entry::path).toList();
    }

    private static List<PresetPacker.Preset> read(List<Path> paths) throws PresetPacker.PackException, IOException {
        List<PresetPacker.Preset> read = new ArrayList<>();
        for (Path path : paths) read.add(PresetPacker.read(path));
        return read;
    }

    /** Reads the chosen presets in the background, for the details that come from them. */
    private void readChosen() {
        int own = ++reading;
        presets = List.of();
        readProblem = null;
        check();
        List<Path> paths = chosenPaths();
        if (paths.isEmpty()) return;
        Util.ioPool().execute(() -> {
            List<PresetPacker.Preset> read = new ArrayList<>();
            Component problem = null;
            try {
                read.addAll(read(paths));
            } catch (Exception e) {
                problem = message(e);
            }
            Component shown = problem;
            minecraft.execute(() -> {
                if (own != reading) return;
                presets = shown == null ? read : List.of();
                readProblem = shown;
                check();
            });
        });
    }

    private PresetPacker.Details details() {
        // With one DimensionPreset the jar has its version; for several of them there has to be a first one.
        boolean isOne = chosen.stream().filter(entry -> !entry.isWorld()).count() == 1 || chosen.size() == 1;
        return new PresetPacker.Details(name, version.isBlank() && !isOne ? "1.0" : version, id, author, logo, List.copyOf(languages.values()));
    }

    /** Shows what the jar would get from the presets, and what is wrong. */
    private void check() {
        if (pack == null || boxes.size() < 4) return;
        Component problem = readProblem;
        PresetPacker.Details details = details();
        String[] automatic = { "", details.version(), "", "" };
        // Presets without a version get one before they are packed, so that is not a problem here.
        List<PresetPacker.Preset> complete = presets.stream().map(preset -> preset.version() != null ? preset
            : new PresetPacker.Preset(preset.isWorldPreset(), preset.fileName(), preset.config(), preset.displayName(), preset.author(),
                preset.description(), new int[] { 1, 0 }, preset.namespace(), preset.needs(), preset.files())).toList();
        if (!complete.isEmpty()) {
            try {
                PresetPacker.Metadata metadata = PresetPacker.describe(complete, details);
                automatic = new String[] { metadata.name(), metadata.version(), metadata.author(), metadata.id() };
            } catch (PresetPacker.PackException e) {
                problem = message(e);
            }
        }
        int i = 0;
        for (EditBox box : boxes.values()) box.setHint(EditorText.gray(Component.literal(automatic[i++])));
        pack.active = !complete.isEmpty() && problem == null;
        notes.setMessage(problem != null ? problem.copy().withColor(EditorText.RED) : notes());
        if (width > 0) arrange();
    }

    private Component notes() {
        if (entries.isEmpty()) return Component.translatable("bte.pack.nothing");
        List<Component> lines = new ArrayList<>();
        Set<String> missing = PresetPacker.missing(presets);
        if (!missing.isEmpty()) lines.add(Component.translatable("bte.pack.missing", String.join(", ", missing)).withColor(WARNING));
        List<String> foreign = chosen.stream().filter(entry -> entry.source() != null).map(Entry::label).toList();
        if (!foreign.isEmpty()) lines.add(Component.translatable("bte.pack.foreign", String.join(", ", foreign)).withColor(WARNING));
        if (logo == null && languages.isEmpty()) {
            lines.add(EditorText.gray(Component.translatable("bte.pack.drop")));
        } else {
            List<String> files = new ArrayList<>(languages.keySet());
            if (logo != null) files.addFirst(logo.getFileName().toString());
            lines.add(Component.translatable("bte.pack.files", String.join(", ", files)));
        }
        lines.add(EditorText.gray(Component.translatable("bte.pack.place")));
        MutableComponent text = Component.empty();
        for (Component line : lines) text.append(line).append("\n");
        return text;
    }

    private record Findings(List<PresetPacker.Preset> withoutVersion, @Nullable Path target, PresetPacker.@Nullable Comparison comparison, boolean exists) {}

    /**
     * Packs, or asks first about what the author has to decide.
     *
     * @param isCompared the presets were compared with the last jar
     */
    private void pack(boolean isCompared, boolean replace) {
        Path folder = BTE.getEngine().getBTERootFolder().resolve(Constants.PRESET_JARS_FOLDER).toAbsolutePath().normalize();
        List<Path> paths = chosenPaths();
        PresetPacker.Details details = details();
        work(() -> {
            // From the disk again: a version may have been written since.
            List<PresetPacker.Preset> packed = read(paths);
            List<PresetPacker.Preset> withoutVersion = packed.stream().filter(preset -> preset.version() == null).toList();
            if (!withoutVersion.isEmpty()) return new Findings(withoutVersion, null, null, false);
            PresetPacker.Metadata metadata = PresetPacker.describe(packed, details);
            Path target = folder.resolve(metadata.fileName());
            PresetPacker.Comparison comparison = isCompared ? new PresetPacker.Comparison(List.of(), List.of())
                : PresetPacker.compareWithLastJar(packed, metadata, folder);
            boolean exists = !replace && Files.exists(target);
            if (comparison.outdated().isEmpty() && comparison.unreadableJars().isEmpty() && !exists) PresetPacker.pack(packed, details, target);
            return new Findings(List.of(), target, comparison, exists);
        }, findings -> decide(findings, details.version()));
    }

    private void decide(Findings findings, String jarVersion) {
        if (!findings.withoutVersion().isEmpty()) {
            ask(Component.translatable("bte.pack.no_version", fileNames(findings.withoutVersion())), new AskScreen.Answer(Component.translatable("bte.pack.write_version"),
                () -> writeVersions(findings.withoutVersion().stream().map(preset -> new PresetPacker.Outdated(preset, 1, 0)).toList(), version)));
            return;
        }
        List<PresetPacker.Outdated> outdated = findings.comparison().outdated();
        AskScreen.Answer packAnyway = new AskScreen.Answer(Component.translatable("bte.pack.pack_anyway"), () -> packAgain(false));
        if (!outdated.isEmpty()) {
            ask(Component.translatable("bte.pack.changed", fileNames(outdated.stream().map(PresetPacker.Outdated::preset).toList())),
                new AskScreen.Answer(Component.translatable("bte.pack.raise_version"), () -> writeVersions(outdated, raisedJarVersion(jarVersion.strip(), outdated))), packAnyway);
        } else if (!findings.comparison().unreadableJars().isEmpty()) {
            ask(Component.translatable("bte.pack.unreadable_jar", String.join(", ", findings.comparison().unreadableJars())), packAnyway);
        } else if (findings.exists()) {
            ask(Component.translatable("bte.pack.exists", findings.target().getFileName().toString()),
                new AskScreen.Answer(Component.translatable("bte.pack.replace"), () -> packAgain(true)));
        } else {
            LOG.info("Packed {}", findings.target());
            minecraft.gui.setScreen(new AskScreen(Component.translatable("bte.pack.done"),
                Component.literal(Constants.PRESET_JARS_FOLDER + "/" + findings.target().getFileName()).append("\n\n").append(Component.translatable("bte.pack.done.next")),
                new AskScreen.Answer(Component.translatable("bte.pack.open_folder"), () -> Blaze3D.openPath(findings.target().getParent())),
                new AskScreen.Answer(CommonComponents.GUI_DONE, this::onClose)));
        }
    }

    private void packAgain(boolean replace) {
        minecraft.gui.setScreen(this);
        pack(true, replace);
    }

    private void writeVersions(List<PresetPacker.Outdated> versions, String jarVersion) {
        minecraft.gui.setScreen(this);
        work(() -> {
            PresetVersions.write(versions);
            return null;
        }, written -> {
            PresetReloader.reload();
            boxes.get("version").setValue(jarVersion);
            readChosen();
            pack(false, false);
        });
    }

    private static String fileNames(List<PresetPacker.Preset> presets) {
        return presets.stream().map(PresetPacker.Preset::fileName).collect(Collectors.joining(", "));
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

    private void ask(Component text, AskScreen.Answer... answers) {
        List<AskScreen.Answer> all = new ArrayList<>(List.of(answers));
        all.add(new AskScreen.Answer(CommonComponents.GUI_BACK, () -> minecraft.gui.setScreen(this)));
        minecraft.gui.setScreen(new AskScreen(title, text, all.toArray(AskScreen.Answer[]::new)));
    }

    /** Runs the task off the render thread. Whatever goes wrong is shown in place of the notes. */
    private <T> void work(Callable<T> task, Consumer<T> then) {
        setWorking(true);
        Util.ioPool().execute(() -> {
            Runnable next;
            try {
                T result = task.call();
                next = () -> then.accept(result);
            } catch (Throwable e) {
                next = () -> showProblem(e);
            }
            Runnable shown = next;
            minecraft.execute(() -> {
                setWorking(false);
                try {
                    shown.run();
                } catch (Throwable e) {
                    showProblem(e);
                }
            });
        });
    }

    private void setWorking(boolean isWorking) {
        this.isWorking = isWorking;
        arrange();
    }

    private void showProblem(Throwable e) {
        notes.setMessage(message(e).copy().withColor(EditorText.RED));
        arrange();
    }

    private static Component message(Throwable e) {
        if (e instanceof PresetPacker.PackException problem) {
            return Component.translatable("bte.pack.error." + problem.key, Stream.of(problem.args).map(String::valueOf).toArray());
        }
        LOG.error("Could not pack the presets", e);
        return e instanceof IOException && e.getMessage() != null ? Component.translatable("bte.pack.error.disk", e.getMessage())
            : Component.translatable("bte.pack.error.other", e.toString());
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (isWorking) return;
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
                problem = Component.translatable("bte.pack.error.dropped_file", fileName);
            }
        }
        check();
        if (problem != null) notes.setMessage(problem.copy().withColor(EditorText.RED));
    }

    @Override
    protected void arrange() {
        boolean isShown = !isWorking;
        boolean hasPresets = !entries.isEmpty();
        int top = contentTop();
        int bottom = contentBottom();
        int half = Math.min(300, (width - 2 * MARGIN - 3 * GAP) / 2);
        int left = (width - 2 * half - 3 * GAP) / 2;
        int right = left + half + 3 * GAP;

        working.setVisible(isWorking);
        working.setPosition((width - working.getWidth()) / 2, (top + bottom) / 2);
        contentsTitle.setVisible(isShown);
        placeLabel(contentsTitle, left, top, half);
        contents.setVisible(isShown && hasPresets);
        contents.updateSizeAndPosition(half, bottom - top - 13, left, top + 13);
        if (listWidth != half) {
            boolean isFirst = listWidth == 0;
            listWidth = half;
            fillContents(!isFirst);
        }

        boolean isHigh = bottom - top > 220;
        List<RowList.Row> rows = new ArrayList<>();
        boxes.forEach((key, box) -> {
            RowList.Row row = new RowList.Row(Component.translatable("bte.pack." + key)).color(EditorText.GRAY).labelWidth(48);
            rows.add((isHigh ? row.labelAbove() : row).addWide(box));
        });
        int fieldsHeight = 4 * (isHigh ? 36 : 25) + 4;
        // New rows only for another layout: they would take the keyboard from the box.
        if (fields.children().isEmpty() || fields.getHeight() != fieldsHeight) fields.setRows(rows, false);
        fields.setVisible(isShown && hasPresets);
        fields.updateSizeAndPosition(half, fieldsHeight, right, top);

        int notesX = hasPresets ? right : left;
        int notesY = hasPresets ? top + fieldsHeight + 4 : top + 13;
        notes.setVisible(isShown);
        notes.setMaxWidth(hasPresets ? half : 2 * half).setMaxRows(Math.max(1, (bottom - notesY) / 9)).setPosition(notesX, notesY);

        boolean hasFiles = logo != null || !languages.isEmpty();
        pack.setVisible(isShown && hasPresets);
        removeFiles.setVisible(isShown && hasFiles);
        back.setVisible(isShown);
        placeFooter(0, 150, !hasPresets ? List.of(back) : hasFiles ? List.of(pack, removeFiles, back) : List.of(pack, back));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !isWorking;
    }
}
