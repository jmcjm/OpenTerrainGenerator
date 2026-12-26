package com.pg85.otg.client.editor.screen;

import com.pg85.otg.client.editor.data.BiomeFileScanner;
import com.pg85.otg.client.editor.widget.EditorText;
import com.pg85.otg.client.editor.widget.ObjectViewport;
import com.pg85.otg.client.editor.widget.TreeListWidget;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.customobject.CustomObject;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

public class BOBrowserScreen extends Screen {

    private static final Logger LOG = LoggerFactory.getLogger(BOBrowserScreen.class);

    private final DimensionPreset preset;
    private final Screen parent;
    private List<String> allObjectPaths = List.of();
    private final TreeListWidget treeList = new TreeListWidget(14);
    private EditBox searchBox;
    private String selectedPath;

    private final ObjectViewport viewport = new ObjectViewport("Select a BO2/BO3/BO4 to preview");
    private final String addLabel;
    private final BiConsumer<String, CustomObject> onAdd;
    private String statusMessage;

    private int viewportX, viewportW, metaY;
    private int leftPanelW;

    public BOBrowserScreen(DimensionPreset preset, Screen parent) {
        this(preset, parent, "OTG Editor — Browse Objects", "Assign to Biome", null);
    }

    /** Chooses an object for one biome; the screen stays open, so that several can be added. */
    public static BOBrowserScreen forBiome(DimensionPreset preset, Screen parent, String biomeName, BiConsumer<String, CustomObject> onAdd) {
        return new BOBrowserScreen(preset, parent, "Add to " + biomeName, "Add to " + biomeName + "...", onAdd);
    }

    private BOBrowserScreen(DimensionPreset preset, Screen parent, String title, String addLabel, BiConsumer<String, CustomObject> onAdd) {
        super(Component.literal(title));
        this.preset = preset;
        this.parent = parent;
        this.addLabel = addLabel;
        this.onAdd = onAdd;
    }

    public void setStatus(String message) {
        statusMessage = message;
    }

    @Override
    protected void init() {
        if (allObjectPaths.isEmpty()) {
            allObjectPaths = scanObjects();
            treeList.buildFromPaths(allObjectPaths);
        }

        // Layout: left 1/3 for tree list, right 2/3 for viewport
        leftPanelW = Math.max(180, width / 3);
        viewportX = leftPanelW;
        viewportW = width - leftPanelW;
        int viewportH = height - 60; // leave room for metadata + bottom buttons
        viewport.setBounds(viewportX, 4, viewportW, viewportH);
        metaY = viewportH + 8;

        String searchText = searchBox == null ? "" : searchBox.getValue();
        searchBox = new EditBox(font, 10, 30, leftPanelW - 20, 16, Component.literal("Search"));
        searchBox.setHint(Component.literal("Search objects..."));
        searchBox.setValue(searchText);
        searchBox.setResponder(treeList::filter);
        addRenderableWidget(searchBox);

        treeList.setBounds(10, 52, leftPanelW - 20, height - 100);
        treeList.setOnSelect(node -> {
            selectedPath = node.fullPath();
            loadSelectedObject(selectedPath);
        });

        addRenderableWidget(Button.builder(Component.literal("Back"), btn -> onClose())
            .bounds(leftPanelW / 2 - 40, height - 30, 80, 20).build());

        int addW = Math.clamp(font.width(addLabel) + 12, 110, Math.max(110, viewportW - 8));
        addRenderableWidget(Button.builder(Component.literal(EditorText.clip(font, addLabel, addW - 8)), btn -> {
            CustomObject object = viewport.getObject();
            if (object == null) return;
            String objectName = objectName(selectedPath);
            if (onAdd != null) {
                onAdd.accept(objectName, object);
            } else {
                minecraft.gui.setScreen(new BiomeSelectDialog(preset, this, biomeName -> assignObjectToBiome(objectName, biomeName)));
            }
        }).bounds(viewportX, height - 30, addW, 20).build());
    }

