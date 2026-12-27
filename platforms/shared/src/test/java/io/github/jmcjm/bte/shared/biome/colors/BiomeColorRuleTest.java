package io.github.jmcjm.bte.shared.biome.colors;

import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeVisualSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.biome.BiomeColorRule;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

// A biome file is read and saved as the server does on every start, its rules travel to the client, and the
// colour at a noise value follows the version the setting comes from: 1.12 for GrassColor2/FoliageColor2,
// 1.16.4 for GrassColorControl/FoliageColorControl.
class BiomeColorRuleTest {

    private static final int VANILLA = 0x777777;

    @TempDir
    Path dir;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    // The loader that runs on every preset load reads each biome file and writes it back.
    private BiomeVisualSettings saveRounds(Path file, int rounds) throws Exception {
        Path preset = file.getParent().getParent();
        Files.write(preset.resolve(Constants.DIMENSION_PRESET_CONFIG_FILE), List.of());
        BiomeVisualSettings settings = null;
        for (int i = 0; i < rounds; i++) {
            DimensionPresetConfig config = DimensionPresetConfigLoader.loadPresetConfig(preset);
            settings = BiomeConfigLoader.loadBiomeConfigs(preset, config).getFirst().getVisualSettings();
        }
        return settings;
    }

    private Path biomeFile(String name) throws Exception {
        Path file = dir.resolve("Preset").resolve(Constants.BIOMES_FOLDER).resolve(name);
        Files.createDirectories(file.getParent());
        return file;
    }

    private static BiomeColorRules overTheWire(BiomeVisualSettings settings) {
        BiomeColorsPayload sent = new BiomeColorsPayload(Map.of("bte:test.biome",
            new BiomeColorRules(settings.getGrassColorRule(), settings.getFoliageColorRule())));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        BiomeColorsPayload.CODEC.encode(buf, sent);
        return BiomeColorsPayload.CODEC.decode(buf).rules().get("bte:test.biome");
    }

    private static String colorAt(BiomeColorRule rule, double noise) {
        return rule == null ? "vanilla" : String.format("%06X", rule.apply(noise, VANILLA)).replace("777777", "vanilla");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // 1.12: below -0.1 the first colour, otherwise GrassColor2; an unset first colour is the second one
        "GrassColor: #00FF00;GrassColor2: #FF0000 | -0.5:00FF00 -0.1:FF0000 0.3:FF0000",
        "GrassColor2: #FF0000 | -0.5:FF0000 0.3:FF0000",
        "GrassColor: #00FF00;GrassColor2: #FFFFFF | -0.5:vanilla 0.3:vanilla",
        // 1.16.4: the first layer as written whose maximum is not below the noise, else the vanilla colour
        "GrassColorControl: #112233, -0.4, #445566, 0.2 | -0.5:112233 -0.41:112233 0.0:445566 0.5:vanilla",
        "GrassColorControl: #445566, 0.2, #112233, -0.4 | -0.5:445566 0.5:vanilla",
        // both written: GrassColor2 wins, as when 26.4 read it into the control setting
        "GrassColor: #00FF00;GrassColor2: #FF0000;GrassColorControl: #112233, 0.9 | -0.5:00FF00 0.3:FF0000",
    })
    void grassColourFollowsTheVersionOfItsSetting(String lines, String expected) throws Exception {
        Path file = biomeFile("Test.bc");
        List<String> original = Arrays.asList(lines.split(";"));
        Files.write(file, original);
        BiomeColorRule rule = overTheWire(saveRounds(file, 3)).grass();
        List<String> got = new ArrayList<>();
        for (String point : expected.trim().split(" ")) {
            double noise = Double.parseDouble(point.split(":")[0]);
            got.add(point.split(":")[0] + ":" + colorAt(rule, noise));
        }
        assertEquals(expected.trim(), String.join(" ", got));
        List<String> saved = Files.readAllLines(file);
        for (String line : original) {
            if (line.startsWith("GrassColor2:")) {
                assertEquals(1, saved.stream().filter(line::equals).count(), "kept as written: " + line);
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "FoliageColor: #00FF00;FoliageColor2: #FF0000 | -0.5:00FF00 0.3:FF0000",
        "FoliageColorControl: #112233, -0.4 | -0.5:112233 0.0:vanilla",
    })
    void foliageColourFollowsTheVersionOfItsSetting(String lines, String expected) throws Exception {
        Path file = biomeFile("Leaves.bc");
        Files.write(file, Arrays.asList(lines.split(";")));
        BiomeColorRule rule = overTheWire(saveRounds(file, 3)).foliage();
        List<String> got = new ArrayList<>();
        for (String point : expected.trim().split(" ")) {
            got.add(point.split(":")[0] + ":" + colorAt(rule, Double.parseDouble(point.split(":")[0])));
        }
        assertEquals(expected.trim(), String.join(" ", got));
    }

    // Hex of a payload body after the packet id: another format version, a negative or oversized count, an unknown
    // rule kind, a cut-off rule, bytes left over.
    @ParameterizedTest
    @CsvSource({
        "0201",
        "01FFFFFFFF0F",
        "01FFFF03",
        "01010174090102",
        "01010174010000FF",
        "010101740000FF",
    })
    void unreadablePayloadGivesVanillaColoursAndIsConsumed(String hex) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex)));
        assertEquals(Map.of(), BiomeColorsPayload.CODEC.decode(buf).rules());
        assertEquals(0, buf.readableBytes());
    }
}
