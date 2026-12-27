package io.github.jmcjm.bte.client.editor.data;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.network.chat.Component;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads and sets the picture of a preset. The size is checked before the picture is decoded, so a huge one takes no memory. */
public final class BannerFile {

    public static final int MAX_MEGABYTES = 8;
    public static final int MAX_PIXELS = 4096;
    private static final long PNG_SIGNATURE = 0x89504E470D0A1A0AL;

    /** Says to the player what is wrong with a picture. */
    public static final class BadPictureException extends IOException {
        private final Component text;

        private BadPictureException(String key, Object... args) {
            super(key);
            this.text = Component.translatable("bte.editor.banner." + key, args);
        }

        public Component getText() { return text; }
    }

    private BannerFile() {}

    /** The caller closes the picture. Not for the render thread, a large one takes a while. */
    public static NativeImage read(Path file) throws IOException {
        if (Files.size(file) > (long) MAX_MEGABYTES << 20) throw new BadPictureException("too_large", MAX_MEGABYTES);
        try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
            if (in.readLong() != PNG_SIGNATURE) throw new BadPictureException("not_png");
            in.readLong(); // length and name of the first chunk, which has the size of the picture
            int width = in.readInt(), height = in.readInt();
            if (width <= 0 || height <= 0 || width > MAX_PIXELS || height > MAX_PIXELS) throw new BadPictureException("too_wide", MAX_PIXELS);
        } catch (java.io.EOFException e) {
            throw new BadPictureException("not_png");
        }
        try {
            return NativeImage.read(Files.readAllBytes(file));
        } catch (IOException | RuntimeException e) {
            BadPictureException problem = new BadPictureException("not_png");
            problem.initCause(e);
            throw problem;
        }
    }

    /** Copies a picture to the place of the banner, if it is one that can be shown. */
    public static void set(Path picture, Path banner) throws IOException {
        read(picture).close();
        ConfigWriter.writeReplacing(banner, Files.readAllBytes(picture));
    }
}
