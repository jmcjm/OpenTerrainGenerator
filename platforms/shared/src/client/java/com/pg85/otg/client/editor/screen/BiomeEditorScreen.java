package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.data.*;
import com.pg85.otg.client.editor.widget.ButtonRows;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.PreviewButtons;
import com.pg85.otg.client.editor.widget.PropertyGridMode;
import com.pg85.otg.client.editor.widget.PropertyGridWidget;
import com.pg85.otg.client.editor.widget.ScrollableListWidget;
import com.pg85.otg.client.preview.PreviewScreen;
import com.pg85.otg.client.preview.biome.BiomePreviewView;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

public class BiomeEditorScreen extends Screen {

    private static final Logger LOG = LoggerFactory.getLogger(BiomeEditorScreen.class);
    private static final int LEFT_PANEL_WIDTH = 160;
    /** Below this the property grid has no room beside the biome list, so the two take turns. */
    private static final int MIN_GRID_WIDTH = 200;

    private final DimensionPreset preset;
    private final int hubPresetIndex;

    private List<BiomeFileScanner.BiomeEntry> biomeEntries = List.of();
    private final ScrollableListWidget biomeList = new ScrollableListWidget(16);
    private List<BiomeFileScanner.BiomeEntry> filteredBiomeEntries = List.of();
    private List<String> filteredBiomeNames = List.of();
    /** The biome is kept by its file, not by its row: the search filter moves rows around. */
    private Path selectedBiomePath;
    private String searchText = "";
    private boolean confirmingDelete = false;

    private final PropertyGridWidget propertyGrid = new PropertyGridWidget(PropertyGridMode.BIOME_EDITOR,
        this::addRenderableWidget, this::removeWidget);
    private List<PropertyValue> properties = List.of();
    private List<ResourceEntry> resourceEntries = List.of();
    private List<String> savedResourceLines = List.of();
    private Path currentBiomePath;
    private Map<String, PropertyDefinition> biomeDefinitions;

    private String errorMessage;
    private String statusMessage;

    private int barRows = 1;
    /** Narrow screens show the biome list or the property grid, not both; this picks the list. */
    private boolean showBiomeList = true;

    public BiomeEditorScreen(DimensionPreset preset, int hubPresetIndex) {
        super(Component.literal("OTG Editor — Biome Editor — " +
            (preset != null ? preset.getFolderName() : "?")));
        this.preset = preset;
        this.hubPresetIndex = hubPresetIndex;
    }

    @Override
    protected void init() {
        if (preset == null) {
            errorMessage = "No preset selected";
            return;
        }

        if (biomeDefinitions == null) {
            biomeDefinitions = PropertyExtractor.extractBiomeDefinitions();
        }

        if (biomeEntries.isEmpty()) {
            biomeEntries = BiomeFileScanner.scan(preset.getFolder());
            updateFilteredBiomes("");
        }

        // Only load from disk when no biome is loaded yet: init() runs again on every resize and
        // on return from the biome preview or the resource queue, and reloading drops unsaved edits.
        if (properties.isEmpty() && selectedBiomePath != null) {
            loadBiome();
        }

        // The bar first: its row count decides how tall the list and the grid can be
        initBottomBar();
        initBiomeList();
        initPropertyGrid();
    }

    private boolean isNarrow() {
        return width - LEFT_PANEL_WIDTH - 8 < MIN_GRID_WIDTH;
    }

    private boolean showsBiomeList() {
        return !isNarrow() || showBiomeList || properties.isEmpty();
    }

    private boolean showsGrid() {
        return !isNarrow() || !showsBiomeList();
    }

    /** Width of the biome list panel: the whole screen when it takes turns with the grid. */
    private int listPanelWidth() {
        return isNarrow() ? width : LEFT_PANEL_WIDTH;
    }

