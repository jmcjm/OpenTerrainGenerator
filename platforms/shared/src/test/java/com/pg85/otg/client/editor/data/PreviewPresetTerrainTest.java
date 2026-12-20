package com.pg85.otg.client.editor.data;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PreviewPresetTerrainTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // An upstream 1.20.1 preset carries only WorldHeightScale; ConfigLoader pads the missing Bits key with its default 7.
    @Test
    void previewOfUpstreamOnlyPresetUsesTheScaleWorldgenUses(@TempDir Path dir) throws Exception {
        Path ini = dir.resolve("WorldConfig.ini");
        Files.write(ini, List.of("SettingsMode: WriteDisable", "WorldHeightScale: 256"));
        ConfigLoader.LoadResult loaded = ConfigLoader.load(ini, PropertyExtractor.extractPresetDefinitions());

        var setup = BiomeHeightmapGenerator.buildPipeline(List.of(),
                BiomeHeightmapGenerator.presetTerrain(ini, loaded.rawLines()), 1L);

        assertEquals(33, setup.pipeline().surfaceSections(), 0.0);
    }
}
