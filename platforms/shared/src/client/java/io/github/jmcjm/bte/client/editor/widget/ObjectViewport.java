package io.github.jmcjm.bte.client.editor.widget;

import io.github.jmcjm.bte.client.preview.BOPreviewHelper;
import io.github.jmcjm.bte.client.preview.OrbitCamera;
import io.github.jmcjm.bte.client.preview.PreviewRenderer;
import io.github.jmcjm.bte.client.preview.world.PreviewBiomes;
import io.github.jmcjm.bte.client.preview.world.PreviewWorld;
import io.github.jmcjm.bte.customobject.CustomObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Vector3f;

/** The 3D view of one custom object: drag to turn, scroll to zoom. */
public class ObjectViewport {

    private final PreviewWorld world = new PreviewWorld();
    private final OrbitCamera camera = new OrbitCamera();
    private final String hint;
    private int x, y, width, height;

    private PreviewRenderer renderer;
    private CustomObject object;
    private String shownName;
    private String description;
    private String size;

    /** @param hint shown while no object is selected */
    public ObjectViewport(String hint) {
        this.hint = hint;
        camera.setTheta((float) (Math.PI / 4));
        camera.setPhi((float) (Math.PI / 3));
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** Loads and shows an object; false if there is nothing to see. */
    public boolean show(String objectName, String presetFolderName) {
        if (objectName.equals(shownName)) return renderer != null;
        clear();
        shownName = objectName;
        object = BOPreviewHelper.findObject(objectName, presetFolderName);
        if (object == null) {
            description = "Failed to load: " + objectName;
            return false;
        }
        BOPreviewHelper.BOBounds bounds = BOPreviewHelper.loadObject(object, presetFolderName, world);
        if (bounds == null) {
            description = objectName + ": only air or branches";
            return false;
        }
        // BO objects carry no biome — assign a neutral temperate one so leaves/grass tint with colour.
        world.fillBiome(PreviewBiomes.defaultForest());
        renderer = new PreviewRenderer(world);
        try {
            renderer.compileAll();
        } catch (Exception | LinkageError e) {
            renderer.releaseBuffers();
            renderer = null;
            description = PreviewRenderer.describeFailure(objectName, e);
            return false;
        }
        Vector3f half = new Vector3f(bounds.sizeX(), bounds.sizeY(), bounds.sizeZ()).mul(0.5f);
        // The center is that of the lowest corners of the outer blocks.
        Vector3f center = new Vector3f(bounds.center()).add(0.5f, 0.5f, 0.5f);
        camera.fitTo(new Vector3f(center).sub(half), center.add(half));
        size = bounds.sizeX() + "x" + bounds.sizeY() + "x" + bounds.sizeZ() + ", " + bounds.blockCount() + " blocks";
        description = objectName + "  " + bounds.sizeX() + "x" + bounds.sizeY() + "x" + bounds.sizeZ()
            + "  " + bounds.blockCount() + " blocks";
        return true;
    }

    /** Shows a text instead of an object. */
    public void showMessage(String message) {
        clear();
        description = message;
    }

    public void clear() {
        if (renderer != null) renderer.releaseBuffers();
        renderer = null;
        world.clear();
        object = null;
        shownName = null;
        description = null;
        size = null;
    }

    /** Call when the screen closes. */
    public void release() {
        clear();
        Viewport3DRenderer.releaseResources();
    }

    /** The selected object, also when it has no blocks to show; null if none is selected or it could not be loaded. */
    public CustomObject getObject() { return object; }
    /** Name, size and block count, or why there is nothing to see; null while nothing is selected. */
    public String getDescription() { return description; }
    /** Size and block count, or null when there is nothing to see. */
    public String getSize() { return size; }

    public void render(GuiGraphicsExtractor graphics) {
        if (renderer != null && !renderer.isEmpty()) {
            Viewport3DRenderer.render(graphics, x, y, width, height, camera, renderer);
            return;
        }
        var font = Minecraft.getInstance().font;
        graphics.fill(x, y, x + width, y + height, 0xFF1A1A1A);
        graphics.centeredText(font, EditorText.clip(font, description != null ? description : hint, width - 8),
            x + width / 2, y + height / 2, 0xFF888888);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!isInBounds(mouseX, mouseY)) return false;
        camera.zoom((float) (delta * 120));
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, double dragX, double dragY) {
        if (!isInBounds(mouseX, mouseY)) return false;
        camera.rotate((float) (-dragX * 0.01), (float) (dragY * 0.01));
        return true;
    }

    private boolean isInBounds(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
