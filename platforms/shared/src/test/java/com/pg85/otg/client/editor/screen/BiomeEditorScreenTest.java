package com.pg85.otg.client.editor.screen;

import com.pg85.otg.OTG;
import com.pg85.otg.OTGEngine;
import com.pg85.otg.client.editor.data.BiomeFileScanner;
import com.pg85.otg.client.editor.data.ResourceEntry;
import com.pg85.otg.client.editor.widget.BiomeObjectsPanel;
import com.pg85.otg.config.preset.DimensionPresetConfig;
import com.pg85.otg.config.io.SimpleSettingsMap;
import com.pg85.otg.customobject.CustomObjectManager;
import com.pg85.otg.customobject.config.CustomObjectResourcesManager;
import com.pg85.otg.presets.DimensionPreset;
import com.pg85.otg.shared.materials.SharedMaterialReader;
import com.pg85.otg.shared.materials.SharedMaterials;
import com.pg85.otg.test.engine.TestOTGEngine;
import com.pg85.otg.util.OTGMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeEditorScreenTest {

    private static final int LIST_TOP = 46;
    private static final int ROW_HEIGHT = 16;

    private Object engineBefore;

    private static class FakeClient extends Minecraft {
        private FakeClient() { super(null); }
        @Override public void onTextInputFocusChange(GuiEventListener widget, boolean focused) {}
    }

    // A screen only needs the font and the last input type of the client here, which cannot start without a window
    @BeforeEach
    void fakeClient(@TempDir Path otgRoot) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Minecraft client = (Minecraft) ((Unsafe) unsafeField.get(null)).allocateInstance(FakeClient.class);
        set(Minecraft.class, client, "font", new Font(null) {
            @Override public int width(String text) { return 6 * text.length(); }
            @Override public String plainSubstrByWidth(String text, int width) { return text; }
        });
        set(Minecraft.class, client, "lastInputType", InputType.MOUSE);
        set(Minecraft.class, null, "instance", client);
        engineBefore = set(OTG.class, null, "Engine", new TestOTGEngine(otgRoot));
    }

    @AfterEach
    void removeClient() throws Exception {
        set(Minecraft.class, null, "instance", null);
        set(OTG.class, null, "Engine", engineBefore);
    }

    private static Object set(Class<?> owner, Object target, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object before = field.get(target);
        field.set(target, value);
        return before;
    }

    private static BiomeEditorScreen open(Path dir) {
        var config = new DimensionPresetConfig(dir, new SimpleSettingsMap("Test", dir.resolve("DimensionPresetConfig.ini")), new ArrayList<>());
        var screen = new BiomeEditorScreen(new DimensionPreset(dir, config, new ArrayList<>(), new ArrayList<>()), 0);
        screen.resize(800, 400);
        return screen;
    }

    private static void click(BiomeEditorScreen screen, int x, int y) {
        screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0)), false);
    }

    private static void type(BiomeEditorScreen screen, String text) {
        text.chars().forEach(c -> screen.charTyped(new CharacterEvent(c)));
    }

    private static void clickRow(BiomeEditorScreen screen, int row) {
        click(screen, 20, LIST_TOP + row * ROW_HEIGHT + 4);
    }

    private static void press(BiomeEditorScreen screen, String label) {
        screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
            .filter(button -> button.getMessage().getString().equals(label)).findFirst().orElseThrow().onPress(null);
    }

    // Clone names its copy after the selected biome, so the file tells which biome a click has hit
    @Test
    void listStaysWhereItIsWhenABiomeIsSelectedAndTheWindowResized(@TempDir Path dir) throws Exception {
        Path biomes = Files.createDirectories(dir.resolve("Biomes"));
        for (int i = 0; i < 100; i++) Files.write(biomes.resolve("Biome%02d.bc".formatted(i)), List.of("BiomeHeight: 0.1"));
        var screen = open(dir);

        screen.mouseScrolled(20, 100, 0, -40);
        clickRow(screen, 3);
        clickRow(screen, 4);
        press(screen, "Clone");
        assertTrue(Files.exists(biomes.resolve("Biome44_copy.bc")));

        screen.resize(900, 420);
        clickRow(screen, 2);
        press(screen, "Clone");
        assertTrue(Files.exists(biomes.resolve("Biome42_copy.bc")));

        // The new biome comes last, far below the rows on screen; 420 - 120 leaves 18 rows, of which it takes the last
        press(screen, "New");
        press(screen, "Clone");
        clickRow(screen, 17);
        press(screen, "Clone");
        assertTrue(Files.exists(biomes.resolve("NewBiome_copy_copy.bc")));
    }

    @Test
    void searchThatHidesTheSelectedObjectTakesItFromRemove(@TempDir Path dir) throws Exception {
        set(OTGEngine.class, OTG.getEngine(), "customObjectManager", new CustomObjectManager(false, dir, dir, new CustomObjectResourcesManager()));
        var config = new DimensionPresetConfig(dir, new SimpleSettingsMap("Test", dir.resolve("DimensionPresetConfig.ini")), new ArrayList<>());
        var preset = new DimensionPreset(dir, config, new ArrayList<>(), new ArrayList<>());
        List<List<ResourceEntry>> changes = new ArrayList<>();
        var panel = new BiomeObjectsPanel(preset, new BiomeFileScanner.BiomeEntry("Plains", dir.resolve("Plains.bc")),
            List.of(new ResourceEntry("CustomObject(Rock,Bush)")), changes::add);
        List<AbstractWidget> widgets = new ArrayList<>();
        panel.init(widgets::add, 0, 0, 600, 300);
        Button remove = widgets.stream().filter(w -> w.getMessage().getString().equals("Remove")).map(Button.class::cast).findFirst().orElseThrow();
        EditBox search = widgets.stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();

        panel.mouseClicked(20, 31 + 14 + 4);
        assertTrue(remove.active);
        search.setValue("bush");
        assertFalse(remove.active);
        remove.onPress(null);
        assertEquals(List.of(), changes);

        panel.mouseClicked(20, 31 + 14 + 4);
        remove.onPress(null);
        assertEquals(List.of("CustomObject(Rock)"), changes.getFirst().stream().map(ResourceEntry::getLine).toList());
    }

    // OTG writes the file anew on the reload after a save, Sapling lines last. The next save starts from those lines.
    @Test
    void everySaveStartsFromTheLinesTheReloadWrote() throws Exception {
        OTGMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
        Path folder = OTG.getEngine().getOTGRootFolder().resolve("DimensionPresets/Test");
        Path biome = Files.createDirectories(folder.resolve("Biomes")).resolve("Plains.bc");
        Files.writeString(folder.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\nSettingsMode: WriteWithoutComments\n");
        Files.write(biome, List.of("ConfigVersion: 3", "CustomObject(A, B)", "Sapling(Oak, T, 50)", "CustomObject(C, D)"));
        var screen = open(folder);
        clickRow(screen, 0);

        Field field = BiomeEditorScreen.class.getDeclaredField("resourceEntries");
        field.setAccessible(true);
        @SuppressWarnings("unchecked") var entries = new ArrayList<>((List<ResourceEntry>) field.get(screen));
        entries.add(1, ResourceEntry.added("CustomObject(New0, X)"));
        entries.add(3, ResourceEntry.added("CustomObject(New1, X)"));
        field.set(screen, entries);
        press(screen, "Save");
        @SuppressWarnings("unchecked") var written = new ArrayList<>((List<ResourceEntry>) field.get(screen));
        written.stream().filter(e -> e.getLine().contains("New0")).findFirst().orElseThrow().setLine("CustomObject(Edited, X)");
        field.set(screen, written);
        press(screen, "Save");

        assertEquals(List.of("CustomObject(A,B)", "CustomObject(Edited,X)", "CustomObject(New1,X)", "CustomObject(C,D)", "Sapling(Oak,T,50.0)"),
            Files.readAllLines(biome).stream().filter(line -> line.matches("(CustomObject|Sapling)\\(.*")).toList());
    }

    @Test
    void valueTypedAfterASearchGoesToThePropertyShown(@TempDir Path dir) throws Exception {
        Path biome = Files.createDirectories(dir.resolve("Biomes")).resolve("Plains.bc");
        Files.write(biome, List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.3", "Volatility1: 1.0"));
        var screen = open(dir);
        clickRow(screen, 0);

        EditBox search = screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
            .filter(box -> box.getMessage().getString().equals("Search properties...")).findFirst().orElseThrow();
        click(screen, search.getX() + 5, search.getY() + 5);
        type(screen, "Volatility1");
        int firstRow = search.getY() + 30;
        click(screen, 450, firstRow);
        type(screen, "9");
        press(screen, "Save");

        assertEquals(List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.3", "Volatility1: 1.09"), Files.readAllLines(biome));
    }
}
