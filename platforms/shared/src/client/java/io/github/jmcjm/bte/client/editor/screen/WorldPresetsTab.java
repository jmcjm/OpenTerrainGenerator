package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner.WorldPresetEntry;
import io.github.jmcjm.bte.client.editor.data.WorldPresetOperations;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.FactsView.Fact;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.PresetPacker;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class WorldPresetsTab extends PresetsTab<WorldPresetEntry> {

    WorldPresetsTab(StartScreen screen) {
        super(screen);
    }

    @Override
    protected List<WorldPresetEntry> load() { return WorldPresetFileScanner.scan(BTE.getEngine().getBTERootFolder()); }

    @Override
    protected Path path(WorldPresetEntry world) { return world.path(); }

    @Override
    protected boolean isWorld() { return true; }

    @Override
    protected List<Component> lines(WorldPresetEntry world) {
        return List.of(Component.literal(world.displayName()), Component.literal(world.path().getFileName().toString()),
            !world.valid() ? EditorText.tr("worlds.broken") : PresetPacker.belongsToBTE(world.path()) ? EditorText.tr("start.built_in")
                : WorkspaceScreen.count("count.dimensions", dimensionsWithPreset(world.config())));
    }

    private static int dimensionsWithPreset(WorldPresetConfig world) {
        return (int) Stream.concat(Stream.of(world.Overworld, world.Nether, world.End), dimensions(world).stream())
            .filter(dimension -> dimension != null && dimension.hasPreset()).count();
    }

    private static List<WorldPresetConfig.BTEDimension> dimensions(WorldPresetConfig world) {
        return world.Dimensions == null ? List.of() : world.Dimensions;
    }

    @Override
    protected Component intro(@Nullable WorldPresetEntry world) {
        return EditorText.tr(world != null && !world.valid() ? "worlds.broken.text" : "worlds.intro");
    }

    @Override
    protected List<Fact> facts(WorldPresetEntry entry) {
        WorldPresetConfig world = entry.config();
        if (world == null) return List.of();
        List<Fact> facts = new ArrayList<>();
        facts.add(new Fact("fact.overworld", name(world.Overworld)));
        facts.add(new Fact("fact.nether", name(world.Nether)));
        facts.add(new Fact("fact.end", name(world.End)));
        String others = dimensions(world).stream().map(dimension -> name(dimension).getString()).collect(Collectors.joining(", "));
        facts.add(new Fact("fact.others", others.isEmpty() ? EditorText.tr("none") : Component.literal(others)));
        facts.add(new Fact("fact.structures", onOff(world.Settings != null && world.Settings.GenerateStructures)));
        facts.add(new Fact("fact.bonus_chest", onOff(world.Settings != null && world.Settings.BonusChest)));
        int rules = WorldPresetScreen.countRules(world.GameRules);
        facts.add(new Fact("fact.game_rules", rules == 0 ? EditorText.tr("worlds.no_changes") : WorkspaceScreen.count("count.changes", rules)));
        return facts;
    }

    private static Component onOff(boolean isOn) { return isOn ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF; }

    /** What a dimension is made of, in the words of the player. */
    static Component name(WorldPresetConfig.@Nullable BTEDimension dimension) {
        if (dimension == null || !dimension.isNonBTE() && !dimension.hasPreset()) return EditorText.tr("worlds.vanilla");
        if (dimension.isNonBTE()) return Component.literal(dimension.DimensionName != null ? dimension.DimensionName : dimension.NonOTGWorldType);
        return presetName(dimension.PresetFolderName);
    }

    static Component presetName(String folder) {
        DimensionPreset preset = WorldPresetScreen.preset(folder);
        return preset == null ? EditorText.tr("worlds.missing_preset", folder) : Component.literal(WorkspaceScreen.displayName(preset));
    }

    @Override
    protected String description(WorldPresetEntry world) {
        return world.config() == null || world.config().Description == null ? "" : world.config().Description;
    }

    @Override
    protected boolean canEdit(WorldPresetEntry world) { return world.valid(); }
    @Override
    protected boolean canDelete(WorldPresetEntry world) { return true; }

    @Override
    protected @Nullable String previewFolder(WorldPresetEntry world) {
        var overworld = world.config() == null ? null : world.config().Overworld;
        return overworld != null && !overworld.isNonBTE() && overworld.hasPreset() && WorldPresetScreen.preset(overworld.PresetFolderName) != null
            ? overworld.PresetFolderName : null;
    }

    @Override
    void edit() {
        WorldPresetEntry world = getSelected();
        if (world != null && world.valid()) AskScreen.show(new WorldPresetScreen(screen, world.path(), world.config()));
    }

    @Override
    void cloneSelected() {
        WorldPresetEntry world = getSelected();
        String name = (world.config().DisplayName == null || world.config().DisplayName.isBlank() ? world.displayName() : world.config().DisplayName) + " (copy)";
        Path copy = WorldPresetOperations.cloneFrom(world.path(), BTE.getEngine().getBTERootFolder(), name);
        if (copy == null) AskScreen.show(AskScreen.notice(screen, EditorText.tr("create_failed", name), EditorText.tr("see_log")));
        else reload(copy);
    }

    @Override
    void askDelete() {
        WorldPresetEntry world = getSelected();
        MutableComponent text = EditorText.tr("start.delete.file", Constants.WORLD_PRESETS_FOLDER + "/" + world.path().getFileName());
        if (isOpenWorld(world.path())) text.append("\n").append(EditorText.tr("worlds.delete.open"));
        AskScreen.show(AskScreen.confirm(screen, EditorText.tr("delete.title", world.displayName()), text, EditorText.tr("delete"), () -> {
            if (WorldPresetOperations.delete(world.path())) AskScreen.show(screen);
            else AskScreen.show(AskScreen.notice(screen, EditorText.tr("delete_failed", world.displayName()), EditorText.tr("see_log")));
            reload(null);
        }));
    }

    /** The world that is open now was made with this preset. */
    private static boolean isOpenWorld(Path file) {
        var dimensions = BTECommandRegistrar.getDimensionManager();
        Path open = dimensions == null ? null : dimensions.getActiveWorldPresetConfigPath();
        try {
            return open != null && Files.isSameFile(file, open);
        } catch (IOException e) {
            return false;
        }
    }
}
