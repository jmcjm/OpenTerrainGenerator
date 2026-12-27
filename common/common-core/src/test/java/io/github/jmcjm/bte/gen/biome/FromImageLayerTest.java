package io.github.jmcjm.bte.gen.biome;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.biome.BiomePlan;
import io.github.jmcjm.bte.biome.BiomePlanResolver;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayerData;
import io.github.jmcjm.bte.gen.biome.layers.BiomeLayers;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.test.biome.TestBiome;
import io.github.jmcjm.bte.test.preset.TestDimensionPresetLoader;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * BiomeMode FromImage, from preset files on disk to the sampled biome. The expected values follow
 * OTG 1.16: one pixel is one biome cell (4x4 blocks), pixel (0,0) sits at ImageXOffset/ImageZOffset.
 */
class FromImageLayerTest {

    private static final long SEED = 42L;
    private static final int X_OFFSET = -2;
    private static final int Z_OFFSET = 7;

    // 5 wide, 3 high. '?' is a colour no biome has; the alpha of every pixel in the last column is 0.
    private static final String[] IMAGE = {
            "RGBY?",
            "GBYRR",
            "BYRGO",
    };
    private static final Map<Character, Integer> COLOURS = Map.of(
            'R', 0xFF0000, 'G', 0x00FF00, 'B', 0x0000FF, 'Y', 0xFFFF00, 'O', 0x000080, '?', 0x123456);
    private static final Map<Character, String> BIOMES = Map.of(
            'R', "Red", 'G', "Green", 'B', "Blue", 'Y', "Yellow", 'O', "Ocean");

    @TempDir
    Path root;

    private static final AtomicInteger PICTURE_READS = new AtomicInteger();

    @BeforeAll
    static void startEngine() {
        TestDimensionPresetLoader.initHeadless(Path.of("resources"));
        IIORegistry.getDefaultInstance().registerServiceProvider(new CountingReaderSpi(), ImageReaderSpi.class);
    }

    @ParameterizedTest(name = "{0}: cell {1},{2} of the map is pixel {3},{4}")
    @CsvSource({
            "North, 0, 0, 0, 0", "North, 4, 0, 4, 0", "North, 0, 2, 0, 2", "North, 3, 1, 3, 1",
            "South, 0, 0, 4, 2", "South, 4, 2, 0, 0", "South, 1, 0, 3, 2",
            // West: rotated clockwise, the west edge of the picture faces north.
            "West, 0, 0, 0, 2", "West, 2, 0, 0, 0", "West, 0, 4, 4, 2", "West, 2, 4, 4, 0", "West, 1, 3, 3, 1",
            // East: rotated counter-clockwise, the east edge of the picture faces north.
            "East, 0, 0, 4, 0", "East, 2, 0, 4, 2", "East, 0, 4, 0, 0", "East, 2, 4, 0, 2", "East, 1, 1, 3, 1",
    })
    void orientationTurnsThePicture(String orientation, int mapX, int mapZ, int pixelX, int pixelY) throws IOException {
        Layout layout = load("FillEmpty", orientation, "Fill", COLOURS);
        assertEquals(biomeOfPixel(pixelX, pixelY, "Fill"), layout.biomeAt(X_OFFSET + mapX, Z_OFFSET + mapZ));
    }

    @Test
    void everyPixelIsOneBiomeCell() throws IOException {
        Layout layout = load("FillEmpty", "North", "Fill", COLOURS);
        for (int y = 0; y < IMAGE.length; y++) {
            for (int x = 0; x < IMAGE[y].length(); x++) {
                assertEquals(biomeOfPixel(x, y, "Fill"), layout.biomeAt(X_OFFSET + x, Z_OFFSET + y), "pixel " + x + "," + y);
            }
        }
    }

    @ParameterizedTest(name = "{0}: cell {1},{2} relative to the map is pixel {3},{4}")
    @CsvSource({
            "Repeat, -1, 0, 4, 0", "Repeat, 5, 1, 0, 1", "Repeat, 0, -1, 0, 2", "Repeat, 2, 3, 2, 0", "Repeat, -6, -4, 4, 2",
            "Mirror, -1, 0, 0, 0", "Mirror, 5, 1, 4, 1", "Mirror, 0, -1, 0, 0", "Mirror, 2, 3, 2, 2", "Mirror, 10, 6, 0, 0",
            "Mirror, -6, -4, 4, 2",
    })
    void repeatAndMirrorContinueThePicture(String mode, int mapX, int mapZ, int pixelX, int pixelY) throws IOException {
        Layout layout = load(mode, "North", "Fill", COLOURS);
        assertEquals(biomeOfPixel(pixelX, pixelY, "Fill"), layout.biomeAt(X_OFFSET + mapX, Z_OFFSET + mapZ));
    }

    @ParameterizedTest(name = "{0}: a colour without a biome becomes ImageFillBiome")
    @CsvSource({"FillEmpty", "Repeat", "Mirror"})
    void unknownColourBecomesTheFillBiome(String mode) throws IOException {
        Layout layout = load(mode, "North", "Fill", COLOURS);
        assertEquals("Fill", layout.biomeAt(X_OFFSET + 4, Z_OFFSET));
    }

