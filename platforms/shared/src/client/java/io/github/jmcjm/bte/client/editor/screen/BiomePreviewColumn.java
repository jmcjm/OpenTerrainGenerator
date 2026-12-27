package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.data.BiomeDocument;
import io.github.jmcjm.bte.client.editor.widget.BiomeView;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.preview.biome.BiomePreviewView.EditedBiome;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/** The small picture of the biome beside its settings. It follows the edits, a moment after the last one. */
final class BiomePreviewColumn {

    private static final Logger LOG = LoggerFactory.getLogger(BiomePreviewColumn.class);
    private static final int SIZE = 64;
    private static final int TICKS_AFTER_EDIT = 20;
    private static final int WIDTH = 140;
    private static final int NOTE_LINES = 3;

    private final WorkspaceScreen screen;
    private final BiomeView.Settings settings = new BiomeView.Settings();
    private final StringWidget title;
    private final BiomeView view;
    private final CycleButton<Boolean> objects;
    private final EditBox seed;
    private final Button newSeed;
    private final Button large;
    private final MultiLineTextWidget note;

    private @Nullable BiomeDocument document;
    private int ticksLeft;

    BiomePreviewColumn(WorkspaceScreen screen, EditorTab tab) {
        this.screen = screen;
        title = tab.add(new StringWidget(EditorText.gray(EditorText.tr("preview.biome")), tab.font));
        view = tab.add(new BiomeView());
        objects = tab.add(BiomePreviewScreen.showButton(settings, () -> ticksLeft = 1));
        seed = tab.add(EditorText.box(tab.font, EditorText.tr("options.seed"), settings.seed, text -> {
            settings.seed = text;
            ticksLeft = TICKS_AFTER_EDIT;
        }));
        newSeed = tab.button(EditorText.tr("preview.new_seed"), () -> {
            seed.setValue(String.valueOf(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE)));
            ticksLeft = 1;
        });
        large = tab.button(EditorText.tr("preview.large"), this::openLarge);
        note = tab.add(new MultiLineTextWidget(Component.empty(), tab.font));
    }

    /** Another biome, or null for none. */
    void show(@Nullable BiomeDocument shown) {
        if (document != shown) close();
        document = shown;
        ticksLeft = TICKS_AFTER_EDIT / 2;
    }

    void edited() {
        ticksLeft = TICKS_AFTER_EDIT;
    }

    /** @param isShown the column is in front; otherwise the picture goes and costs nothing */
    void tick(boolean isShown) {
        if (!isShown || document == null) {
            close();
            return;
        }
        if (!view.isRunning() && ticksLeft == 0) ticksLeft = 1;
        if (ticksLeft > 0 && --ticksLeft == 0) {
            EditedBiome biome = edited(document);
            if (biome != null) view.generate(biome, settings, SIZE);
        }
        if (!note.getMessage().getString().equals(view.note())) note.setMessage(EditorText.gray(Component.literal(view.note())));
    }

    private @Nullable EditedBiome edited(BiomeDocument biome) {
        try {
            return new EditedBiome(screen.preset(), biome.getBiome().path(), biome.getName(), screen.workspace().editedLines(biome));
        } catch (IOException e) {
            LOG.error("Could not read {}", biome.getBiome().path(), e);
            return null;
        }
    }

    void openLarge() {
        if (document == null) return;
        EditedBiome biome = edited(document);
        if (biome == null) return;
        close();
        AskScreen.show(new BiomePreviewScreen(screen, biome, settings));
    }

    /** The large view may have changed what both have in common. */
    void takeSettings() {
        if (!seed.getValue().equals(settings.seed)) seed.setValue(settings.seed);
        objects.setValue(settings.hasObjects);
    }

    void close() {
        view.close();
    }

    /** The same for the picture of an object: 140 in a window of 640, more than a third of a large one. */
    static int width(int contentWidth) {
        return EditorScreen.grow(contentWidth, WIDTH, 0.52, contentWidth * 2 / 5);
    }

    void arrange(int x, int y, int width, int height) {
        EditorTab.place(title, x, y, width, 9);
        int viewHeight = height - 13 - 3 * EditorScreen.ROW - EditorScreen.GAP - NOTE_LINES * 9;
        EditorTab.place(view, x, y + 13, width, viewHeight);
        int top = y + 13 + viewHeight + EditorScreen.GAP;
        EditorTab.place(objects, x, top, width, 20);
        int half = (width - EditorScreen.GAP) / 2;
        EditorTab.place(seed, x, top + EditorScreen.ROW, half, 20);
        EditorTab.place(newSeed, x + half + EditorScreen.GAP, top + EditorScreen.ROW, half, 20);
        EditorTab.place(large, x, top + 2 * EditorScreen.ROW, width, 20);
        int noteY = top + 3 * EditorScreen.ROW;
        int rows = (y + height - noteY) / 9;
        note.setVisible(rows > 0);
        note.setMaxWidth(width).setMaxRows(Math.max(1, rows)).setPosition(x, noteY);
    }
}
