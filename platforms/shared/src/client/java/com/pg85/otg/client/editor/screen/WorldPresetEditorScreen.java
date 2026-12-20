package com.pg85.otg.client.editor.screen;

import com.pg85.otg.OTG;
import com.pg85.otg.client.editor.data.PresetReloader;
import com.pg85.otg.client.editor.data.WorldPresetYamlIO;
import com.pg85.otg.client.editor.widget.CategoryTabsWidget;
import com.pg85.otg.client.editor.widget.DimensionAccordionCard;
import com.pg85.otg.client.editor.widget.DimensionSlotWidget;
import com.pg85.otg.client.editor.widget.GameRulesListWidget;
import com.pg85.otg.config.dimensions.WorldPresetConfig;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

public class WorldPresetEditorScreen extends Screen {

    private static final Logger LOG = LoggerFactory.getLogger(WorldPresetEditorScreen.class);

    private static final int TAB_METADATA = 0;
    private static final int TAB_OVERWORLD = 1;
    private static final int TAB_NETHER = 2;
    private static final int TAB_END = 3;
    private static final int TAB_DIMENSIONS = 4;
    private static final int TAB_SETTINGS = 5;
    private static final int TAB_GAMERULES = 6;
    private static final int BAR_GAP = 5;

    private static final int DIMENSION_SCROLL_STEP = 20;

    private static final List<String> TAB_NAMES = List.of(
        "Metadata", "Overworld", "Nether", "End", "Dimensions", "Settings", "GameRules"
    );

    private final Path yamlPath;
    private final Screen parent;

    private WorldPresetConfig original;
    private WorldPresetConfig working;
    private boolean dirty;
    private String statusMessage;

    private CategoryTabsWidget tabs;
    private int activeTab = 0;

    private List<String> otgPresetFolders;

    /** Top of the tab content, below however many rows the tabs wrap onto. */
    private int contentTop = 56;

    // Active tab widgets (kept for mouse delegation)
    private DimensionSlotWidget slotWidget;
    private final List<DimensionAccordionCard> dimensionCards = new ArrayList<>();
    private final BitSet expandedDimensions = new BitSet();
    /** Pixels the Dimensions tab is scrolled down; widgets not wholly inside the content area are left out. */
    private int dimensionScroll;
    private int dimensionContentHeight;
    private GameRulesListWidget gameRulesList;
    private final List<EditBox> registeredRuleEditBoxes = new ArrayList<>();

