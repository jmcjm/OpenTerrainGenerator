package io.github.jmcjm.bte.client.editor.screen;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.jmcjm.bte.client.editor.data.BannerFile;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.Viewport3DRenderer;
import io.github.jmcjm.bte.client.preview.PreviewState;
import io.github.jmcjm.bte.client.preview.PreviewState.Phase;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.PresetBanner;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** A piece of a world made from a preset. The world is a real one on a temporary server, so it uses the saved files. */
public final class PreviewScreen extends EditorScreen {

    private static final Logger LOG = LoggerFactory.getLogger(PreviewScreen.class);

    // They outlive the screen: PreviewState makes a new one when the server is there.
    private static String seed = "12345";
    private static int sizeInChunks = 8;
    private static boolean hasObjects = true;
    private static String presetFolder = "";

    private boolean startsNow;
    private StringWidget seedLabel;
    private EditBox seedBox;
    private Button newSeed;
    private CycleButton<Integer> size;
    private CycleButton<Boolean> objects;
    private Button generate;
    private Button useAsBanner;
    private Button back;
    private @Nullable Phase shownPhase;

    /** Shows the preview that was started last. */
    public PreviewScreen() {
        super(title(), null, FOOTER_HEIGHT + ROW);
    }

    /** Starts a preview of this preset. */
    PreviewScreen(Screen parent, String folder) {
        this(remember(folder), parent);
    }

    private PreviewScreen(Component title, Screen parent) {
        super(title, parent, FOOTER_HEIGHT + ROW);
        this.startsNow = true;
    }

    private static Component remember(String folder) {
        presetFolder = folder;
        return title();
    }

    private static Component title() {
        DimensionPreset preset = WorldPresetScreen.preset(presetFolder);
        return EditorText.tr("preview.title", preset == null ? presetFolder : WorkspaceScreen.displayName(preset));
    }

