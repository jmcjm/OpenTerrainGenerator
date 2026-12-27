package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace.Change;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace.Failure;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace.Part;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.PreviewButtons;
import io.github.jmcjm.bte.presets.DimensionPreset;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

/** Everything of one DimensionPreset, in four tabs with one Save. */
public final class WorkspaceScreen extends TabbedScreen {

    private static final Logger LOG = LoggerFactory.getLogger(WorkspaceScreen.class);
    private static final int MAX_CHANGES_LISTED = 6;
    static final int SETTINGS = 0, BIOMES = 1, GROUPS = 2, OBJECTS = 3;

    private final DimensionPreset preset;
    private final PresetWorkspace workspace;
    private BiomesTab biomesTab;
    private GroupsTab groupsTab;
    private ObjectsTab objectsTab;
    private Button save;
    private Button previewBiome;
    private Button previewWorld;
    private Button back;

    private WorkspaceScreen(Screen parent, DimensionPreset preset, PresetWorkspace workspace) {
        super(Component.literal(displayName(preset)), parent, FOOTER_HEIGHT);
        this.preset = preset;
        this.workspace = workspace;
    }

    /** The screen, or one that says why the preset cannot be edited. */
    public static Screen open(Screen parent, DimensionPreset preset) {
        try {
            return new WorkspaceScreen(parent, preset, new PresetWorkspace(preset.getFolder(), PresetReloader::reload));
        } catch (IOException e) {
            LOG.error("Could not open {}", preset.getFolder(), e);
            return AskScreen.notice(parent, EditorText.tr("open_failed", displayName(preset)), Component.literal(String.valueOf(e.getMessage())));
        }
    }

    static String displayName(DimensionPreset preset) {
        String name = preset.getConfig().getPresetInfo().getDisplayName();
        return name == null || name.isBlank() ? preset.getFolderName() : name;
    }

    DimensionPreset preset() { return preset; }
    PresetWorkspace workspace() { return workspace; }

    @Override
    protected void create() {
        addTab(EditorText.tr("tab.settings"), new SettingsTab(this));
        biomesTab = addTab(EditorText.tr("tab.biomes"), new BiomesTab(this));
        groupsTab = addTab(EditorText.tr("tab.groups"), new GroupsTab(this));
        objectsTab = addTab(EditorText.tr("tab.objects"), new ObjectsTab(this));
        createTabBar(SETTINGS);

        save = button(EditorText.tr("save"), () -> save());
        previewBiome = addRenderableWidget(PreviewButtons.biome(button -> biomesTab.openPreview()).build());
        previewWorld = addRenderableWidget(PreviewButtons.world(button -> previewWorld()).build());
        back = button(CommonComponents.GUI_BACK, this::onClose);
        edited();
    }

    @Override
    protected void arrange() {
        super.arrange();
        updateFooter();
    }

    /** The biome preview has its own button only where the tab has no room for the picture. */
    void updateFooter() {
        if (back == null) return;
        boolean showsBiome = tabManager.getCurrentTab() == biomesTab && biomesTab.needsPreviewButton();
        previewBiome.setVisible(showsBiome);
        placeFooter(0, 120, showsBiome ? List.of(save, previewBiome, previewWorld, back) : List.of(save, previewWorld, back));
    }

    @Override
    protected void tabChanged() {
        updateFooter();
    }

    /** Call it after every edit. */
    void edited() {
        if (save == null) return;
        biomesTab.edited();
        PresetWorkspace.Unsaved unsaved = workspace.unsaved();
        List<Change> changes = unsaved.changes();
        int waiting = unsaved.biomesToFollow();
        groupsTab.edited(waiting);
        save.active = !changes.isEmpty() || waiting > 0;
        save.setTooltip(!changes.isEmpty() ? Tooltip.create(describe(changes))
            : waiting > 0 ? Tooltip.create(EditorText.tr("groups.waiting", count("count.files", waiting))) : null);
        markTab(SETTINGS, has(changes, Part.SETTINGS));
        markTab(BIOMES, has(changes, Part.BIOMES));
        markTab(GROUPS, has(changes, Part.GROUPS));
        setRemark(changes.isEmpty() ? Component.empty() : EditorText.tr("unsaved").withColor(EditorText.YELLOW));
        updateFooter();
    }