    public WorldPresetEditorScreen(Path yamlPath, Screen parent) {
        super(Component.literal("Edit WorldPreset"));
        this.yamlPath = yamlPath;
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (working == null) {
            original = WorldPresetYamlIO.load(yamlPath);
            if (original == null) {
                original = new WorldPresetConfig();
                original.Version = 1;
            }
            working = original.clone();
        }

        if (otgPresetFolders == null) {
            otgPresetFolders = new ArrayList<>();
            var engine = OTG.getEngine();
            if (engine != null) {
                for (DimensionPreset p : engine.getDimensionPresetLoader().getAllDimensionPresets()) {
                    otgPresetFolders.add(p.getFolderName());
                }
            }
        }

        tabs = new CategoryTabsWidget(10, 24, width - 20, 18);
        tabs.setCategories(TAB_NAMES);
        tabs.setSelectedIndex(activeTab);
        tabs.setOnSelect(idx -> {
            activeTab = idx;
            rebuildWidgets();
        });
        contentTop = Math.max(56, 24 + tabs.getRenderedHeight() + 10);

        int barW = barButtonWidth();
        addRenderableWidget(Button.builder(Component.literal("Save"), b -> save())
            .bounds(10, height - 30, barW, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Revert"), b -> revert())
            .bounds(10 + barW + BAR_GAP, height - 30, barW, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
            .bounds(width - 10 - barW, height - 30, barW, 20).build());

        slotWidget = null;
        dimensionCards.clear();
        gameRulesList = null;
        registeredRuleEditBoxes.clear();

        buildActiveTab();
    }

    private void buildActiveTab() {
        switch (activeTab) {
            case TAB_METADATA   -> buildMetadataTab();
            case TAB_OVERWORLD  -> buildOverworldTab();
            case TAB_NETHER     -> buildNetherTab();
            case TAB_END        -> buildEndTab();
            case TAB_DIMENSIONS -> buildDimensionsTab();
            case TAB_SETTINGS   -> buildSettingsTab();
            case TAB_GAMERULES  -> buildGameRulesTab();
        }
    }

    /** Save, Revert and Back are 80 wide; on narrow screens they share the row with + Add Dimension. */
    private int barButtonWidth() {
        return Math.min(80, (width - 20 - 3 * BAR_GAP) / 4);
    }

    private void buildMetadataTab() {
        int x = 20;
        int y = contentTop;
        int labelW = 110;
        int fieldW = Math.min(300, width - 40 - labelW);

        EditBox displayName = new EditBox(font, x + labelW, y, fieldW, 18, Component.empty());
        displayName.setMaxLength(128);
        displayName.setValue(working.DisplayName == null ? "" : working.DisplayName);
        displayName.setResponder(v -> { working.DisplayName = v; markDirty(); });
        addRenderableWidget(displayName);

        EditBox description = new EditBox(font, x + labelW, y + 24, fieldW, 18, Component.empty());
        description.setMaxLength(512);
        description.setValue(working.Description == null ? "" : working.Description);
        description.setResponder(v -> { working.Description = v; markDirty(); });
        addRenderableWidget(description);

        EditBox modpackName = new EditBox(font, x + labelW, y + 48, fieldW, 18, Component.empty());
        modpackName.setMaxLength(128);
        modpackName.setValue(working.ModpackName == null ? "" : working.ModpackName);
        modpackName.setResponder(v -> { working.ModpackName = v; markDirty(); });
        addRenderableWidget(modpackName);
    }

    private void buildSettingsTab() {
        if (working.Settings == null) working.Settings = new WorldPresetConfig.Settings();
        var settings = working.Settings;

        int x = 20;
        int y = contentTop;

        Button generateStructuresBtn = Button.builder(
            Component.literal((settings.GenerateStructures ? "[✓] " : "[ ] ") + "GenerateStructures"),
            b -> {
                settings.GenerateStructures = !settings.GenerateStructures;
                markDirty();
                rebuildWidgets();
            }
        ).bounds(x, y, 240, 20).build();
        addRenderableWidget(generateStructuresBtn);

        Button bonusChestBtn = Button.builder(
            Component.literal((settings.BonusChest ? "[✓] " : "[ ] ") + "BonusChest"),
            b -> {
                settings.BonusChest = !settings.BonusChest;
                markDirty();
                rebuildWidgets();
            }
        ).bounds(x, y + 24, 240, 20).build();
        addRenderableWidget(bonusChestBtn);
    }

    private void buildOverworldTab() {
        if (working.Overworld == null) {
            working.Overworld = new WorldPresetConfig.OTGOverWorld(null, 0, null, null);
        }
        slotWidget = new DimensionSlotWidget(
            working.Overworld, true, false, otgPresetFolders, this::markDirty, this::rebuildWidgets);
        initSlotWidget();
    }

    private void initSlotWidget() {
        slotWidget.setCompact(slotWidget.contentHeight(false) > contentBottom() - contentTop);
        slotWidget.init(20, contentTop, width - 40, this::addRenderableWidget, this::addRenderableWidget);
    }

    /** Lowest y tab content may use: the Save/Revert/Back row starts 30 above the bottom. */
    private int contentBottom() {
        return height - 36;
    }

    private void buildNetherTab() {
        if (working.Nether == null) {
            working.Nether = new WorldPresetConfig.OTGDimension(null, 0);
        }
        slotWidget = new DimensionSlotWidget(
            working.Nether, false, true, otgPresetFolders, this::markDirty, this::rebuildWidgets);
        initSlotWidget();
    }

    private void buildEndTab() {
        if (working.End == null) {
            working.End = new WorldPresetConfig.OTGDimension(null, 0);
        }
        slotWidget = new DimensionSlotWidget(
            working.End, false, true, otgPresetFolders, this::markDirty, this::rebuildWidgets);
        initSlotWidget();
    }

    private void buildDimensionsTab() {
        if (working.Dimensions == null) working.Dimensions = new ArrayList<>();
        dimensionCards.clear();

        int x = 10;
        List<DimensionAccordionCard> cards = new ArrayList<>();

        for (int i = 0; i < working.Dimensions.size(); i++) {
            final int idx = i;
            var dim = working.Dimensions.get(idx);
            boolean expanded = expandedDimensions.get(idx);

            Runnable onRemove = () -> {
                working.Dimensions.remove(idx);
                expandedDimensions.clear(idx);
                markDirty();
                rebuildWidgets();
            };
            Runnable onOpenGameRules = () -> {
                // Edit on a clone — only commit to dim on Save, so Cancel truly discards changes.
                WorldPresetConfig.GameRules editTarget = dim.GameRules != null
                    ? dim.GameRules.clone()
                    : new WorldPresetConfig.GameRules();
                minecraft.gui.setScreen(new GameRulesEditorScreen(
                    editTarget, this,
                    updated -> {
                        // Only attach to dim if user clicked Save AND something is actually set
                        dim.GameRules = isAnyRuleSet(updated) ? updated : null;
                        markDirty();
                    },
                    "GameRules — " + (dim.isNonOTG()
                        ? (dim.DimensionName != null ? dim.DimensionName : "Non-OTG: " + dim.NonOTGWorldType)
                        : dim.PresetFolderName == null ? "(unset)" : dim.PresetFolderName)
                ));
            };
            Runnable onToggleExpand = () -> {
                expandedDimensions.flip(idx);
                rebuildWidgets();
            };

            cards.add(new DimensionAccordionCard(
                dim, expanded, onRemove, onOpenGameRules, onToggleExpand, otgPresetFolders, this::markDirty, this::rebuildWidgets
            ));
        }

        // A dry run measures the cards, so the scroll can be clamped before the widgets are placed
        int viewH = contentBottom() - contentTop;
        dimensionContentHeight = 0;
        for (var card : cards) {
            card.init(x, 0, width - 20, viewH, b -> {}, e -> {});
            dimensionContentHeight += card.getHeight() + 4;
        }
        dimensionScroll = Math.max(0, Math.min(dimensionScroll, dimensionContentHeight - viewH));

        int y = contentTop - dimensionScroll;
        for (var card : cards) {
            card.init(x, y, width - 20, viewH, this::addIfInContent, this::addIfInContent);
            dimensionCards.add(card);
            y += card.getHeight() + 4;
        }

        int barW = barButtonWidth();
        int addX = 10 + 2 * (barW + BAR_GAP);
        int addW = Math.min(160, width - 10 - barW - BAR_GAP - addX);
        String addLabel = font.width("+ Add Dimension") + 8 <= addW ? "+ Add Dimension" : "+ Add";
        Button addBtn = Button.builder(
            Component.literal(addLabel),
            b -> {
                var newDim = new WorldPresetConfig.OTGDimension(
                    otgPresetFolders.isEmpty() ? null : otgPresetFolders.get(0), 0);
                working.Dimensions.add(newDim);
                dimensionScroll = Integer.MAX_VALUE;
                markDirty();
                rebuildWidgets();
            }
        ).bounds(addX, height - 30, addW, 20).build();
        addRenderableWidget(addBtn);
    }

    private <T extends AbstractWidget> void addIfInContent(T widget) {
        if (widget.getY() >= contentTop && widget.getY() + widget.getHeight() <= contentBottom()) {
            addRenderableWidget(widget);
        }
    }

    private void buildGameRulesTab() {
        if (working.GameRules == null) working.GameRules = new WorldPresetConfig.GameRules();
        // Scroll and filter changes only swap the numeric EditBoxes: a full rebuildWidgets()
        // would recreate the list (losing scroll position and search text) and drop focus.
        gameRulesList = new GameRulesListWidget(10, contentTop, width - 20, height - 40 - contentTop, working.GameRules, this::syncRuleEditBoxes);
        addRenderableWidget(gameRulesList.getSearchEditBox());
        syncRuleEditBoxes();
    }

    private void syncRuleEditBoxes() {
        for (EditBox eb : registeredRuleEditBoxes) removeWidget(eb);
        registeredRuleEditBoxes.clear();
        for (EditBox eb : gameRulesList.collectActiveEditBoxes()) {
            addRenderableWidget(eb);
            registeredRuleEditBoxes.add(eb);
        }
    }

    private void save() {
        if (working == null) return;
        if (WorldPresetYamlIO.save(yamlPath, working)) {
            original = working.clone();
            dirty = false;
            PresetReloader.reload();
            statusMessage = "Saved. Changes visible in Create World GUI next time you open it.";
            LOG.info("Saved WorldPreset: {}", yamlPath.getFileName());
        } else {
            statusMessage = "Save failed — check logs";
        }
    }

    private void revert() {
        working = original.clone();
        dirty = false;
        statusMessage = "Reverted to last saved state";
        rebuildWidgets();
    }

    void markDirty() {
        dirty = true;
    }

    private static boolean isAnyRuleSet(WorldPresetConfig.GameRules rules) {
        if (rules == null) return false;
        try {
            for (var f : WorldPresetConfig.GameRules.class.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (f.get(rules) != null) return true;
            }
        } catch (IllegalAccessException ignored) {}
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mouseX = g.mouseX();
        int mouseY = g.mouseY();
        // Panels with backgrounds first: 26.3 draws in submission order, so their
        // EditBoxes and buttons (registered as screen widgets) must come after them
        switch (activeTab) {
            case TAB_DIMENSIONS -> {
                g.enableScissor(0, contentTop, width, contentBottom());
                for (var card : dimensionCards) card.render(g, mouseX, mouseY);
                g.disableScissor();
                int viewH = contentBottom() - contentTop;
                if (dimensionContentHeight > viewH) {
                    int barH = Math.max(10, viewH * viewH / dimensionContentHeight);
                    int barY = contentTop + (viewH - barH) * dimensionScroll / (dimensionContentHeight - viewH);
                    g.fill(width - 8, contentTop, width - 5, contentBottom(), 0xFF2A2A2A);
                    g.fill(width - 8, barY, width - 5, barY + barH, 0xFF888888);
                }
            }
            case TAB_GAMERULES -> {
                if (gameRulesList != null) gameRulesList.render(g, mouseX, mouseY);
            }
            default -> {}
        }

        super.extractRenderState(g);

        String titleText = "WorldPreset Editor" + (dirty ? "  ●" : "") +
            (working != null && working.DisplayName != null && !working.DisplayName.isBlank()
                ? " — " + working.DisplayName : "");
        g.centeredText(font, titleText, width / 2, 8, 0xFFFFFFFF);

        if (tabs != null) tabs.render(g);

        switch (activeTab) {
            case TAB_METADATA -> {
                int x = 20; int y = contentTop;
                g.text(font, "Display Name:", x, y + 5, 0xFFAAAAAA);
                g.text(font, "Description:",  x, y + 29, 0xFFAAAAAA);
                g.text(font, "Modpack Name:", x, y + 53, 0xFFAAAAAA);
            }
            case TAB_OVERWORLD, TAB_NETHER, TAB_END -> {
                if (slotWidget != null) slotWidget.render(g, mouseX, mouseY);
            }
            case TAB_DIMENSIONS -> {
                if (dimensionCards.isEmpty()) {
                    g.centeredText(font, "No custom dimensions. Click + Add Dimension.",
                        width / 2, contentTop + 24, 0xFF888888);
                }
            }
            default -> {}
        }

        if (statusMessage != null) {
            g.text(font, statusMessage, 10, height - 46, 0xFFAAAA44);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        if (tabs != null && tabs.mouseClicked(mouseX, mouseY)) return true;
        if (activeTab == TAB_GAMERULES && gameRulesList != null) {
            int result = gameRulesList.mouseClickedResult(mouseX, mouseY);
            if (result == 1) {
                markDirty();
                // No rebuild needed — data change in place via reflection
                return true;
            } else if (result == 2) {
                // Scrollbar click — onStructureChanged already triggered rebuild, don't mark dirty
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (activeTab == TAB_GAMERULES && gameRulesList != null && gameRulesList.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (activeTab == TAB_GAMERULES && gameRulesList != null && gameRulesList.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        if (activeTab == TAB_GAMERULES && gameRulesList != null
            && gameRulesList.mouseScrolled(mouseX, mouseY, dy)) {
            return true;
        }
        if (activeTab == TAB_DIMENSIONS && mouseY >= contentTop && mouseY < contentBottom()
            && dimensionContentHeight > contentBottom() - contentTop) {
            dimensionScroll = Math.max(0, dimensionScroll - (int) Math.signum(dy) * DIMENSION_SCROLL_STEP);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, dx, dy);
    }

    @Override
    public void onClose() {
        if (dirty) {
            UnsavedChangesPrompt.confirmLeave(this, "this WorldPreset", () -> minecraft.gui.setScreen(parent));
        } else {
            minecraft.gui.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