    @Test
    void fillEmptyPutsTheFillBiomeAroundThePicture() throws IOException {
        Layout layout = load("FillEmpty", "North", "Fill", COLOURS);
        assertEquals("Fill", layout.biomeAt(X_OFFSET - 1, Z_OFFSET));
        assertEquals("Fill", layout.biomeAt(X_OFFSET + 5, Z_OFFSET + 1));
        assertEquals("Fill", layout.biomeAt(X_OFFSET, Z_OFFSET + 3));
        assertEquals("Fill", layout.biomeAt(1000, -1000));
    }

    @Test
    void unknownFillBiomeNameMeansTheDefaultOcean() throws IOException {
        // "Ocean" is an ordinary biome here; the default ocean of this preset is "Sea".
        Layout layout = load("FillEmpty", "North", "Typo", COLOURS, "Sea", ".bc");
        assertEquals("Sea", layout.biomeAt(X_OFFSET - 1, Z_OFFSET));
        assertEquals("Sea", layout.biomeAt(X_OFFSET + 4, Z_OFFSET));
    }

    @Test
    void fillBiomeMayComeFromAFileWithALegacyExtension() throws IOException {
        Layout layout = load("FillEmpty", "North", "Fill", COLOURS, "Ocean", ".biome");
        assertEquals("Fill", layout.biomeAt(X_OFFSET - 1, Z_OFFSET));
    }

    @Test
    void continueNormalGeneratesAroundThePictureAndInItsGaps() throws IOException {
        Layout image = load("ContinueNormal", "North", "Fill", COLOURS);
        Layout normal = loadNormal();
        assertEquals("Red", image.biomeAt(X_OFFSET, Z_OFFSET));
        assertEquals("Ocean", image.biomeAt(X_OFFSET + 4, Z_OFFSET + 2));
        // The gap in the picture ('?') and everything outside it.
        assertEquals(normal.biomeAt(X_OFFSET + 4, Z_OFFSET), image.biomeAt(X_OFFSET + 4, Z_OFFSET));
        for (int x = -40; x < 40; x++) {
            for (int z = -40; z < 40; z++) {
                boolean inside = x >= X_OFFSET && x < X_OFFSET + 5 && z >= Z_OFFSET && z < Z_OFFSET + 3;
                if (!inside) {
                    assertEquals(normal.biomeAt(x, z), image.biomeAt(x, z), "cell " + x + "," + z);
                }
            }
        }
    }

    @Test
    void reloadedPresetUsesItsNewColours() throws IOException {
        assertEquals("Red", load("FillEmpty", "North", "Fill", COLOURS).biomeAt(X_OFFSET, Z_OFFSET));

        Map<Character, Integer> swapped = new HashMap<>(COLOURS);
        swapped.put('R', COLOURS.get('G'));
        swapped.put('G', COLOURS.get('R'));
        Layout reloaded = load("FillEmpty", "North", "Fill", swapped);

        assertEquals("Green", reloaded.biomeAt(X_OFFSET, Z_OFFSET));
        assertEquals("Red", reloaded.biomeAt(X_OFFSET + 1, Z_OFFSET));
    }

    @Test
    void threadsThatStartTogetherDecodeThePictureOnceAndSeeTheSameLayout() throws Exception {
        Layout layout = load("ContinueNormal", "North", "Fill", COLOURS);
        int threads = 8;
        CyclicBarrier start = new CyclicBarrier(threads);
        Callable<List<String>> sampleArea = () -> {
            start.await();
            ILayerSampler sampler = layout.newSampler();
            List<String> out = new ArrayList<>();
            for (int x = -24; x < 24; x++) {
                for (int z = -24; z < 24; z++) {
                    out.add(layout.names.get(sampler.sample(x, z)));
                }
            }
            return out;
        };
        int readsBefore = PICTURE_READS.get();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<List<String>>> results = pool.invokeAll(Collections.nCopies(threads, sampleArea));
            List<String> first = results.get(0).get();
            for (Future<List<String>> result : results) {
                assertEquals(first, result.get());
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, PICTURE_READS.get() - readsBefore, "the picture is decoded once for all threads");
    }

    /**
     * Counts ImageIO reads without touching the layer: ImageIO asks every registered reader whether it can
     * decode a stream, once per read, and this one always declines.
     */
    private static final class CountingReaderSpi extends ImageReaderSpi {
        @Override
        public boolean canDecodeInput(Object source) {
            PICTURE_READS.incrementAndGet();
            return false;
        }

        @Override
        public ImageReader createReaderInstance(Object extension) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String getDescription(Locale locale) {
            return "counts reads";
        }
    }

    private static String biomeOfPixel(int x, int y, String fill) {
        return BIOMES.getOrDefault(IMAGE[y].charAt(x), fill);
    }

    private Layout load(String imageMode, String orientation, String fillBiome, Map<Character, Integer> colours) throws IOException {
        return load(imageMode, orientation, fillBiome, colours, "Ocean", ".bc");
    }

