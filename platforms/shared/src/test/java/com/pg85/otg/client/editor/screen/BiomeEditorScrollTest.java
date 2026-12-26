package com.pg85.otg.client.editor.screen;

import com.pg85.otg.config.preset.DimensionPresetConfig;
import com.pg85.otg.config.io.SimpleSettingsMap;
import com.pg85.otg.presets.DimensionPreset;
import net.minecraft.SharedConstants;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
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

import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomeEditorScrollTest {

    private static final int LIST_TOP = 46;
    private static final int ROW_HEIGHT = 16;

    // A screen only needs the font and the last input type of the client here, which cannot start without a window
    @BeforeEach
    void fakeClient() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Field unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Minecraft client = (Minecraft) ((Unsafe) unsafeField.get(null)).allocateInstance(Minecraft.class);
        set(client, "font", new Font(null) {
            @Override public int width(String text) { return 6 * text.length(); }
            @Override public String plainSubstrByWidth(String text, int width) { return text; }
        });
        set(client, "lastInputType", InputType.MOUSE);
        set(null, "instance", client);
    }

    @AfterEach
    void removeClient() throws Exception {
        set(null, "instance", null);
    }

    private static void set(Minecraft client, String name, Object value) throws Exception {
        Field field = Minecraft.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(client, value);
    }

    private static void clickRow(BiomeEditorScreen screen, int row) {
        screen.mouseClicked(new MouseButtonEvent(20, LIST_TOP + row * ROW_HEIGHT + 4, new MouseButtonInfo(0, 0)), false);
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
        var config = new DimensionPresetConfig(dir, new SimpleSettingsMap("Test", dir.resolve("DimensionPresetConfig.ini")), new ArrayList<>());
        var screen = new BiomeEditorScreen(new DimensionPreset(dir, config, new ArrayList<>(), new ArrayList<>()), 0);
        screen.resize(800, 400);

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
}
