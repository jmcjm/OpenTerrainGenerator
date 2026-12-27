package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.presets.PresetBanner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannerFileTest {

    @TempDir
    Path folder;

    private Path png(String name, int width, int height) throws Exception {
        Path file = folder.resolve(name);
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", file.toFile());
        return file;
    }

    private String refused(Path picture, Path banner) {
        return assertThrows(BannerFile.BadPictureException.class, () -> BannerFile.set(picture, banner)).getMessage();
    }

    @Test
    void onlyAPictureThatCanBeShownReplacesTheBanner() throws Exception {
        Path banner = folder.resolve("banner.png");
        Path good = png("good.png", 40, 20);
        BannerFile.set(good, banner);
        assertArrayEquals(Files.readAllBytes(good), Files.readAllBytes(banner));

        byte[] bytes = Files.readAllBytes(good);
        Path cutOff = Files.write(folder.resolve("cut.png"), Arrays.copyOf(bytes, bytes.length / 2));
        Path text = Files.writeString(folder.resolve("text.png"), "This is not a picture, only a text with this ending.");
        Path empty = Files.write(folder.resolve("empty.png"), new byte[0]);
        // The size at the start of the file is what would be decoded.
        Path huge = Files.write(folder.resolve("huge.png"), ByteBuffer.wrap(bytes.clone()).putInt(16, 100_000).array());
        Path large = folder.resolve("large.png");
        try (var channel = java.nio.channels.FileChannel.open(large, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE)) {
            channel.write(ByteBuffer.wrap(bytes), (BannerFile.MAX_MEGABYTES << 20) + 1L);
        }
        assertEquals("not_png", refused(cutOff, banner));
        assertEquals("not_png", refused(text, banner));
        assertEquals("not_png", refused(empty, banner));
        assertEquals("too_wide", refused(huge, banner));
        assertEquals("too_wide", refused(png("wide.png", BannerFile.MAX_PIXELS + 1, 1), banner));
        assertEquals("too_large", refused(large, banner));
        assertArrayEquals(bytes, Files.readAllBytes(banner));
    }

    @Test
    void theBannerGoesWithTheLastWorldPresetThatHasIt() throws Exception {
        Path worlds = Files.createDirectories(folder.resolve("WorldPresets"));
        Path first = Files.writeString(worlds.resolve("a.yaml"), "DisplayName: A"), second = Files.writeString(worlds.resolve("a.yml"), "DisplayName: B");
        Path banner = PresetBanner.of(first, true);
        BannerFile.set(png("good.png", 4, 2), banner);
        WorldPresetOperations.delete(second);
        assertTrue(Files.exists(banner));
        WorldPresetOperations.delete(first);
        assertFalse(Files.exists(banner));
    }
}