    private Layout load(String imageMode, String orientation, String fillBiome, Map<Character, Integer> colours,
                        String defaultOcean, String fillBiomeExtension) throws IOException {
        Path presetDir = writePreset("FromImage", colours, fillBiomeExtension);
        if (!defaultOcean.equals("Ocean")) {
            writeBiome(presetDir.resolve("Biomes"), defaultOcean, ".bc", 0x101010);
        }
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), presetConfig("FromImage", defaultOcean)
                + "ImageMode: " + imageMode + "\n"
                + "ImageFile: map.png\n"
                + "ImageOrientation: " + orientation + "\n"
                + "ImageFillBiome: " + fillBiome + "\n"
                + "ImageXOffset: " + X_OFFSET + "\n"
                + "ImageZOffset: " + Z_OFFSET + "\n");
        BufferedImage picture = new BufferedImage(IMAGE[0].length(), IMAGE.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < IMAGE.length; y++) {
            for (int x = 0; x < IMAGE[y].length(); x++) {
                int alpha = x == IMAGE[y].length() - 1 ? 0 : 0xFF;
                picture.setRGB(x, y, (alpha << 24) | COLOURS.get(IMAGE[y].charAt(x)));
            }
        }
        ImageIO.write(picture, "png", presetDir.resolve("map.png").toFile());
        return new Layout(LocalDimensionPresetLoader.loadPreset(presetDir));
    }

    private Layout loadNormal() throws IOException {
        Path presetDir = writePreset("Normal", COLOURS, ".bc");
        Files.writeString(presetDir.resolve("DimensionPresetConfig.ini"), presetConfig("Normal", "Ocean"));
        return new Layout(LocalDimensionPresetLoader.loadPreset(presetDir));
    }

    private Path writePreset(String folder, Map<Character, Integer> colours, String fillBiomeExtension) throws IOException {
        Path presetDir = root.resolve("DimensionPresets").resolve(folder);
        Path biomes = presetDir.resolve("Biomes");
        Files.createDirectories(biomes);
        for (Map.Entry<Character, String> biome : BIOMES.entrySet()) {
            writeBiome(biomes, biome.getValue(), ".bc", colours.get(biome.getKey()));
        }
        writeBiome(biomes, "Fill", fillBiomeExtension, 0x777777);
        return presetDir;
    }

    private static void writeBiome(Path biomes, String name, String extension, int colour) throws IOException {
        Files.writeString(biomes.resolve(name + extension), "ConfigVersion: 3\n"
                + "BiomeSize: 2\n"
                + "BiomeRarity: 100\n"
                + String.format("BiomeMapColor: 0x%06X\n", colour));
    }

    private static String presetConfig(String biomeMode, String defaultOcean) {
        return "ConfigVersion: 3\n"
                + "SettingsMode: WriteDisable\n"
                + "BiomeMode: " + biomeMode + "\n"
                + "GenerationDepth: 4\n"
                + "LandRarity: 70\n"
                + "LandSize: 1\n"
                + "OceanBiomeSize: 2\n"
                + "DefaultOceanBiome: " + defaultOcean + "\n"
                + "BiomeGroup(Land, 1, 100, Red, Green, Blue, Yellow)\n";
    }

    /** A preset resolved the way the biome loader does it, without the Minecraft registry. */
    private static final class Layout {
        private final BiomeLayerData data;
        private final Map<Integer, String> names = new HashMap<>();
        private ILayerSampler sampler;

        Layout(DimensionPreset preset) {
            Map<IBiomeResourceLocation, BiomeSettings> byLocation = new LinkedHashMap<>();
            Map<String, BiomeSettings> byName = new HashMap<>();
            for (BiomeConfig config : preset.getBiomeConfigList()) {
                String name = config.getIdentitySettings().getBiomeName();
                IBiomeResourceLocation location = new BTEBiomeResourceLocation(preset.getFolder(), preset.getRegistryName(), name);
                config.setRegistryKey(location);
                byLocation.put(location, config);
                byName.put(name, config);
            }
            BiomePlan plan = BiomePlanResolver.resolve(preset.getConfig(), byLocation, byName);
            IBiome[] biomes = new IBiome[plan.totalBiomeSlots()];
            for (BiomePlan.BiomeEntry entry : plan.biomeEntries()) {
                biomes[entry.bteBiomeId()] = new TestBiome(entry.settings(), 0.5f);
                this.names.put(entry.bteBiomeId(), entry.settings().getIdentitySettings().getBiomeName());
            }
            this.data = new BiomeLayerData(preset.getFolder(), preset.getConfig(), plan.oceanBiomeConfig(),
                    plan.oceanTemperatures(), plan.groupRegistry(), plan.biomeDepths(), plan.groupDepths(),
                    plan.isleBiomesAtDepth(), plan.borderBiomesAtDepth(), plan.biomeIdsByName(), plan.biomeColorMap(), biomes);
        }

        ILayerSampler newSampler() {
            return BiomeLayers.create(SEED, this.data, BTE.getEngine().getLogger());
        }

        String biomeAt(int cellX, int cellZ) {
            if (this.sampler == null) {
                this.sampler = newSampler();
            }
            return this.names.get(this.sampler.sample(cellX, cellZ));
        }
    }
}
