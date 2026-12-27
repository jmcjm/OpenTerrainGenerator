package io.github.jmcjm.bte.client.preview.biome;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.client.editor.data.PresetReloader;
import io.github.jmcjm.bte.client.editor.widget.EditorText;
import io.github.jmcjm.bte.client.editor.widget.Viewport3DRenderer;
import io.github.jmcjm.bte.client.preview.OrbitCamera;
import io.github.jmcjm.bte.client.preview.PreviewRenderer;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Stream;

/**
 * The picture of a {@link BiomePreview} in a rectangle of a screen, which turns and zooms with the mouse. Render thread
 * only. {@link #close} it with the screen.
 */
public final class BiomePreviewView {
    /** Time per frame that goes into meshes, so that the screen stays alive while they are made. */
    private static final long MIN_MESH_NANOS = 8_000_000L;
    private static final long MAX_MESH_NANOS = 50_000_000L;

    /** @param lines the lines of the biome file as Save would write them */
    public record EditedBiome(DimensionPreset preset, Path file, String name, List<String> lines) {}

    private final Minecraft minecraft = Minecraft.getInstance();
    private final OrbitCamera camera = new OrbitCamera();
    private int x;
    private int y;
    private int width;
    private int height;

    private @Nullable EditedBiome biome;
    /** The preset with the biome in it is the same for every seed and size. */
    private @Nullable CompletableFuture<BiomePreview> prepared;
    private @Nullable PreviewRenderer renderer;
    /** Counts the previews that were asked for; an older one stops and is not shown. */
    private volatile int generation;
    private volatile @Nullable String status;
    private @Nullable String note;
    private long lastFrame = System.nanoTime();

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** Replaces the picture; the old one goes at once. */
    public void generate(EditedBiome biome, BiomePreview.Request request) {
        int own = ++this.generation;
        releaseRenderer();
        this.note = null;
        this.status = "Loading features...";
        CompletableFuture.completedFuture(biome).thenComposeAsync(this::prepare, this.minecraft)
            .thenApplyAsync(preview -> preview.generate(request,
                text -> {
                    if (this.generation == own) this.status = text;
                },
                () -> this.generation != own))
            .whenCompleteAsync((result, failure) -> {
                if (this.generation != own) return;
                if (failure != null) {
                    Throwable cause = failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
                    this.status = PreviewRenderer.describeFailure(biome.name(), cause);
                    return;
                }
                show(new PreviewRenderer(result.world()));
                this.renderer.queueAll();
                this.camera.fitTo(result.world().lowestCorner(), result.world().highestCorner());
                this.status = null;
                this.note = describe(result);
            }, this.minecraft);
    }

    private CompletableFuture<BiomePreview> prepare(EditedBiome edited) {
        if (this.prepared == null || this.prepared.isCompletedExceptionally() || !edited.equals(this.biome)) {
            LocalDimensionPresetLoader presets = BTE.getEngine().getDimensionPresetLoader();
            String folder = edited.preset().getFolderName();
            // A biome that was made in the editor is on disk, but the loaded preset does not have it yet.
            if (!hasBiome(presets.getDimensionPresetByFolderName(folder), edited.name())) {
                PresetReloader.reload();
            }
            DimensionPreset loaded = presets.getDimensionPresetByFolderName(folder);
            this.biome = edited;
            this.prepared = PreviewRegistries.get().thenApplyAsync(
                registries -> new BiomePreview(registries, loaded, edited.name(), edited.file(), edited.lines()));
        }
        return this.prepared;
    }

    private static boolean hasBiome(@Nullable DimensionPreset preset, String name) {
        return preset != null && Stream.concat(preset.getBiomeConfigList().stream(), preset.getBiomeTemplateList().stream())
            .anyMatch(biome -> biome.getIdentitySettings().getBiomeName().equals(name));
    }

    private static String describe(BiomePreview.Result result) {
        String place = result.place() != null
            ? "In a world with this seed: X " + result.place().getMinBlockX() + ", Z " + result.place().getMinBlockZ()
            : result.caveBiome() ? "Cave biome, shown as if it lay on the surface" : "Shown alone: found no place of it near the middle of the world";
        return place + list(". Not found, in a world neither: ", result.notFound()) + list(". Not shown: ", result.missingFeatures());
    }

    private static String list(String title, Set<String> names) {
        return names.isEmpty() ? "" : title + String.join(", ", names);
    }

    /** Where the place is and what is left out, or null while there is no picture. */
    public @Nullable String note() {
        return this.note;
    }

    public void render(GuiGraphicsExtractor graphics) {
        graphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, 0xFF111111);
        long frame = System.nanoTime();
        if (this.renderer != null) {
            // A slow graphics card has few frames, so each of them has to do more.
            compileMeshes(Math.clamp((frame - this.lastFrame) / 3, MIN_MESH_NANOS, MAX_MESH_NANOS));
            this.lastFrame = frame;
        }
        if (this.renderer != null) {
            Viewport3DRenderer.render(graphics, this.x, this.y, this.width, this.height, this.camera, this.renderer);
            return;
        }
        String text = this.status;
        if (text != null) {
            Font font = this.minecraft.font;
            graphics.centeredText(font, EditorText.clip(font, text, this.width - 8), this.x + this.width / 2, this.y + this.height / 2, 0xFFAAAA44);
        }
    }

    void show(PreviewRenderer renderer) {
        this.renderer = renderer;
    }

    /** Takes the picture away if a mesh cannot be made; {@link #status} then says why. */
    void compileMeshes(long nanos) {
        try {
            this.renderer.compileQueued(nanos);
        } catch (Exception | LinkageError e) {
            releaseRenderer();
            this.note = null;
            this.status = PreviewRenderer.describeFailure(this.biome == null ? "the biome" : this.biome.name(), e);
        }
    }

    /** What is being done or what went wrong, or null while there is a picture. */
    @Nullable String status() {
        return this.status;
    }

    private boolean contains(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    public boolean mouseDragged(double mouseX, double mouseY, double dragX, double dragY) {
        if (!contains(mouseX, mouseY)) return false;
        this.camera.rotate((float) (-dragX * 0.01), (float) (dragY * 0.01));
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!contains(mouseX, mouseY)) return false;
        this.camera.zoom((float) (delta * 120));
        return true;
    }

    private void releaseRenderer() {
        if (this.renderer != null) {
            this.renderer.releaseBuffers();
            this.renderer = null;
        }
    }

    /** Stops a running generation and frees the buffers. */
    public void close() {
        this.generation++;
        this.status = null;
        this.note = null;
        releaseRenderer();
        Viewport3DRenderer.releaseResources();
    }
}