    private void initBiomeList() {
        biomeList.hide();
        if (!showsBiomeList()) return;
        int panelW = listPanelWidth();
        EditBox biomeSearchBox = new EditBox(font, 6, 26, panelW - 12, 16, Component.literal("Search"));
        biomeSearchBox.setHint(Component.literal("Search biomes..."));
        biomeSearchBox.setValue(searchText);
        biomeSearchBox.setResponder(this::updateFilteredBiomes);
        addRenderableWidget(biomeSearchBox);

        biomeList.setBounds(4, 46, panelW - 8, height - 120 - extraBarHeight());
        biomeList.setItems(filteredBiomeNames);
        biomeList.setSelectedIndex(selectedFilteredIndex());
        biomeList.setOnSelect(this::onBiomeSelected);

        int btnY = height - 68 - extraBarHeight();
        addRenderableWidget(Button.builder(Component.literal("New"), btn -> newBiome())
            .bounds(4, btnY, 48, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Clone"), btn -> cloneBiome())
            .bounds(56, btnY, 48, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Delete"), btn -> deleteBiome())
            .bounds(108, btnY, 48, 16).build());
    }

    private void initPropertyGrid() {
        propertyGrid.hide();
        if (!showsGrid() || properties.isEmpty()) return;
        int gridX = isNarrow() ? 4 : LEFT_PANEL_WIDTH + 4;
        int gridW = width - gridX - 4;
        int gridH = height - 70 - extraBarHeight();
        propertyGrid.init(font, gridX, 14, gridW, gridH, properties);
    }

    private void initBottomBar() {
        int btnBarY = height - 30;
        Button saveButton = Button.builder(Component.literal("Save"), btn -> save())
            .size(50, 20).build();
        Button biomePreviewButton = PreviewButtons.biome(btn -> {
            BiomeFileScanner.BiomeEntry selected = selectedEntry();
            if (!properties.isEmpty() && selected != null) {
                openBiomePreview(selected);
            }
        }).build();
        Button objectsButton = Button.builder(Component.literal("Objects"), btn -> {
            BiomeFileScanner.BiomeEntry selected = selectedEntry();
            if (selected != null) {
                minecraft.gui.setScreen(new BiomeObjectsScreen(this, preset, selected, resourceEntries, updated -> {
                    resourceEntries = updated;
                    statusMessage = null;
                }));
            }
        }).size(60, 20)
            .tooltip(Tooltip.create(Component.literal("The BO2, BO3 and BO4 objects of the selected biome: look at them, add and remove them.")))
            .build();
        Button worldPreviewButton = PreviewButtons.world(btn ->
            minecraft.gui.setScreen(new PreviewScreen(this, preset.getFolderName()))).build();
        Button resourcesButton = Button.builder(
            Component.literal("Resources (" + resourceEntries.stream().filter(e -> !e.isDeleted()).count() + ")"),
            btn -> {
                if (selectedBiomePath != null) {
                    minecraft.gui.setScreen(new ResourceQueueScreen(this, resourceEntries, updated -> {
                        resourceEntries = updated;
                        statusMessage = null;
                    }));
                }
            }
        ).size(90, 20).build();
        List<Button> bar = new ArrayList<>(List.of(saveButton, biomePreviewButton, objectsButton, resourcesButton, worldPreviewButton));
        if (isNarrow() && !properties.isEmpty()) {
            bar.add(Button.builder(Component.literal(showsBiomeList() ? "Properties \u25B6" : "\u25C0 Biomes"), btn -> {
                showBiomeList = !showBiomeList;
                rebuildWidgets();
            }).size(70, 20).build());
        }
        boolean biomeLoaded = selectedBiomePath != null && !properties.isEmpty();
        biomePreviewButton.active = objectsButton.active = resourcesButton.active = saveButton.active = biomeLoaded;
        barRows = ButtonRows.place(bar, isNarrow() ? 4 : LEFT_PANEL_WIDTH + 4, btnBarY, width - 54 - ButtonRows.GAP);
        bar.forEach(this::addRenderableWidget);
        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> onClose())
            .bounds(width - 54, btnBarY, 50, 20).build());
    }

    /** Height the bottom bar takes beyond its usual single row. */
    private int extraBarHeight() {
        return (barRows - 1) * ButtonRows.ROW_STEP;
    }

