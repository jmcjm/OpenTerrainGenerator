package io.github.jmcjm.bte.shared.biome;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.settings.UndergroundBiomePlacement;
import io.github.jmcjm.bte.gen.biome.UndergroundBiomeResolver;
import io.github.jmcjm.bte.gen.biome.layers.util.CachingLayerContext;
import io.github.jmcjm.bte.gen.biome.layers.util.CachingLayerSampler;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.IClimateSampler;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * /locate biome runs on the server thread, and the server waits for the stronghold rings. Under
 * UndergroundBiomePlacement: Climate every sampled column used to build a terrain noise column for the depth check,
 * even where the answer could not depend on it, which froze the server for minutes in a large preset.
 */
class LocateBiomeTerrainColumnsTest {

    private static final int RADIUS = 1024;
    private static final int STEP = 32;

    private static RandomState randomState;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider lookup = VanillaRegistries.createWorldLookup();
        randomState = RandomState.createForTesting(lookup.lookupOrThrow(Registries.NOISE), 1L,
                lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value());
    }

    @Test
    void searchesWhoseAnswerDoesNotDependOnTheSurfaceBuildNoTerrainColumn() throws Exception {
        DimensionPreset preset = LocalDimensionPresetLoader.loadDimensionPresetsFromDisk(bteRoot()).stream()
                .filter(p -> p.getFolderName().equals("DefaultPreset")).findFirst().orElseThrow();
        List<BiomeConfig> configs = new ArrayList<>();
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            if (!config.getIdentitySettings().isTemplateForBiome()) configs.add(config);
        }
        IBiome[] biomes = new IBiome[configs.size()];
        List<Holder<Biome>> holders = new ArrayList<>();
        HolderOwner<Biome> owner = new HolderOwner<>() {};
        for (int id = 0; id < biomes.length; id++) {
            BiomeSettings settings = configs.get(id);
            biomes[id] = new IBiome() {
                @Override public BiomeSettings getBiomeSettings() { return settings; }
                @Override public float getTemperatureAt(int x, int y, int z) { return 0.5f; }
            };
            holders.add(Holder.Reference.createStandAlone(owner, ResourceKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath("bte_test", "biome_" + id))));
        }
        int plains = idOf(configs, "Plains");
        int mushroomFields = idOf(configs, "Mushroom Fields");
        int deepDark = idOf(configs, "DeepDark");

        // Inside Deep Dark's climate box everywhere, so the depth decides at every column.
        IClimateSampler climate = new IClimateSampler() {
            @Override public double temperature(int x, int z) { return 0.0; }
            @Override public double humidity(int x, int z) { return 0.0; }
            @Override public double continentalness(int x, int z) { return 0.0; }
            @Override public double erosion(int x, int z) { return -0.5; }
            @Override public double weirdness(int x, int z) { return 0.0; }
            // Vanilla's terrain high enough that Deep Dark, on vanilla's depth, reaches the search's Y 0.
            @Override public double offset(int x, int z) { return 0.3; }
        };
        TestProvider provider = new TestProvider(holders);
        provider.possibleBiomes();
        set(provider, "layer", ThreadLocal.withInitial(
                () -> new CachingLayerContext(1024, 1L, 0L).createSampler((x, z) -> plains)));
        set(provider, "undergroundResolver",
                new UndergroundBiomeResolver(biomes, 1L, climate, UndergroundBiomePlacement.Climate));
        AtomicInteger terrainColumns = new AtomicInteger();
        provider.setSurfaceHeightEstimator((x, z) -> 200);
        provider.setSolidSurfaceHeightEstimator((x, z) -> {
            terrainColumns.incrementAndGet();
            return 200;
        }, 320);
        LevelReader level = (LevelReader) Proxy.newProxyInstance(LevelReader.class.getClassLoader(),
                new Class<?>[] { LevelReader.class }, (proxy, method, args) -> switch (method.getName()) {
                    case "getMinY" -> -64;
                    case "getHeight" -> 384;
                    case "getMaxY" -> 319;
                    default -> throw new UnsupportedOperationException(method.getName());
                });

        Holder<Biome> missing = holders.get(mushroomFields);
        assertNull(provider.findClosestBiome3d(BlockPos.ZERO, RADIUS, STEP, 64, missing::equals, randomState, level));
        assertEquals(0, terrainColumns.get());

        Holder<Biome> cave = holders.get(deepDark);
        Pair<BlockPos, Holder<Biome>> found = provider.findClosestBiome3d(BlockPos.ZERO, RADIUS, STEP, 64, cave::equals,
                randomState, level);
        assertNotNull(found);
        BlockPos at = found.getFirst();
        assertEquals(cave, provider.getNoiseBiome(QuartPos.fromBlock(at.getX()), QuartPos.fromBlock(at.getY()),
                QuartPos.fromBlock(at.getZ())));

        // A stronghold ring: every quart of a 57x57 square at Y 0, surface and cave biome both allowed.
        terrainColumns.set(0);
        Holder<Biome> surface = holders.get(plains);
        Pair<BlockPos, Holder<Biome>> ring = provider.findBiomeHorizontal(0, 0, 0, 112,
                biome -> biome.equals(surface) || biome.equals(cave), RandomSource.create(7L), randomState);
        // Only the positions the draw keeps (about ln 3249) are resolved in full, for the biome they return.
        assertTrue(terrainColumns.get() < 57 * 57 / 100, terrainColumns.get() + " terrain columns");
        assertNotNull(ring);
        at = ring.getFirst();
        assertEquals(provider.getNoiseBiome(QuartPos.fromBlock(at.getX()), 0, QuartPos.fromBlock(at.getZ())),
                ring.getSecond());
    }

    private static int idOf(List<BiomeConfig> configs, String name) {
        for (int id = 0; id < configs.size(); id++) {
            if (configs.get(id).getIdentitySettings().getBiomeName().equals(name)) return id;
        }
        throw new IllegalStateException("DefaultPreset has no biome " + name);
    }

    private static Path bteRoot() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.isDirectory(dir.resolve("resources/DimensionPresets/DefaultPreset"))) return dir.resolve("resources");
        }
        throw new IllegalStateException("resources/DimensionPresets not found above the working directory");
    }

    private static void set(Object target, String field, Object value) throws ReflectiveOperationException {
        Field f = SharedBTEBiomeProvider.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    private static final class TestProvider extends SharedBTEBiomeProvider {
        private final List<Holder<Biome>> holders;

        TestProvider(List<Holder<Biome>> holders) {
            super("DefaultPreset", 1L);
            this.holders = holders;
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() {
            for (int id = 0; id < this.holders.size(); id++) getKeyLookup().put(id, this.holders.get(id));
            return this.holders.stream();
        }

        @Override
        protected MapCodec<? extends BiomeSource> codec() {
            return null;
        }
    }
}
