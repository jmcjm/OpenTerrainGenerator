package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.config.settings.preset.PortalColors;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class PortalTargetResolverTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
    }

    @Test
    void targetsBeyondTheLastColorShareTheirsAndAreStillTold(@TempDir Path folder) throws IOException {
        List<DimensionPreset> presets = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            Path preset = Files.createDirectories(folder.resolve("Preset %02d".formatted(i)));
            Files.writeString(preset.resolve("DimensionPresetConfig.ini"), "PortalColor: " + (i % 2 == 0 ? "Gold" : "Red") + "\n");
            presets.add(LocalDimensionPresetLoader.loadPreset(preset));
        }

        List<String> keys = assertTimeoutPreemptively(Duration.ofSeconds(20), () -> keys(presets));

        // As in every version: the configured color, or the next free one
        List<String> colors = List.of("gold", "red", "green", "white", "grey", "yellow", "lightblue", "default", "lightgreen",
                "beige", "orange", "black", "pink", "blue", "crystalblue", "darkblue", "darkgreen", "darkred", "emerald", "flame");
        assertEquals(PortalColors.COLORS.size(), colors.size());
        assertEquals(colors, keys(presets.subList(0, 20)));
        assertEquals(colors, keys.subList(0, 20));
        assertEquals(List.of("gold|otg:preset_20", "red|otg:preset_21", "gold|otg:preset_22", "red|otg:preset_23", "gold|otg:preset_24"),
                keys.subList(20, 25));
    }

    private static List<String> keys(List<DimensionPreset> presets) {
        return PortalTargetResolver.resolveTargets(null, presets).stream().map(PortalTarget::portalKey).toList();
    }
}