    private BiomeFileScanner.BiomeEntry selectedEntry() {
        if (selectedBiomePath == null) return null;
        return biomeEntries.stream().filter(e -> e.path().equals(selectedBiomePath)).findFirst().orElse(null);
    }

    /** Row of the selected biome in the filtered list, or -1 when the filter hides it. */
    private int selectedFilteredIndex() {
        for (int i = 0; i < filteredBiomeEntries.size(); i++) {
            if (filteredBiomeEntries.get(i).path().equals(selectedBiomePath)) return i;
        }
        return -1;
    }

    private void updateFilteredBiomes(String filter) {
        boolean searchChanged = !filter.equals(searchText);
        searchText = filter;
        List<BiomeFileScanner.BiomeEntry> filtered;
        if (filter.isBlank()) {
            filtered = new ArrayList<>(biomeEntries);
        } else {
            String lower = filter.toLowerCase();
            filtered = biomeEntries.stream()
                .filter(e -> e.name().toLowerCase().contains(lower))
                .collect(Collectors.toList());
        }
        filteredBiomeEntries = filtered;
        filteredBiomeNames = filtered.stream().map(BiomeFileScanner.BiomeEntry::name).collect(Collectors.toList());
        biomeList.setItems(filteredBiomeNames);
        biomeList.setSelectedIndex(selectedFilteredIndex());
        if (searchChanged) biomeList.reveal(0);
    }

    private void onBiomeSelected(int index) {
        if (index < 0 || index >= filteredBiomeEntries.size()) return;
        if (blockedByUnsavedChanges("switching biomes")) {
            biomeList.setSelectedIndex(selectedFilteredIndex());
            return;
        }
        confirmingDelete = false;
        selectedBiomePath = filteredBiomeEntries.get(index).path();
        properties = List.of();
        showBiomeList = false;
        rebuildWidgets();
    }

    private void loadBiome() {
        BiomeFileScanner.BiomeEntry entry = selectedEntry();
        if (entry == null) return;
        currentBiomePath = entry.path();
        ConfigLoader.LoadResult result = ConfigLoader.load(currentBiomePath, biomeDefinitions);
        if (result == null) {
            errorMessage = "Failed to load " + entry.name();
            properties = List.of();
            return;
        }

        properties = result.properties();
        resourceEntries = result.resourceQueueLines().stream()
            .map(ResourceEntry::new)
            .collect(Collectors.toList());
        savedResourceLines = resourceLines();
        errorMessage = null;
        statusMessage = null;
    }

    private void openBiomePreview(BiomeFileScanner.BiomeEntry biome) {
        try {
            List<String> lines = ConfigWriter.linesWithResources(Files.readAllLines(biome.path()), withGroupOverrides().values(), resourceEntries);
            minecraft.gui.setScreen(new BiomeTerrainPreviewScreen(this,
                new BiomePreviewView.EditedBiome(preset, biome.path(), biome.name(), lines)));
        } catch (IOException e) {
            LOG.error("Failed to read biome {}", biome.path(), e);
            statusMessage = "Failed to read " + biome.name();
        }
    }

    /** The values Save writes: a biome group can override some of those in the grid. */
    private OverrideResolver.Resolution withGroupOverrides() {
        var overrides = GroupOverrideStore.load(preset.getFolder());
        Path iniPath = WorldSettingsScreen.resolveConfigPath(preset.getFolder());
        List<String> iniLines;
        try {
            iniLines = java.nio.file.Files.readAllLines(iniPath);
        } catch (java.io.IOException e) {
            LOG.warn("Failed to read config for group overrides: {}", iniPath, e);
            iniLines = List.of();
        }
        var groups = BiomeGroupParser.parse(iniLines);

        BiomeFileScanner.BiomeEntry selected = selectedEntry();
        String biomeName = selected != null ? selected.name() : null;

        if (biomeName == null || groups.isEmpty() || overrides.isEmpty()) {
            return new OverrideResolver.Resolution(properties, Map.of());
        }
        return OverrideResolver.resolve(properties, biomeName, groups, overrides, biomeDefinitions);
    }

