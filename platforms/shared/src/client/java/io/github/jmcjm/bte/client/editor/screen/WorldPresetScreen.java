package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.WorldPresetYamlIO;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.GameRuleRows;
import io.github.jmcjm.bte.client.editor.widget.PreviewButtons;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextList;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig.BTEDimension;
import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig.BTEOverWorld;
import io.github.jmcjm.bte.presets.DimensionPreset;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** A world preset: which preset each dimension has, the game rules, and its name. */
final class WorldPresetScreen extends TabbedScreen {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetScreen.class);
    private static final int DIMENSIONS = 0, RULES = 1, GENERAL = 2;
    /** World types of the game that can stand in for the overworld. */
    private static final List<String> VANILLA_TYPES = List.of("normal", "flat", "amplified", "large_biomes");

    private final Path file;
    private WorldPresetConfig saved;
    private WorldPresetConfig world;
    /** For each dimension its place in the saved preset, or -1 for a new one. */
    private final List<Integer> origins = new ArrayList<>();

    private @Nullable Button revert;
    private Button save;
    private Button preview;
    private Button back;

    WorldPresetScreen(Screen parent, Path file, WorldPresetConfig config) {
        super(Component.literal(config.DisplayName == null || config.DisplayName.isBlank() ? file.getFileName().toString() : config.DisplayName),
            parent, FOOTER_HEIGHT);
        this.file = file;
        if (config.Dimensions == null) config.Dimensions = new ArrayList<>();
        this.saved = config;
        this.world = config.clone();
        forgetOrigins();
    }

    private void forgetOrigins() {
        origins.clear();
        origins.addAll(WorldPresetYamlIO.places(world));
    }

    static @Nullable DimensionPreset preset(@Nullable String folder) {
        return folder == null ? null : BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets().stream()
            .filter(preset -> preset.getFolderName().equalsIgnoreCase(folder)).findFirst().orElse(null);
    }

    static int countRules(WorldPresetConfig world) {
        return GameRuleRows.count(world.DimensionRules) + GameRuleRows.count(world.GameRules);
    }

    @Override
    protected void create() {
        addTab(EditorText.tr("tab.dimensions"), new DimensionsTab());
        addTab(EditorText.tr("tab.game_rules"), new RulesTab());
        addTab(EditorText.tr("tab.general"), new GeneralTab());
        createTabBar(DIMENSIONS);
        save = button(EditorText.tr("save"), this::save);
        preview = addRenderableWidget(PreviewButtons.world(button ->
            minecraft.gui.setScreen(new PreviewScreen(this, world.Overworld.PresetFolderName))).build());
        back = button(CommonComponents.GUI_BACK, this::onClose);
        edited();
    }

    @Override
    protected void arrange() {
        super.arrange();
        placeFooter(0, 120, List.of(save, preview, back));
    }

    private boolean isChanged() {
        return !Objects.equals(world.toYamlString(), saved.toYamlString());
    }

    /** Which tabs differ from the file, found by giving the saved preset one part of the edited one after the other. */
    private boolean isChanged(int tab) {
        WorldPresetConfig other = saved.clone();
        switch (tab) {
            case DIMENSIONS -> {
                other.Overworld = world.Overworld;
                other.Nether = world.Nether;
                other.End = world.End;
                other.Dimensions = world.Dimensions;
                other.Settings = world.Settings;
            }
            case RULES -> {
                other.GameRules = world.GameRules;
                other.DimensionRules = world.DimensionRules;
            }
            default -> {
                other.DisplayName = world.DisplayName;
                other.Description = world.Description;
                other.ModpackName = world.ModpackName;
            }
        }
        return !Objects.equals(other.toYamlString(), saved.toYamlString());
    }

    private void edited() {
        if (save == null) return;
        save.active = isChanged();
        if (revert != null) revert.active = isChanged();
        for (int tab = DIMENSIONS; tab <= GENERAL; tab++) markTab(tab, isChanged(tab));
        setRemark(isChanged() ? EditorText.tr("unsaved").withColor(EditorText.YELLOW) : Component.empty());
        preview.active = world.Overworld != null && !world.Overworld.isNonBTE() && preset(world.Overworld.PresetFolderName) != null;
    }

    private boolean save() {
        try {
            WorldPresetYamlIO.save(file, saved, world, origins);
        } catch (IOException e) {
            LOG.error("Could not save {}", file, e);
            Component reason = Component.literal(file.getFileName() + ": " + (e instanceof NoSuchFileException ? "the file was moved or deleted" : e.getMessage()));
            minecraft.gui.setScreen(AskScreen.notice(this, EditorText.tr("save_failed"), reason));
            return false;
        }
        saved = world.clone();
        forgetOrigins();
        PresetReloader.reload();
        edited();
        return true;
    }

    @Override
    public void onClose() {
        if (!isChanged()) {
            super.onClose();
            return;
        }
        MutableComponent text = Component.empty();
        List<String> names = List.of("tab.dimensions", "tab.game_rules", "tab.general");
        for (int tab = DIMENSIONS; tab <= GENERAL; tab++) {
            if (isChanged(tab)) text.append(EditorText.tr("change.tab", EditorText.tr(names.get(tab)))).append("\n");
        }
        minecraft.gui.setScreen(new AskScreen(EditorText.tr("save_changes"), text.append(EditorText.tr("worlds.new_only")),
            new AskScreen.Answer(EditorText.tr("save"), () -> {
                if (save()) super.onClose();
            }),
            new AskScreen.Answer(EditorText.tr("discard"), super::onClose),
            new AskScreen.Answer(EditorText.tr("keep_editing"), () -> minecraft.gui.setScreen(this))));
    }

    private static List<TextList.Entry<String>> presetEntries() {
        return BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets().stream()
            .map(preset -> new TextList.Entry<>(preset.getFolderName(), Component.literal(WorkspaceScreen.displayName(preset)), Component.literal(preset.getFolderName())))
            .toList();
    }

    private final class DimensionsTab extends EditorTab {

        private final RowList rows = add(new RowList());
        private boolean isNarrow;

        @Override
        protected void opened() { fill(); }

        private void fill() {
            List<RowList.Row> list = new ArrayList<>();
            list.add(row(EditorText.tr("fact.overworld"), world.Overworld, () -> chooseOverworld(), null, edited -> world.Overworld = (BTEOverWorld) edited, true));
            list.add(row(EditorText.tr("fact.nether"), world.Nether, () -> choosePreset(world.Nether, edited -> world.Nether = edited), null, edited -> world.Nether = edited, false));
            list.add(row(EditorText.tr("fact.end"), world.End, () -> choosePreset(world.End, edited -> world.End = edited), null, edited -> world.End = edited, false));
            for (int i = 0; i < world.Dimensions.size(); i++) {
                int index = i;
                BTEDimension dimension = world.Dimensions.get(i);
                Component name = dimension.DimensionName != null ? Component.literal(dimension.DimensionName) : WorldPresetsTab.name(dimension);
                list.add(row(name, dimension, dimension.isNonBTE() ? null : () -> chooseCustom(index),
                    () -> change(() -> {
                        world.Dimensions.remove(index);
                        origins.remove(index);
                    }), edited -> world.Dimensions.set(index, edited), false));
            }
            list.add(new RowList.Row(Component.empty()).add(Button.builder(EditorText.tr("worlds.add_dimension"), button -> addDimension()).build(), 160)
                .add(spacer(), rightWidth()));
            list.add(RowList.Row.heading(EditorText.tr("worlds.when_created")));
            WorldPresetConfig.Settings settings = world.Settings == null ? new WorldPresetConfig.Settings() : world.Settings;
            list.add(new RowList.Row(Component.empty())
                .add(onOff("fact.structures", settings.GenerateStructures, value -> settings().GenerateStructures = value), 160)
                .add(onOff("fact.bonus_chest", settings.BonusChest, value -> settings().BonusChest = value), 160)
                .add(spacer(), rightWidth() - 160 - GAP));
            rows.setRows(list, true);
        }

        private WorldPresetConfig.Settings settings() {
            if (world.Settings == null) world.Settings = new WorldPresetConfig.Settings();
            return world.Settings;
        }

        private CycleButton<Boolean> onOff(String key, boolean value, Consumer<Boolean> onEdit) {
            return CycleButton.onOffBuilder(value).create(EditorText.tr(key), (button, chosen) -> {
                onEdit.accept(chosen);
                edited();
            });
        }

        private int editWidth() { return isNarrow ? 56 : 80; }
        private int optionsWidth() { return isNarrow ? 52 : 70; }
        private int rulesWidth() { return isNarrow ? 66 : 80; }
        private int rightWidth() { return editWidth() + optionsWidth() + rulesWidth() + 20 + 3 * GAP; }

        /** Keeps the place of a button that a row does not have. */
        private StringWidget spacer() { return new StringWidget(Component.empty(), font); }

        private RowList.Row row(Component name, @Nullable BTEDimension dimension, @Nullable Runnable choose, @Nullable Runnable remove,
                                Consumer<BTEDimension> replace, boolean isOverworld) {
            RowList.Row row = new RowList.Row(name);
            Button main = Button.builder(WorldPresetsTab.name(dimension), button -> choose.run()).build();
            main.active = choose != null;
            row.add(main, isNarrow ? 110 : 160);
            DimensionPreset preset = dimension == null ? null : preset(dimension.PresetFolderName);
            if (preset != null) {
                row.add(Button.builder(EditorText.tr(isNarrow ? "worlds.edit.short" : "start.edit"), button ->
                    minecraft.gui.setScreen(WorkspaceScreen.open(WorldPresetScreen.this, preset))).build(), editWidth());
            } else {
                row.add(spacer(), editWidth());
            }
            BTEDimension editable = dimension != null ? dimension : isOverworld ? new BTEOverWorld() : new BTEDimension();
            if (remove != null && editable.isNonBTE()) {
                row.add(spacer(), optionsWidth());
            } else {
                row.add(Button.builder(EditorText.tr("worlds.options"), button -> minecraft.gui.setScreen(
                    new DimensionOptionsScreen(EditorText.tr("worlds.options.title", name), WorldPresetScreen.this, editable.clone(), edited -> change(() -> replace.accept(edited)))))
                    .tooltip(EditorText.tip("worlds.options.tooltip")).build(), optionsWidth());
            }
            WorldPresetConfig.GameRules rules = editable.GameRules;
            WorldPresetConfig.DimensionRules dimensionRules = editable.DimensionRules;
            Button rulesButton = Button.builder(EditorText.tr("worlds.game_rules"), button -> minecraft.gui.setScreen(new GameRulesScreen(
                EditorText.tr("worlds.game_rules.title", name), WorldPresetScreen.this,
                dimensionRules == null ? new WorldPresetConfig.DimensionRules() : dimensionRules.clone(),
                rules == null ? new WorldPresetConfig.GameRules() : rules.clone(),
                (editedDimensionRules, edited) -> change(() -> {
                    editable.DimensionRules = GameRuleRows.count(editedDimensionRules) > 0 ? editedDimensionRules : null;
                    editable.GameRules = GameRuleRows.count(edited) > 0 ? edited : null;
                    replace.accept(editable);
                })))).build();
            // BTE leaves the rules of a vanilla dimension alone.
            rulesButton.active = editable.hasPreset() || editable.isNonBTE();
            if (!rulesButton.active) rulesButton.setTooltip(EditorText.tip("worlds.game_rules.vanilla"));
            row.add(rulesButton, rulesWidth());
            if (remove != null) row.add(GroupsTab.remove(name.getString(), remove), 20);
            else row.add(spacer(), 20);
            return row;
        }

        private void change(Runnable edit) {
            edit.run();
            fill();
            edited();
        }

        private void chooseOverworld() {
            List<TextList.Entry<String>> entries = new ArrayList<>(presetEntries());
            VANILLA_TYPES.forEach(type -> entries.add(new TextList.Entry<>("type:" + type, EditorText.tr("worlds.type." + type), EditorText.tr("worlds.type"))));
            BTEOverWorld now = world.Overworld == null ? new BTEOverWorld() : world.Overworld;
            String current = now.isNonBTE() ? "type:" + now.NonOTGWorldType : now.PresetFolderName;
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("worlds.choose", EditorText.tr("fact.overworld")), WorldPresetScreen.this, entries, current, chosen -> change(() -> {
                BTEOverWorld edited = now.clone();
                boolean isType = chosen.startsWith("type:");
                edited.PresetFolderName = isType ? null : chosen;
                edited.NonOTGWorldType = isType ? chosen.substring("type:".length()) : null;
                if (!isType) edited.NonOTGGeneratorSettings = null;
                world.Overworld = edited;
            })));
        }

        private void choosePreset(@Nullable BTEDimension now, Consumer<BTEDimension> replace) {
            List<TextList.Entry<String>> entries = new ArrayList<>(List.of(new TextList.Entry<>("", EditorText.tr("worlds.vanilla"), EditorText.tr("worlds.vanilla.text"))));
            entries.addAll(presetEntries());
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("worlds.choose.any"), WorldPresetScreen.this, entries,
                now == null || !now.hasPreset() ? "" : now.PresetFolderName, chosen -> change(() -> {
                    BTEDimension edited = now == null ? new BTEDimension() : now.clone();
                    edited.PresetFolderName = chosen.isEmpty() ? null : chosen;
                    replace.accept(edited);
                })));
        }

        private void chooseCustom(int index) {
            BTEDimension now = world.Dimensions.get(index);
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("worlds.choose.any"), WorldPresetScreen.this, presetEntries(), now.PresetFolderName,
                chosen -> change(() -> now.PresetFolderName = chosen)));
        }

        private void addDimension() {
            minecraft.gui.setScreen(ChoiceScreen.one(EditorText.tr("worlds.add_dimension.title"), WorldPresetScreen.this, presetEntries(), null,
                chosen -> change(() -> {
                    world.Dimensions.add(new BTEDimension(chosen, 0));
                    origins.add(-1);
                })));
        }

        @Override
        protected void arrange(int x, int y, int width, int height) {
            int w = Math.min(600, width);
            boolean wasNarrow = isNarrow;
            isNarrow = w < 520;
            rows.updateSizeAndPosition(w, height, x + (width - w) / 2, y);
            if (wasNarrow != isNarrow) fill();
        }
    }

    private final class RulesTab extends EditorTab {

        private final EditBox search = add(EditorText.searchBox(font, EditorText.tr("search"), text -> fill(false)));
        private final RowList rows = add(new RowList());

        @Override
        protected void opened() { fill(true); }

        private void fill(boolean keepPlace) {
            WorldPresetConfig.GameRules rules = world.GameRules == null ? new WorldPresetConfig.GameRules() : world.GameRules;
            WorldPresetConfig.DimensionRules dimensionRules = world.DimensionRules == null ? new WorldPresetConfig.DimensionRules() : world.DimensionRules;
            rows.setRows(GameRuleRows.of(dimensionRules, rules, search.getValue(), () -> {
                world.DimensionRules = GameRuleRows.count(dimensionRules) > 0 || saved.DimensionRules != null ? dimensionRules : null;
                world.GameRules = GameRuleRows.count(rules) > 0 || saved.GameRules != null ? rules : null;
                edited();
            }), keepPlace);
        }

        @Override
        protected void arrange(int x, int y, int width, int height) {
            int w = Math.min(310, width);
            int left = x + (width - w) / 2;
            place(search, left, y, w, 20);
            rows.updateSizeAndPosition(w, height - 24, left, y + 24);
        }
    }

    private final class GeneralTab extends EditorTab {

        private final RowList rows = add(new RowList());

        @Override
        protected void opened() { fill(); }

        private void fill() {
            revert = Button.builder(EditorText.tr("worlds.revert"), button -> {
                world = saved.clone();
                forgetOrigins();
                fill();
                edited();
            }).tooltip(EditorText.tip("worlds.revert.tooltip")).build();
            revert.active = isChanged();
            rows.setRows(List.of(
                text("name", world.DisplayName, value -> world.DisplayName = value),
                text("description", world.Description, value -> world.Description = value),
                text("worlds.modpack", world.ModpackName, value -> world.ModpackName = value),
                RowList.Row.heading(EditorText.tr("worlds.file", file.getFileName().toString())),
                new RowList.Row(Component.empty()).addWide(revert)), true);
        }

        private RowList.Row text(String key, @Nullable String value, Consumer<String> onEdit) {
            return new RowList.Row(EditorText.tr(key)).labelWidth(100).addWide(EditorText.box(font, EditorText.tr(key), value == null ? "" : value, text -> {
                onEdit.accept(text.isEmpty() && value == null ? null : text);
                edited();
            }));
        }

        @Override
        protected void arrange(int x, int y, int width, int height) {
            int w = Math.min(400, width);
            rows.updateSizeAndPosition(w, height, x + (width - w) / 2, y);
        }
    }
}