    private List<String> scanObjects() {
        Path objectsDir = preset.getFolder().resolve(Constants.OBJECTS_FOLDER);
        if (!Files.isDirectory(objectsDir)) {
            objectsDir = preset.getFolder().resolve(Constants.LEGACY_WORLD_OBJECTS_FOLDER);
        }
        if (!Files.isDirectory(objectsDir)) return List.of();

        try (var walk = Files.walk(objectsDir)) {
            final Path root = objectsDir;
            return walk.filter(Files::isRegularFile)
                .filter(p -> {
                    String name = p.getFileName().toString().toLowerCase();
                    return name.endsWith(".bo3") || name.endsWith(".bo4") || name.endsWith(".bo2");
                })
                .map(p -> root.relativize(p).toString())
                .sorted()
                .collect(Collectors.toList());
        } catch (IOException e) {
            LOG.error("Failed to scan Objects folder", e);
            return List.of();
        }
    }

    private void loadSelectedObject(String path) {
        if (path == null || path.isBlank()) return;
        statusMessage = null;
        viewport.show(objectName(path), preset.getFolderName());
    }

    private static String objectName(String path) {
        String fileName = path.substring(Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\')) + 1);
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(0, dot) : fileName;
    }

    private void assignObjectToBiome(String objectName, String biomeName) {
        BiomeFileScanner.BiomeEntry entry = BiomeFileScanner.scan(preset.getFolder()).stream()
            .filter(e -> e.name().equals(biomeName))
            .findFirst().orElse(null);
        if (entry == null) {
            statusMessage = "Biome not found: " + biomeName;
            return;
        }
        try {
            List<String> lines = Files.readAllLines(entry.path());
            lines.add("CustomObject(" + objectName + ")");
            Files.write(entry.path(), lines);
            statusMessage = "Assigned " + objectName + " to " + biomeName;
        } catch (IOException e) {
            statusMessage = "Failed: " + e.getMessage();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        // Left panel first: 26.3 draws in submission order, so the search box and
        // Back button must come after its translucent background
        graphics.fill(0, 0, leftPanelW, height, 0xCC000000);

        treeList.render(graphics);

        graphics.fill(leftPanelW - 1, 0, leftPanelW, height, 0xFF333333);

        super.extractRenderState(graphics);

        graphics.centeredText(font, EditorText.clip(font, title.getString(), leftPanelW - 8), leftPanelW / 2, 5, 0xFFFFFFFF);

        int fileCount = treeList.getTotalFileCount();
        graphics.text(font, fileCount + " objects found", 10, 20, 0xFF888888);

        viewport.render(graphics);

        String meta = statusMessage != null ? statusMessage : viewport.getDescription();
        if (meta != null) {
            graphics.text(font, EditorText.clip(font, meta, viewportW - 12), viewportX + 6, metaY,
                statusMessage != null ? 0xFFAAAA44 : 0xFFCCCCCC);
        }

        if (selectedPath != null) {
            graphics.text(font, EditorText.clip(font, selectedPath, leftPanelW - 20), 10, height - 50, 0xFF66CC66);
        }
    }

    private boolean isInLeftPanel(double mouseX, double mouseY) {
        return mouseX >= 0 && mouseX < leftPanelW
            && mouseY >= 0 && mouseY < height;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        if (isInLeftPanel(mouseX, mouseY)) {
            if (treeList.mouseClicked(mouseX, mouseY)) return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaH, double deltaV) {
        if (viewport.mouseScrolled(mouseX, mouseY, deltaV)) return true;
        if (isInLeftPanel(mouseX, mouseY)) {
            if (treeList.mouseScrolled(mouseX, mouseY, deltaV)) return true;
        }
        return super.mouseScrolled(mouseX, mouseY, deltaH, deltaV);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (viewport.mouseDragged(mouseX, mouseY, dragX, dragY)) return true;
        if (isInLeftPanel(mouseX, mouseY)) {
            if (treeList.mouseDragged(mouseX, mouseY)) return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (treeList.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        viewport.release();
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