    private void save() {
        confirmingDelete = false;
        if (currentBiomePath == null || properties.isEmpty()) return;

        OverrideResolver.Resolution resolution = withGroupOverrides();
        List<PropertyValue> toWrite = resolution.values();
        Map<String, String> changedBy = resolution.changedBy();
        boolean success = ConfigWriter.saveWithResources(currentBiomePath, toWrite, resourceEntries);
        if (success) {
            List<String> replacedEdits = new ArrayList<>();
            for (int i = 0; i < properties.size(); i++) {
                PropertyValue shown = properties.get(i);
                String groupsName = changedBy.get(shown.getDefinition().name());
                if (groupsName == null) continue;
                if (shown.isDirty()) replacedEdits.add(shown.getDefinition().name() + " (" + groupsName + ")");
                shown.setValue(toWrite.get(i).getValue());
            }
            properties.forEach(PropertyValue::clearDirty);
            if (propertyGrid.isVisible()) propertyGrid.refreshValues();
            PresetReloader.reload();
            resourceEntries = ConfigLoader.loadResources(currentBiomePath);
            savedResourceLines = resourceLines();
            statusMessage = replacedEdits.isEmpty()
                ? "Saved!"
                : "Saved! Group override replaced " + String.join(", ", replacedEdits);
        } else {
            statusMessage = "Save failed!";
        }
    }

    private boolean hasUnsavedChanges() {
        return properties.stream().anyMatch(PropertyValue::isDirty) || !resourceLines().equals(savedResourceLines);
    }

    private List<String> resourceLines() {
        return resourceEntries.stream().filter(e -> !e.isDeleted()).map(ResourceEntry::getLine).toList();
    }

    /** Refuses an action that would load another biome while this one has unsaved changes. */
    private boolean blockedByUnsavedChanges(String action) {
        if (!hasUnsavedChanges()) return false;
        statusMessage = "Unsaved changes! Save before " + action + ".";
        return true;
    }

    private void newBiome() {
        confirmingDelete = false;
        if (blockedByUnsavedChanges("creating a biome")) return;
        String name = "NewBiome";
        Path biomesDir = BiomeFileScanner.getBiomesDirectory(preset.getFolder());
        Path newPath = biomesDir.resolve(name + ".bc");
        int counter = 1;
        while (Files.exists(newPath)) {
            name = "NewBiome" + counter++;
            newPath = biomesDir.resolve(name + ".bc");
        }

        if (ConfigWriter.createFromDefaults(newPath, biomeDefinitions)) {
            showNewBiome(newPath);
        }
    }

    private void showNewBiome(Path path) {
        biomeEntries = BiomeFileScanner.scan(preset.getFolder());
        selectedBiomePath = path;
        updateFilteredBiomes(searchText);
        if (selectedFilteredIndex() < 0) updateFilteredBiomes("");
        properties = List.of();
        showBiomeList = false;
        rebuildWidgets();
        biomeList.reveal(selectedFilteredIndex());
    }

    private void cloneBiome() {
        confirmingDelete = false;
        BiomeFileScanner.BiomeEntry source = selectedEntry();
        if (source == null) return;
        if (blockedByUnsavedChanges("cloning")) return;
        String sourceName = source.name();

        String cloneName = sourceName + "_copy";
        Path biomesDir = BiomeFileScanner.getBiomesDirectory(preset.getFolder());
        Path clonePath = biomesDir.resolve(cloneName + ".bc");
        int counter = 1;
        while (Files.exists(clonePath)) {
            cloneName = sourceName + "_copy" + counter++;
            clonePath = biomesDir.resolve(cloneName + ".bc");
        }

        try {
            Files.copy(source.path(), clonePath);
            showNewBiome(clonePath);
        } catch (IOException e) {
            LOG.error("Failed to clone biome", e);
            statusMessage = "Clone failed!";
        }
    }

