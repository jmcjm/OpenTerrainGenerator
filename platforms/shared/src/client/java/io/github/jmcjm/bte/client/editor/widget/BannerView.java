package io.github.jmcjm.bte.client.editor.widget;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.jmcjm.bte.client.editor.data.BannerFile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Shows the picture of a preset. Without one, or with one that cannot be read, it is not there at all. */
public final class BannerView extends AbstractWidget {

    private static final Logger LOG = LoggerFactory.getLogger(BannerView.class);
    private static int count;

    private final Identifier id = Identifier.fromNamespaceAndPath("otg", "editor/banner" + count++);
    private final Runnable onChange;
    private @Nullable Path shown;
    private @Nullable TextureResources texture;
    private int pictureWidth, pictureHeight;
    private boolean isBroken;
    /** Counts the pictures that were asked for; one that is read too late is dropped. */
    private int request;

    /** @param onChange the picture is there, or cannot be shown */
    public BannerView(Runnable onChange) {
        super(0, 0, 1, 1, Component.empty());
        this.onChange = onChange;
        this.active = false;
        setVisible(false);
    }

    /** Shows this file; null or a file that does not exist shows nothing. */
    public void show(@Nullable Path file) {
        clear();
        if (file == null || !Files.isRegularFile(file)) return;
        shown = file;
        int own = request;
        Util.ioPool().execute(() -> {
            try {
                showLater(BannerFile.read(file), own);
            } catch (IOException e) {
                LOG.warn("The banner {} cannot be shown: {}", file, e.getMessage());
                Minecraft.getInstance().execute(() -> {
                    if (own != request) return;
                    isBroken = true;
                    onChange.run();
                });
            }
        });
    }

    private void showLater(NativeImage picture, int own) {
        Minecraft.getInstance().execute(() -> {
            if (own == request) upload(picture);
            picture.close();
        });
    }

    private void upload(NativeImage picture) {
        texture = TextureResources.from2dImage(() -> "OTG preset banner", picture);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        pictureWidth = picture.getWidth();
        pictureHeight = picture.getHeight();
        onChange.run();
    }

    /** Frees the texture. */
    public void clear() {
        request++;
        shown = null;
        isBroken = false;
        if (texture == null) return;
        Minecraft.getInstance().getTextureManager().release(id);
        texture.close();
        texture = null;
    }

    public boolean hasPicture() { return texture != null; }

    /** There is a file, even if it cannot be shown. */
    public boolean hasFile() { return shown != null; }

    /** There is a file, but it cannot be shown. */
    public boolean isBroken() { return isBroken; }

    /** Fits the picture into the room. */
    public void place(int x, int y, int maxWidth, int maxHeight) {
        double scale = Math.min((double) (maxWidth - 2) / pictureWidth, (double) (maxHeight - 2) / pictureHeight);
        setRectangle(Math.max(3, (int) (pictureWidth * scale) + 2), Math.max(3, (int) (pictureHeight * scale) + 2), x, y);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
        if (texture == null) return;
        graphics.outline(getX(), getY(), getWidth(), getHeight(), EditorText.GRAY);
        graphics.blit(GuiPipeline.TEXTURED, id, getX() + 1, getY() + 1, 0, 0, getWidth() - 2, getHeight() - 2, pictureWidth, pictureHeight, pictureWidth, pictureHeight);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
