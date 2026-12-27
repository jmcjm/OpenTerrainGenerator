package io.github.jmcjm.bte.client.editor.screen;

import io.github.jmcjm.bte.client.editor.widget.BiomeView;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.preview.biome.BiomePreviewView.EditedBiome;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** A biome as it generates, with the values it has in the editor. */
final class BiomePreviewScreen extends EditorScreen {

    /** Typing a seed must not start a job for every letter. */
    private static final int TICKS_AFTER_TYPING = 15;

    private final EditedBiome biome;
    private final BiomeView.Settings settings;
    private int size = 64;
    private int ticksLeft;

    private BiomeView view;
    private StringWidget note;
    private StringWidget seedLabel;
    private EditBox seed;
    private Button newSeed;
    private CycleButton<Integer> sizeButton;
    private CycleButton<Boolean> objects;
    private Button back;

    BiomePreviewScreen(Screen parent, EditedBiome biome, BiomeView.Settings settings) {
        super(EditorText.tr("preview.biome.title", biome.name()), parent);
        this.biome = biome;
        this.settings = settings;
    }

    @Override
    protected void create() {
        addTitle();
        view = addRenderableWidget(new BiomeView());
        note = addRenderableWidget(new StringWidget(Component.empty(), font));
        seedLabel = addRenderableWidget(new StringWidget(EditorText.tr("options.seed"), font));
        seed = addRenderableWidget(EditorText.box(font, EditorText.tr("options.seed"), settings.seed, text -> {
            settings.seed = text;
            ticksLeft = TICKS_AFTER_TYPING;
        }));
        newSeed = button(EditorText.tr("preview.new_seed"), () -> {
            seed.setValue(String.valueOf(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE)));
            ticksLeft = 1;
        });
        sizeButton = addRenderableWidget(CycleButton.builder((Integer blocks) -> Component.literal(String.valueOf(blocks)), size).withValues(64, 128, 256)
            .create(EditorText.tr("objects.size"), (button, value) -> {
                size = value;
                ticksLeft = TICKS_AFTER_TYPING;
            }));
        objects = addRenderableWidget(showButton(settings, () -> ticksLeft = 1));
        back = button(CommonComponents.GUI_BACK, this::onClose);
        view.generate(biome, settings, size);
    }

    static CycleButton<Boolean> showButton(BiomeView.Settings settings, Runnable onChange) {
        return CycleButton.booleanBuilder(EditorText.tr("preview.with_objects"), EditorText.tr("preview.terrain"), settings.hasObjects)
            .create(EditorText.tr("preview.show"), (button, value) -> {
                settings.hasObjects = value;
                onChange.run();
            });
    }

    @Override
    public void tick() {
        super.tick();
        if (ticksLeft > 0 && --ticksLeft == 0) view.generate(biome, settings, size);
        if (!note.getMessage().getString().equals(view.note())) {
            note.setMessage(EditorText.gray(Component.literal(view.note())));
            arrange();
        }
    }

    @Override
    protected void arrange() {
        view.setRectangle(width - 2 * MARGIN, contentBottom() - contentTop() - 13, MARGIN, contentTop());
        placeLabel(note, MARGIN, contentBottom() - 9, width - 2 * MARGIN);
        int w = Math.min(520, width - 2 * MARGIN);
        int x = (width - w) / 2;
        int y = height - 26;
        int labelWidth = font.width(seedLabel.getMessage()) + GAP;
        placeLabel(seedLabel, x, y + 6, labelWidth);
        x += labelWidth;
        int unit = (w - labelWidth - 4 * GAP) / 10;
        for (var place : List.of(new Place(seed, 2 * unit), new Place(newSeed, 2 * unit), new Place(sizeButton, 2 * unit - 6),
                new Place(objects, 3 * unit), new Place(back, unit + 6))) {
            place.widget().setRectangle(place.width(), 20, x, y);
            x += place.width() + GAP;
        }
    }

    private record Place(AbstractWidget widget, int width) {}

    @Override
    public void onClose() {
        view.close();
        super.onClose();
    }
}