    private void deleteBiome() {
        BiomeFileScanner.BiomeEntry entry = selectedEntry();
        if (entry == null) return;
        if (!confirmingDelete) {
            confirmingDelete = true;
            statusMessage = "Click Delete again to confirm";
            return;
        }
        confirmingDelete = false;
        int row = selectedFilteredIndex();

        try {
            Files.deleteIfExists(entry.path());
            biomeEntries = BiomeFileScanner.scan(preset.getFolder());
            updateFilteredBiomes(searchText);
            // The next biome in the list takes the deleted one's place
            selectedBiomePath = row >= 0 && !filteredBiomeEntries.isEmpty()
                ? filteredBiomeEntries.get(Math.min(row, filteredBiomeEntries.size() - 1)).path() : null;
            properties = List.of();
            resourceEntries = List.of();
            savedResourceLines = List.of();
            currentBiomePath = null;
            rebuildWidgets();
        } catch (IOException e) {
            LOG.error("Failed to delete biome", e);
            statusMessage = "Delete failed!";
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();
        // Panels first: 26.3 draws in submission order, so the widgets must come after them
        if (!isNarrow()) {
            graphics.fill(LEFT_PANEL_WIDTH, 0, LEFT_PANEL_WIDTH + 1, height, 0xFF333333);
        }

        biomeList.render(graphics);
        propertyGrid.render(graphics, mouseX, mouseY);

        super.extractRenderState(graphics);

        graphics.centeredText(font, title, width / 2, 3, 0xFFFFFFFF);
        if (biomeList.isVisible()) {
            graphics.text(font, "Biomes (" + biomeEntries.size() + ")", 6, 16, 0xFF888888);
        }

        if (propertyGrid.isVisible()) {
            propertyGrid.renderOverlay(graphics, mouseX, mouseY);
        } else if (selectedBiomePath == null && !isNarrow()) {
            graphics.centeredText(font, "Select a biome to edit",
                LEFT_PANEL_WIDTH + (width - LEFT_PANEL_WIDTH) / 2, height / 2, 0xFF666666);
        }

        // One line between the grid and the buttons: the newest message wins over the resource count
        int lineY = height - 48 - extraBarHeight();
        int lineX = isNarrow() ? 4 : LEFT_PANEL_WIDTH + 4;
        String unsaved = hasUnsavedChanges() ? "\u25CF Unsaved" : null;
        int lineW = width - lineX - 4 - (unsaved != null ? font.width(unsaved) + 8 : 0);
        if (statusMessage != null) {
            graphics.text(font, EditorText.clip(font, statusMessage, lineW), lineX, lineY, 0xFFAAAA44);
        } else if (errorMessage != null) {
            graphics.text(font, EditorText.clip(font, errorMessage, lineW), lineX, lineY, 0xFFFF4444);
        } else if (!resourceEntries.isEmpty() && selectedBiomePath != null) {
            long count = resourceEntries.stream().filter(e -> !e.isDeleted()).count();
            graphics.text(font, "Resources: " + count, lineX, lineY, 0xFF888888);
        }

        if (unsaved != null) {
            graphics.text(font, unsaved, width - 4 - font.width(unsaved), lineY, 0xFFAA8844);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        if (biomeList.mouseClicked(mouseX, mouseY)) return true;
        if (propertyGrid.mouseClicked(mouseX, mouseY)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaH, double deltaV) {
        if (biomeList.mouseScrolled(mouseX, mouseY, deltaV)) return true;
        if (propertyGrid.mouseScrolled(mouseX, mouseY, deltaV)) return true;
        return super.mouseScrolled(mouseX, mouseY, deltaH, deltaV);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (biomeList.mouseDragged(mouseX, mouseY)) return true;
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (biomeList.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Runnable leave = () -> minecraft.gui.setScreen(new EditorHubScreen(hubPresetIndex));
        if (hasUnsavedChanges()) {
            UnsavedChangesPrompt.confirmLeave(this, "this biome", leave);
        } else {
            leave.run();
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