    @Override
    protected void create() {
        addTitle();
        seedLabel = addRenderableWidget(new StringWidget(EditorText.tr("options.seed"), font));
        seedBox = addRenderableWidget(EditorText.box(font, EditorText.tr("options.seed"), seed, text -> seed = text));
        newSeed = button(EditorText.tr("preview.new_seed"), () -> {
            seedBox.setValue(String.valueOf(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE)));
            generate();
        });
        size = addRenderableWidget(CycleButton.builder((Integer chunks) -> EditorText.tr("preview.chunks", chunks), sizeInChunks)
            .withValues(4, 8, 16, 32).create(EditorText.tr("objects.size"), (button, value) -> sizeInChunks = value));
        objects = addRenderableWidget(CycleButton.booleanBuilder(EditorText.tr("preview.with_objects"), EditorText.tr("preview.terrain"), hasObjects)
            .create(EditorText.tr("preview.show"), (button, value) -> hasObjects = value));
        generate = button(EditorText.tr("preview.generate"), this::generate);
        useAsBanner = button(EditorText.tr("banner.use"), this::askUseAsBanner);
        useAsBanner.setTooltip(EditorText.tip("banner.use.tooltip"));
        back = button(CommonComponents.GUI_BACK, this::onClose);
        if (startsNow) {
            startsNow = false;
            generate();
        }
    }

    private static boolean isIdle() {
        return PreviewState.getPhase() == Phase.IDLE || PreviewState.getPhase() == Phase.DONE;
    }

    private void generate() {
        DimensionPreset preset = WorldPresetScreen.preset(presetFolder);
        if (preset == null || !isIdle()) return;
        // The screen that shows the world later has no parent, so remember now where Back leads.
        if (parent != null) PreviewState.setReturnScreen(parent);
        // Must match the key under which BTE registers the preset as a world type.
        String id = Constants.MOD_ID_SHORT + ":" + preset.getRegistryName().toLowerCase(Locale.ROOT);
        PreviewState.startGeneration(id, seedNumber(), sizeInChunks / 2, hasObjects ? ChunkStatus.FULL : ChunkStatus.TERRAIN);
    }

    /** Text is a seed too, as in the game. */
    private static long seedNumber() {
        String text = seed.trim();
        try {
            return text.isEmpty() ? ThreadLocalRandom.current().nextLong() : Long.parseLong(text);
        } catch (NumberFormatException e) {
            return text.hashCode();
        }
    }

    private void askUseAsBanner() {
        Path target = PresetBanner.of(WorldPresetScreen.preset(presetFolder).getFolder(), false);
        if (Files.exists(target)) {
            minecraft.gui.setScreen(AskScreen.confirm(this, EditorText.tr("banner.replace", presetFolder), EditorText.tr("banner.replace.text"),
                EditorText.tr("banner.replace.yes"), () -> {
                    minecraft.gui.setScreen(this);
                    // The question is still what the window shows; the view comes back with the next frame.
                    bannerInFrames = 2;
                }));
        } else {
            bannerInFrames = 1;
        }
    }

    private int bannerInFrames;

    @Override
    public void tick() {
        super.tick();
        if (bannerInFrames > 0 && --bannerInFrames == 0) useAsBanner();
    }

    private void useAsBanner() {
        Path target = PresetBanner.of(WorldPresetScreen.preset(presetFolder).getFolder(), false);
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), window -> {
            NativeImage view = cut(window);
            window.close();
            write(view, target);
            view.close();
        });
    }

    private void write(NativeImage view, Path target) {
        try {
            view.writeToFile(target);
            useAsBanner.active = false;
        } catch (IOException e) {
            LOG.error("Could not write {}", target, e);
            minecraft.gui.setScreen(AskScreen.notice(this, EditorText.tr("banner.failed"), Component.literal(String.valueOf(e.getMessage()))));
        }
    }

    /** The view out of a picture of the window, not larger than the start screen can use. */
    private NativeImage cut(NativeImage window) {
        double scale = (double) window.getWidth() / width;
        int x = (int) (viewX() * scale) + 1, y = (int) (viewY() * scale) + 1;
        int w = (int) (viewWidth() * scale) - 2, h = (int) (viewHeight() * scale) - 2;
        double shrink = Math.min(1, 1024.0 / w);
        NativeImage view = new NativeImage(Math.max(1, (int) (w * shrink)), Math.max(1, (int) (h * shrink)), false);
        window.resizeSubRectTo(x, y, w, h, view);
        return view;
    }

    private int viewX() { return MARGIN; }
    private int viewY() { return contentTop(); }
    private int viewWidth() { return width - 2 * MARGIN; }
    private int viewHeight() { return contentBottom() - contentTop(); }

    @Override
    protected void arrange() {
        int w = Math.min(520, width - 2 * MARGIN);
        int x = (width - w) / 2;
        int y = height - 26 - ROW;
        int labelWidth = font.width(seedLabel.getMessage()) + GAP;
        int each = (w - labelWidth - 3 * GAP) / 4;
        placeLabel(seedLabel, x, y + 6, labelWidth);
        x += labelWidth;
        for (var widget : List.of(seedBox, newSeed, size, objects)) {
            widget.setRectangle(each, 20, x, y);
            x += each + GAP;
        }
        placeFooter(0, 150, List.of(generate, useAsBanner, back));
        update();
    }

    private void update() {
        shownPhase = PreviewState.getPhase();
        boolean isIdle = isIdle();
        for (var widget : List.of(seedBox, newSeed, size, objects, generate)) widget.active = isIdle;
        useAsBanner.active = hasPicture();
    }

    private static boolean hasPicture() {
        return PreviewState.getPhase() == Phase.DONE && !PreviewState.getRenderer().isEmpty();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        // The temporary world would show through.
        if (minecraft.level != null) graphics.fill(0, 0, width, height, 0xFF000000);
        else super.extractBackground(graphics);
        if (minecraft.level != null) extractMenuBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (shownPhase != PreviewState.getPhase()) update();
        super.extractRenderState(graphics);
        graphics.outline(viewX(), viewY(), viewWidth(), viewHeight(), EditorText.GRAY);
        if (hasPicture()) {
            Viewport3DRenderer.render(graphics, viewX() + 1, viewY() + 1, viewWidth() - 2, viewHeight() - 2, PreviewState.getCamera(), PreviewState.getRenderer());
        } else {
            graphics.centeredText(font, EditorText.clip(font, PreviewState.getStatusText(), viewWidth() - 8), width / 2, viewY() + viewHeight() / 2 - 4, EditorText.GRAY);
        }
    }

    private boolean isInView(double x, double y) {
        return x >= viewX() && x < viewX() + viewWidth() && y >= viewY() && y < viewY() + viewHeight();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!isInView(event.x(), event.y())) return super.mouseDragged(event, dx, dy);
        PreviewState.getCamera().rotate((float) (-dx * 0.01), (float) (dy * 0.01));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (!isInView(x, y)) return super.mouseScrolled(x, y, scrollX, scrollY);
        PreviewState.getCamera().zoom((float) (scrollY * 120));
        return true;
    }

    @Override
    public boolean isPauseScreen() { return true; }

    /** Escape does nothing while the world is being made. */
    @Override
    public boolean shouldCloseOnEsc() { return isIdle(); }

    @Override
    public void onClose() {
        if (parent != null) PreviewState.setReturnScreen(parent);
        // Leaving the world from an event of the screen makes the window black, so PreviewState does it in the next ticks.
        PreviewState.requestClose();
    }
}
