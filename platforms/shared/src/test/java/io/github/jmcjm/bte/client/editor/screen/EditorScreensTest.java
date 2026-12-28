package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.DimensionPresetOperations;
import io.github.jmcjm.bte.client.editor.data.DimensionPresetTemplates;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.data.PresetWorkspace;
import io.github.jmcjm.bte.client.editor.data.ResourceEntry;
import io.github.jmcjm.bte.client.editor.data.WorldPresetFileScanner;
import io.github.jmcjm.bte.client.editor.widget.BiomeView;
import io.github.jmcjm.bte.client.editor.widget.ObjectView;
import io.github.jmcjm.bte.client.editor.widget.RowList;
import io.github.jmcjm.bte.client.editor.widget.TextButton;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditorScreensTest {

    /** What a text with some narrow letters needs less. */
    private static final int MAX_NARROW_LETTERS = 12;
    private static final String LONG_NAME = "A preset with a name that is much longer than anybody would expect";

    @RegisterExtension
    final FakeClient client = new FakeClient();

    private Path biomes;

    @BeforeEach
    void makePresets() throws Exception {
        Path preset = client.bteRoot.resolve("DimensionPresets/Test");
        biomes = Files.createDirectories(preset.resolve("Biomes"));
        Files.createDirectories(preset.resolve("Objects/Trees"));
        for (int i = 0; i < 40; i++) Files.writeString(preset.resolve("Objects/Trees/Tree%02d.bo3".formatted(i)), "");
        for (int i = 0; i < 100; i++) {
            Files.write(biomes.resolve("Biome%02d.bc".formatted(i)), List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.3", "Volatility1: 1.0",
                "CustomObject(Tree01,Tree02)", "Ore(COAL_ORE,10,5,100,0,60,STONE)"));
        }
        List<String> config = new ArrayList<>(List.of("ConfigVersion: 3", "SettingsMode: WriteDisable", "WaterLevelMax: 63", "DisplayName: " + LONG_NAME, "Author: Somebody", "Description: " + "Many words. ".repeat(40)));
        for (int i = 0; i < 20; i++) config.add("BiomeGroup(Group%d, 1, 98, Biome0%d, Biome1%d)".formatted(i, i % 10, i % 10));
        Files.write(preset.resolve("DimensionPresetConfig.ini"), config);
        Files.writeString(preset.resolve(".btstudio.json"), """
            {"groups": {"Group0": {"BiomeTags": {"value": "hot", "override": true, "merge": true, "opv": false},
                "BiomeHeight": {"value": "0.1", "override": true, "merge": false, "opv": false}}}}""");
        Path worlds = Files.createDirectories(client.bteRoot.resolve("WorldPresets"));
        for (int i = 0; i < 12; i++) {
            Files.writeString(worlds.resolve("world%d.yaml".formatted(i)), """
                Version: 1
                DisplayName: "%s %d"
                Overworld:
                  PresetFolderName: "Test"
                Dimensions:
                  - PresetFolderName: "Test"
                  - DimensionName: "Other"
                    NonOTGWorldType: "flat"
                """.formatted(LONG_NAME, i));
        }
        BTE.getEngine().getDimensionPresetLoader().loadDimensionPresetsFromDisk();
    }

    private static DimensionPreset preset() {
        return BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByFolderName("Test");
    }

    private WorldPresetScreen world(Screen parent) {
        var entry = WorldPresetFileScanner.scan(client.bteRoot).getFirst();
        return new WorldPresetScreen(parent, entry.path(), entry.config());
    }

    private static Stream<GuiEventListener> widgets(ContainerEventHandler container) {
        return container.children().stream().map(GuiEventListener.class::cast)
            .flatMap(child -> child instanceof ContainerEventHandler inner ? Stream.concat(Stream.of(child), widgets(inner)) : Stream.of(child));
    }

    private static Button button(Screen screen, String label) {
        return widgets(screen).filter(Button.class::isInstance).map(Button.class::cast)
            .filter(button -> button.isVisible() && button.getMessage().getString().equals(label)).findFirst()
            .orElseThrow(() -> new AssertionError("no button " + label));
    }

    private static void press(Screen screen, String label) {
        Button button = button(screen, label);
        assertTrue(button.active, label);
        button.onPress(null);
    }

    private static void click(Screen screen, double x, double y) {
        screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0)), false);
        screen.mouseReleased(new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0)));
    }

    private static void type(Screen screen, String text) {
        text.chars().forEach(letter -> screen.charTyped(new CharacterEvent(letter)));
    }

    private static List<TabButton> tabs(Screen screen) {
        return screen.children().stream().filter(TabNavigationBar.class::isInstance).map(TabNavigationBar.class::cast)
            .flatMap(bar -> bar.children().stream()).map(TabButton.class::cast).toList();
    }

    private static void selectTab(Screen screen, int index) {
        screen.children().stream().filter(TabNavigationBar.class::isInstance).map(TabNavigationBar.class::cast).findFirst().orElseThrow()
            .selectTab(index, false);
    }

    /** Everything that can be seen is in the window, and nothing lies over something else. */
    private static void assertLayout(Screen screen, String name) {
        List<LayoutElement> shown = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof TabNavigationBar bar) shown.addAll(bar.children().stream().map(LayoutElement.class::cast).toList());
            else if (child instanceof AbstractWidget widget && widget.isVisible()) shown.add(widget);
            if (child instanceof RowList rows && rows.isVisible()) assertRows(rows, name);
        }
        shown.removeIf(widget -> widget.getWidth() == 0 || widget.getHeight() == 0);
        for (int i = 0; i < shown.size(); i++) {
            assertInside(shown.get(i), 0, 0, screen.width, screen.height, name);
            assertReadable(shown.get(i), name);
            for (int j = i + 1; j < shown.size(); j++) assertApart(shown.get(i), shown.get(j), name);
        }
    }

    private static void assertRows(RowList rows, String name) {
        assertTrue(rows.getHeight() >= 40, name + ": no room for rows");
        for (RowList.Row row : rows.children()) {
            List<LayoutElement> widgets = row.children().stream().map(LayoutElement.class::cast).toList();
            for (int i = 0; i < widgets.size(); i++) {
                assertInside(widgets.get(i), row.getX(), row.getY(), row.getX() + row.getWidth(), row.getY() + row.getHeight(), name);
                assertReadable(widgets.get(i), name);
                if (i > 0) assertApart(widgets.get(i - 1), widgets.get(i), name);
            }
        }
    }

    /** The text of a button is not cut off, apart from names that the user gave. A letter of the game is at most 6 wide, and most are. */
    private static void assertReadable(LayoutElement widget, String name) {
        if (!(widget instanceof AbstractButton button) || button instanceof TextButton || button.getMessage().getString().contains(LONG_NAME)) return;
        assertTrue(button.getMessage().getString().length() * 6 <= button.getWidth() + MAX_NARROW_LETTERS, () -> name + ": cut off: " + describe(button));
    }

    private static String describe(LayoutElement widget) {
        return widget.getClass().getSimpleName() + (widget instanceof AbstractWidget w ? " '" + w.getMessage().getString() + "'" : "")
            + " [" + widget.getX() + "," + widget.getY() + " " + widget.getWidth() + "x" + widget.getHeight() + "]";
    }

    private static void assertInside(LayoutElement widget, int left, int top, int right, int bottom, String name) {
        assertTrue(widget.getX() >= left && widget.getY() >= top && widget.getX() + widget.getWidth() <= right && widget.getY() + widget.getHeight() <= bottom,
            () -> name + ": outside of " + left + "," + top + " " + right + "," + bottom + ": " + describe(widget));
    }

    private static void assertApart(LayoutElement a, LayoutElement b, String name) {
        assertTrue(a.getX() + a.getWidth() <= b.getX() || b.getX() + b.getWidth() <= a.getX()
                || a.getY() + a.getHeight() <= b.getY() || b.getY() + b.getHeight() <= a.getY(),
            () -> name + ": " + describe(a) + " is over " + describe(b));
    }

    @ParameterizedTest
    @CsvSource({ "427, 240", "640, 360", "1280, 720", "1920, 1080" })
    void everyScreenFitsTheWindow(int width, int height) {
        StartScreen start = new StartScreen(null);
        FakeClient.show(start, width, height);
        assertLayout(start, "start, dimensions");
        selectTab(start, 1);
        assertLayout(start, "start, worlds");

        press(start, "Pack into Jar");
        assertLayout(FakeClient.shown(), "pack");
        FakeClient.shown().onClose();

        for (String type : List.of("Type: World Preset", "Type: Dimension Preset")) {
            press(start, "Create New Preset");
            Screen create = FakeClient.shown();
            if (create.children().stream().noneMatch(w -> w instanceof AbstractWidget b && b.getMessage().getString().equals(type))) {
                widgets(create).filter(w -> w instanceof AbstractWidget b && b.getMessage().getString().startsWith("Type: ")).findFirst()
                    .map(net.minecraft.client.gui.components.CycleButton.class::cast).orElseThrow().onPress(new CharacterInput());
            }
            assertLayout(create, type);
            press(create, "More Options...");
            assertLayout(FakeClient.shown(), type + ", more");
            FakeClient.shown().onClose();
            create.onClose();
        }

        Screen workspace = WorkspaceScreen.open(start, preset());
        FakeClient.show(workspace, width, height);
        for (int tab = 0; tab < 4; tab++) {
            selectTab(workspace, tab);
            assertLayout(workspace, "workspace " + tab);
        }
        selectTab(workspace, WorkspaceScreen.GROUPS);
        if (width < 600) {
            widgets(workspace).filter(w -> w instanceof AbstractWidget b && b.isVisible() && b.getMessage().getString().equals("Page: Biomes")).findFirst()
                .map(net.minecraft.client.gui.components.CycleButton.class::cast).orElseThrow().onPress(new CharacterInput());
            assertLayout(workspace, "groups, values");
        }
        ((WorkspaceScreen) workspace).showBiome("Biome00", null);
        for (BiomesTab.Page page : BiomesTab.Page.values()) {
            ((WorkspaceScreen) workspace).showPage(page);
            assertLayout(workspace, "biome " + page);
        }
        ((WorkspaceScreen) workspace).showPage(BiomesTab.Page.OBJECTS);
        press(workspace, width < 600 ? "Add..." : "Add Object...");
        assertLayout(FakeClient.shown(), "add object");

        Screen world = world(start);
        FakeClient.show(world, width, height);
        for (int tab = 0; tab < 3; tab++) {
            selectTab(world, tab);
            assertLayout(world, "world " + tab);
        }
        selectTab(world, 0);
        for (String button : List.of("Options...", "Game Rules...", "Add Dimension...")) {
            press(world, button);
            assertLayout(FakeClient.shown(), button);
            FakeClient.shown().onClose();
        }
    }

    private static double share(Screen screen, Class<? extends AbstractWidget> type) {
        return widgets(screen).filter(type::isInstance).map(AbstractWidget.class::cast).filter(AbstractWidget::isVisible)
            .mapToDouble(widget -> (double) widget.getWidth() / screen.width).findFirst().orElseThrow();
    }

    // Shares of the width; the picture is as high as the buttons below it allow.
    @ParameterizedTest
    @CsvSource({ "640, 360, 0.2, 0.25", "1280, 720, 0.35, 0.4", "1920, 1080, 0.35, 0.42" })
    void picturesGrowWithTheWindow(int width, int height, double least, double most) {
        Screen screen = WorkspaceScreen.open(null, preset());
        FakeClient.show(screen, width, height);
        ((WorkspaceScreen) screen).showBiome("Biome00", null);
        double biome = share(screen, BiomeView.class);
        assertTrue(biome >= least && biome <= most, "biome " + biome);
        BiomeView view = widgets(screen).filter(BiomeView.class::isInstance).map(BiomeView.class::cast).findFirst().orElseThrow();
        assertTrue(view.getHeight() > height * (height < 400 ? 0.4 : 0.6), "height " + view.getHeight());
        // Room for all digits of a number such as -46.80000000000001, where the window has it.
        if (width > 640) assertTrue(box(screen, "BiomeHeight").getWidth() >= 120);

        ((WorkspaceScreen) screen).showPage(BiomesTab.Page.OBJECTS);
        assertEquals(biome, share(screen, ObjectView.class));
        selectTab(screen, WorkspaceScreen.OBJECTS);
        assertTrue(share(screen, ObjectView.class) > least);
    }

    private record CharacterInput() implements net.minecraft.client.input.InputWithModifiers {
        @Override public int input() { return 0; }
        @Override public int modifiers() { return 0; }
    }

    private static AbstractSelectionList<?> list(Screen screen) {
        return screen.children().stream().filter(widget -> widget instanceof AbstractSelectionList<?> list && list.isVisible() && !(widget instanceof RowList))
            .map(AbstractSelectionList.class::cast).findFirst().orElseThrow();
    }

    @Test
    void editsOfSeveralBiomesAndTabsSurviveSelectionResizeAndLeavingIsAsked() throws Exception {
        StartScreen start = new StartScreen(null);
        FakeClient.show(start, 640, 360);
        press(start, "Edit Preset");
        Screen screen = FakeClient.shown();
        selectTab(screen, WorkspaceScreen.BIOMES);

        // Scrolling down, selecting and resizing leave the list where it is.
        AbstractSelectionList<?> list = list(screen);
        screen.mouseScrolled(list.getX() + 5, list.getY() + 20, 0, -40);
        double scroll = list.scrollAmount();
        assertTrue(scroll > 0);
        click(screen, list.getX() + 20, list.getY() + 30);
        assertEquals(scroll, list.scrollAmount());
        screen.resize(700, 340);
        assertEquals(scroll, list.scrollAmount());

        edit(screen, "BiomeHeight", "5");
        String first = tabs(screen).get(WorkspaceScreen.BIOMES).getMessage().getString();
        assertEquals("Biomes *", first);
        click(screen, list.getX() + 20, list.getY() + 30 + 18);
        // The search finds settings of other pages too, and choosing a page ends it.
        ((WorkspaceScreen) screen).showPage(BiomesTab.Page.MOBS);
        edit(screen, "Search settings...", "volatility");
        edit(screen, "BiomeVolatility", "7");
        // The last line is the ore.
        ((WorkspaceScreen) screen).showPage(BiomesTab.Page.RESOURCES);
        widgets(screen).filter(Button.class::isInstance).map(Button.class::cast)
            .filter(button -> button.isVisible() && button.getMessage().getString().equals("X")).toList().getLast().onPress(null);
        selectTab(screen, WorkspaceScreen.SETTINGS);
        selectTab(screen, WorkspaceScreen.BIOMES);

        screen.onClose();
        assertInstanceOf(AskScreen.class, FakeClient.shown());
        press(FakeClient.shown(), "Keep Editing");
        assertSame(screen, FakeClient.shown());
        screen.onClose();
        press(FakeClient.shown(), "Save");
        assertSame(start, FakeClient.shown());

        List<Path> changed = IntStream.range(0, 100).mapToObj(i -> biomes.resolve("Biome%02d.bc".formatted(i))).filter(file -> {
            try {
                return !Files.readAllLines(file).subList(0, 2).equals(List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.3"));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).toList();
        assertEquals(2, changed.size());
        assertEquals("BiomeHeight: 0.15", Files.readAllLines(changed.get(0)).getFirst());
        assertEquals(List.of("BiomeHeight: 0.1", "BiomeVolatility: 0.37", "Volatility1: 1.0", "CustomObject(Tree01,Tree02)"), Files.readAllLines(changed.get(1)));
    }

    /** Clicks behind the value of a setting and types. */
    private static void edit(Screen screen, String setting, String text) {
        EditBox box = box(screen, setting);
        widgets(screen).filter(RowList.class::isInstance).map(RowList.class::cast).forEach(rows -> rows.children().stream()
            .filter(row -> row.children().contains(box)).findFirst().ifPresent(rows::reveal));
        click(screen, box.getX() + box.getWidth() - 3, box.getY() + 5);
        type(screen, text);
    }

    private static EditBox box(Screen screen, String name) {
        return widgets(screen).filter(EditBox.class::isInstance).map(EditBox.class::cast)
            .filter(box -> box.isVisible() && box.getMessage().getString().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void dimensionRulesOfTheWorldAndOfOneDimensionAreSaved() throws Exception {
        WorldPresetScreen world = world(null);
        FakeClient.show(world, 640, 360);
        press(world, "Game Rules...");
        Screen rules = FakeClient.shown();
        edit(rules, "GravityFactor", "0.04");
        edit(rules, "ItemsToAddOnJoinDimension", "{ \"bread\", \"5\" }");
        press(rules, "Done");
        selectTab(world, 1);
        edit(world, "DimensionBelow", "Skylands");
        edit(world, "WelcomeMessage", "\"\"");
        press(world, "Save");

        var saved = WorldPresetFileScanner.scan(client.bteRoot).getFirst().config();
        assertEquals("Skylands", saved.DimensionRules.DimensionBelow);
        // Turns off the message of the presets
        assertEquals("", saved.DimensionRules.WelcomeMessage);
        assertEquals(0.04, saved.Overworld.DimensionRules.GravityFactor);
        assertEquals("{ \"bread\", \"5\" }", saved.Overworld.DimensionRules.ItemsToAddOnJoinDimension);
    }

    @Test
    void timeGroupOfADimensionWithoutAPresetIsSaved() throws Exception {
        WorldPresetScreen world = world(null);
        FakeClient.show(world, 640, 360);
        List<Button> options = widgets(world).filter(Button.class::isInstance).map(Button.class::cast)
            .filter(button -> button.getMessage().getString().equals("Options...")).toList();
        options.getLast().onPress(null);
        edit(FakeClient.shown(), "Time Group", "sky");
        press(FakeClient.shown(), "Done");
        press(world, "Save");

        var other = WorldPresetFileScanner.scan(client.bteRoot).getFirst().config().Dimensions.getLast();
        assertEquals("Other", other.DimensionName);
        assertEquals("sky", other.TimeGroup);
    }

    // BTE writes the file anew on the reload after a save, Sapling lines last. The next save starts from those lines.
    @Test
    void everySaveStartsFromTheLinesTheReloadWrote() throws Exception {
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
        Path folder = biomes.getParent();
        Path biome = biomes.resolve("Biome00.bc");
        Files.writeString(folder.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\nSettingsMode: WriteWithoutComments\n");
        Files.write(biome, List.of("ConfigVersion: 3", "CustomObject(A, B)", "Sapling(Oak, T, 50)", "CustomObject(C, D)"));
        PresetWorkspace workspace = new PresetWorkspace(folder, PresetReloader::reload);
        var lines = new ArrayList<>(workspace.open(workspace.getBiomes().getFirst()).getResources());
        lines.add(1, ResourceEntry.added("CustomObject(New0, X)"));
        lines.add(3, ResourceEntry.added("CustomObject(New1, X)"));
        workspace.open(workspace.getBiomes().getFirst()).setResources(lines);
        assertEquals(List.of(), workspace.save());

        workspace.open(workspace.getBiomes().getFirst()).getResources().stream().filter(line -> line.getLine().contains("New0")).findFirst().orElseThrow()
            .setLine("CustomObject(Edited, X)");
        assertEquals(List.of(), workspace.save());
        assertEquals(List.of("CustomObject(A,B)", "CustomObject(Edited,X)", "CustomObject(New1,X)", "CustomObject(C,D)", "Sapling(Oak,T,50.0)"),
            Files.readAllLines(biome).stream().filter(line -> line.matches("(CustomObject|Sapling)\\(.*")).toList());
    }

    // Biome00 and Biome10 have no BiomeTags, but their group sets some.
    @Test
    void biomesWithoutTheValueOfTheirGroupCanBeSavedButAreNoEdit() throws Exception {
        StartScreen start = new StartScreen(null);
        FakeClient.show(start, 640, 360);
        press(start, "Edit Preset");
        Screen screen = FakeClient.shown();
        assertTrue(button(screen, "Save").active);
        assertEquals("Groups", tabs(screen).get(WorkspaceScreen.GROUPS).getMessage().getString());
        screen.onClose();
        assertSame(start, FakeClient.shown());

        press(start, "Edit Preset");
        press(FakeClient.shown(), "Save");
        assertFalse(button(FakeClient.shown(), "Save").active);
        for (String name : List.of("Biome00.bc", "Biome10.bc")) {
            assertTrue(Files.readAllLines(biomes.resolve(name)).stream().anyMatch(line -> line.matches("BiomeTags: (.*, )?hot")), name);
        }
    }

    @Test
    void valueTypedAfterASearchGoesToTheSettingShown() throws Exception {
        Path file = client.bteRoot.resolve("DimensionPresets/Test/DimensionPresetConfig.ini");
        List<String> expected = new ArrayList<>(Files.readAllLines(file));
        expected.replaceAll(line -> line.equals("WaterLevelMax: 63") ? "WaterLevelMax: 631" : line);
        Screen screen = WorkspaceScreen.open(null, preset());
        FakeClient.show(screen, 640, 360);
        edit(screen, "Search...", "WaterLevel");
        edit(screen, "WaterLevelMax", "1");
        edit(screen, "Search...", "Min");
        // The box that had the keyboard is gone; what is typed now goes into the search, not into a setting.
        type(screen, "x");
        press(screen, "Save");
        assertEquals(expected, Files.readAllLines(file));
        assertTrue(expected.contains("WaterLevelMax: 631"));
    }

    // Presets from the time of OTG 1.12; their authors wrote comments in the encoding of their computer.
    @Test
    void presetWithTheOldNameOfTheConfigCanBeCopied() throws Exception {
        Path old = client.bteRoot.resolve("DimensionPresets/Old");
        Files.createDirectories(old.resolve("WorldBiomes"));
        Files.writeString(old.resolve("WorldBiomes/Hills.bc"), "BiomeHeight: 0.1");
        Files.writeString(old.resolve("WorldConfig.ini"), "# Caf\u00e9\nShortPresetName: old\nSettingsMode: WriteDisable\nWaterLevelMax: 50\n", StandardCharsets.ISO_8859_1);

        Path source = DimensionPresetTemplates.listTemplates().stream().map(DimensionPresetTemplates.Template::sourceDir).filter(old::equals).findFirst().orElseThrow();
        Path copy = DimensionPresetOperations.newFromTemplate(client.bteRoot, source, "New", "My New", "new", "Me", "");
        var presets = BTE.getEngine().getDimensionPresetLoader();
        presets.loadDimensionPresetsFromDisk();

        assertEquals("old", presets.getDimensionPresetByFolderName("Old").getRegistryName());
        DimensionPreset made = presets.getDimensionPresetByFolderName(copy.getFileName().toString());
        assertEquals("new", made.getRegistryName());
        assertEquals("My New", made.getConfig().getPresetInfo().getDisplayName());
        assertEquals(50, made.getConfig().getTerrainSettings().getWaterLevelMax());
        assertEquals(1, made.getBiomeConfigList().size());
    }
}
