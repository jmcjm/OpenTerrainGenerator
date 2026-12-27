package io.github.jmcjm.bte.client.preview.biome;

import io.github.jmcjm.bte.client.preview.PreviewRenderer;
import io.github.jmcjm.bte.client.preview.world.PreviewWorld;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BiomePreviewViewTest {

    /** Meshes are made while the game draws a frame, where an exception ends it. */
    @Test
    void saysSoWhenABlockCannotBeDrawn() {
        boolean[] released = {false};
        BiomePreviewView view = new BiomePreviewView();
        view.show(new PreviewRenderer(new PreviewWorld()) {
            @Override
            public boolean compileQueued(long nanos) {
                throw new IllegalStateException("model of another mod");
            }

            @Override
            public void releaseBuffers() {
                released[0] = true;
            }
        });

        view.compileMeshes(1);

        assertEquals("Failed: model of another mod", view.status());
        assertTrue(released[0]);
    }
}
