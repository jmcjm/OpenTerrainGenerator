package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.DimensionPresetOperations;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.FactsView.Fact;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.PresetPacker;
import io.github.jmcjm.bte.shared.registry.WorldPresetRegistrar;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class DimensionPresetsTab extends PresetsTab<DimensionPreset> {

    private static final int MAX_USERS_LISTED = 3;

    DimensionPresetsTab(StartScreen screen) {
        super(screen);
    }

    @Override
    protected List<DimensionPreset> load() {
        return BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets().stream()
            .sorted(Comparator.comparing(WorkspaceScreen::displayName, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Override
    protected Path path(DimensionPreset preset) { return preset.getFolder(); }

    @Override
    protected boolean isWorld() { return false; }

    @Override
    protected List<Component> lines(DimensionPreset preset) {
        Component version = version(preset);
        int biomes = biomeCount(preset);
        return List.of(Component.literal(WorkspaceScreen.displayName(preset)), Component.literal(preset.getFolderName()),
            biomes == 0 ? version : EditorText.tr("start.biomes_version", WorkspaceScreen.count("count.biomes", biomes), version));
    }

    private static Component version(DimensionPreset preset) {
        if (PresetPacker.belongsToBTE(preset.getFolder())) return EditorText.tr("start.built_in");
        var info = preset.getConfig().getPresetInfo();
        return EditorText.tr("start.version", info.getMajorVersion() + "." + info.getMinorVersion());
    }

    private static int biomeCount(DimensionPreset preset) {
        return preset.getBiomeConfigList() == null ? 0 : preset.getBiomeConfigList().size();
    }

    @Override
    protected Component intro(@Nullable DimensionPreset preset) { return Component.empty(); }

    @Override
    protected List<Fact> facts(DimensionPreset preset) {
        var info = preset.getConfig().getPresetInfo();
        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact("fact.folder", Component.literal(preset.getFolderName())));
        facts.add(new Fact("fact.biomes", Component.literal(String.valueOf(biomeCount(preset)))));
        facts.add(new Fact("fact.version", PresetPacker.belongsToBTE(preset.getFolder()) ? EditorText.tr("start.built_in")
            : Component.literal(info.getMajorVersion() + "." + info.getMinorVersion())));
        facts.add(new Fact("fact.registry_name", Component.literal(preset.getRegistryName())));
        if (info.getAuthor() != null && !info.getAuthor().isBlank()) facts.add(new Fact("fact.author", Component.literal(info.getAuthor())));
        String source = BTE.getEngine().getPresetSources().get(Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.getFolderName());
        if (source != null) facts.add(new Fact("fact.source", Component.literal(source)));
        List<String> users = users(preset);
        if (!users.isEmpty()) facts.add(new Fact("fact.used_by", Component.literal(String.join(", ", users))));
        return facts;
    }

    /** The names of the world presets that use it. */
    private static List<String> users(DimensionPreset preset) {
        Path root = BTE.getEngine().getBTERootFolder();
        List<Path> files = DimensionPresetOperations.findWorldPresetsReferencing(root, preset.getFolderName());
        return WorldPresetFileScanner.scan(root).stream().filter(world -> files.contains(world.path()))
            .map(WorldPresetFileScanner.WorldPresetEntry::displayName).toList();
    }

    @Override
    protected String description(DimensionPreset preset) {
        String text = preset.getConfig().getPresetInfo().getDescription();
        return text == null ? "" : text;
    }

    @Override
    protected boolean canEdit(DimensionPreset preset) { return true; }

    @Override
    protected boolean canDelete(DimensionPreset preset) {
        return !Constants.DEFAULT_PRESET_NAME.equals(preset.getFolderName());
    }

    @Override
    protected @Nullable String previewFolder(DimensionPreset preset) { return preset.getFolderName(); }

    @Override
    void edit() {
        DimensionPreset preset = getSelected();
        if (preset != null) AskScreen.show(WorkspaceScreen.open(screen, preset));
    }

    @Override
    void cloneSelected() {
        DimensionPreset preset = getSelected();
        String name = WorkspaceScreen.displayName(preset) + " (copy)";
        // The loader leaves out a preset whose registry name another one has already.
        String registryName = DimensionPresetOperations.resolveUniqueRegistryName(
            BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets().stream().map(DimensionPreset::getRegistryName).toList(),
            WorldPresetRegistrar.normalizeId(name));
        Path copy = DimensionPresetOperations.cloneFrom(preset.getFolder(), BTE.getEngine().getBTERootFolder(), name, registryName);
        if (copy == null) {
            AskScreen.show(AskScreen.notice(screen, EditorText.tr("create_failed", name), EditorText.tr("see_log")));
            return;
        }
        PresetReloader.reload();
        reload(load().stream().map(DimensionPreset::getFolder).filter(folder -> folder.getFileName().equals(copy.getFileName())).findFirst().orElse(null));
    }

    @Override
    void askDelete() {
        DimensionPreset preset = getSelected();
        MutableComponent text = EditorText.tr("start.delete.folder", Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.getFolderName() + "/");
        List<String> users = users(preset);
        if (!users.isEmpty()) {
            String names = String.join(", ", users.subList(0, Math.min(MAX_USERS_LISTED, users.size())));
            text.append("\n").append(EditorText.tr(users.size() == 1 ? "start.delete.used" : "start.delete.used.many", names));
            if (users.size() > MAX_USERS_LISTED) text.append(" ").append(EditorText.tr("more", users.size() - MAX_USERS_LISTED));
        }
        AskScreen.show(AskScreen.confirm(screen, EditorText.tr("delete.title", WorkspaceScreen.displayName(preset)), text, EditorText.tr("delete"), () -> {
            boolean isDeleted = DimensionPresetOperations.delete(preset.getFolder());
            PresetReloader.reload();
            if (isDeleted) AskScreen.show(screen);
            else AskScreen.show(AskScreen.notice(screen, EditorText.tr("delete_failed", WorkspaceScreen.displayName(preset)), EditorText.tr("see_log")));
            reload(null);
        }));
    }
}