    private static boolean has(List<Change> changes, Part part) {
        return changes.stream().anyMatch(change -> change.part() == part);
    }

    @Override
    public void tick() {
        super.tick();
        biomesTab.tick(tabManager.getCurrentTab() == biomesTab);
    }

    @Override
    public void added() {
        super.added();
        if (biomesTab != null) biomesTab.returned();
    }

    /** Another screen covers this one, or replaces it. */
    @Override
    public void removed() {
        super.removed();
        biomesTab.tick(false);
    }

    void showBiome(String name, String object) {
        selectTab(BIOMES);
        biomesTab.show(name, object);
    }

    void showPage(BiomesTab.Page page) {
        biomesTab.show(page);
    }

    void showObject(String name) {
        selectTab(OBJECTS);
        objectsTab.show(name);
    }

    /** @return whether everything is on disk now; if not, a screen says what is missing */
    private boolean save() {
        List<Failure> failures = workspace.save();
        ((EditorTab) tabManager.getCurrentTab()).opened();
        edited();
        if (failures.isEmpty()) return true;
        MutableComponent text = Component.empty();
        failures.stream().limit(MAX_CHANGES_LISTED).forEach(failure ->
            text.append(failure.reason().isEmpty() ? failure.file() : failure.file() + ": " + failure.reason()).append("\n"));
        if (failures.size() > MAX_CHANGES_LISTED) text.append(EditorText.tr("more", failures.size() - MAX_CHANGES_LISTED)).append("\n");
        minecraft.gui.setScreen(AskScreen.notice(this, EditorText.tr("save_failed"), text.append("\n").append(EditorText.tr("save_failed.rest"))));
        return false;
    }

    private void previewWorld() {
        Runnable preview = () -> minecraft.gui.setScreen(new PreviewScreen(this, preset.getFolderName()));
        askToSave(EditorText.tr("preview.save_first"), EditorText.tr("preview.uses_disk"), EditorText.tr("preview.without"), preview);
    }

    @Override
    public void onClose() {
        askToSave(EditorText.tr("save_changes"), EditorText.tr("new_chunks_only"), EditorText.tr("discard"), () -> {
            workspace.close();
            closeTabs();
            minecraft.gui.setScreen(parent);
        });
    }

    private void askToSave(Component title, Component remark, Component without, Runnable then) {
        if (workspace.changes().isEmpty()) {
            then.run();
            return;
        }
        minecraft.gui.setScreen(new AskScreen(title, describe(workspace.changes()).append("\n").append(remark),
            new AskScreen.Answer(EditorText.tr("save"), () -> {
                if (save()) then.run();
            }),
            new AskScreen.Answer(without, then),
            new AskScreen.Answer(EditorText.tr("keep_editing"), () -> minecraft.gui.setScreen(this))));
    }

    private static MutableComponent describe(List<Change> changes) {
        MutableComponent text = Component.empty();
        for (Change change : changes.subList(0, Math.min(MAX_CHANGES_LISTED, changes.size()))) {
            text.append(switch (change.part()) {
                case SETTINGS -> EditorText.tr("change.settings", count("count.settings", change.settings()));
                case BIOMES -> EditorText.tr("change.named", change.name(), counts(change, "count.lines"));
                case GROUPS -> change.name().isEmpty() ? EditorText.tr("change.pending", count("count.files", change.settings()))
                    : EditorText.tr("change.group", change.name(), change.settings() == 0 ? EditorText.tr("change.group.itself") : count("count.values", change.settings()));
            }).append("\n");
        }
        if (changes.size() > MAX_CHANGES_LISTED) text.append(EditorText.tr("more", changes.size() - MAX_CHANGES_LISTED)).append("\n");
        return text;
    }

    private static Component counts(Change change, String linesKey) {
        if (change.lines() == 0) return count("count.settings", change.settings());
        if (change.settings() == 0) return count(linesKey, change.lines());
        return EditorText.tr("and", count("count.settings", change.settings()), count(linesKey, change.lines()));
    }

    static MutableComponent count(String key, int number) {
        return EditorText.tr(number == 1 ? key + ".one" : key, number);
    }
}
