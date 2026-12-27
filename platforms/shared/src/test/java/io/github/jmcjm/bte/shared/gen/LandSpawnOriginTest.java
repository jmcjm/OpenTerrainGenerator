package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.MapCodec;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.gen.biome.layers.util.CachingLayerContext;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.presets.LocalDimensionPresetLoader;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Vanilla started its spawn search at chunk 0,0 for every BTE world, so a world whose origin lay in the
 * preset's ocean spawned the player in the sea.
 */
class LandSpawnOriginTest {

    @Test
    void anOriginInTheOceanMovesToTheClosestLandOutsideTheOceanAndItsIsles() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        DimensionPreset preset = LocalDimensionPresetLoader.loadDimensionPresetsFromDisk(bteRoot()).stream()
                .filter(p -> p.getFolderName().equals("DefaultPreset")).findFirst().orElseThrow();
        List<BiomeConfig> configs = new ArrayList<>();
        for (BiomeConfig config : preset.getBiomeConfigList()) {
            if (!config.getIdentitySettings().isTemplateForBiome()) configs.add(config);
        }
        // A preset reload builds new holders for the same keys; the search is handed the reloaded ones.
        IBiome[] reloaded = new IBiome[configs.size()];
        List<Holder<Biome>> holders = new ArrayList<>();
        HolderOwner<Biome> owner = new HolderOwner<>() {};
        for (int id = 0; id < reloaded.length; id++) {
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath("otg_test", "biome_" + id));
            holders.add(Holder.Reference.createStandAlone(owner, key));
            reloaded[id] = new SharedBiome(configs.get(id), null, Holder.Reference.createStandAlone(owner, key));
        }
        int ocean = idOf(configs, "Ocean");
        int mushroomFields = idOf(configs, "Mushroom Fields");
        int plains = idOf(configs, "Plains");

        // Mushroom Fields, an isle in Deep Ocean, itself an isle in Ocean, covers chunk 0,0 and the ring around it.
        TestProvider provider = new TestProvider(holders);
        Field layer = SharedBTEBiomeProvider.class.getDeclaredField("layer");
        layer.setAccessible(true);
        layer.set(provider, ThreadLocal.withInitial(() -> new CachingLayerContext(1024, 1L, 0L).createSampler(
                (x, z) -> Math.abs(x) <= 6 && Math.abs(z) <= 6 ? mushroomFields : x < 32 ? ocean : plains)));

        Set<ResourceKey<Biome>> oceans = LandSpawnOrigin.oceanBiomes(preset.getConfig().getGenerationSettings(), reloaded);
        ChunkPos origin = LandSpawnOrigin.find(provider, oceans);

        // Plains starts at quart 32, chunk 8; its block biomes are zoomed from quarts 31..36, so chunk 9 is the first.
        assertEquals(9, origin.x());
        assertTrue(Math.abs(origin.z()) <= 9, "chunk " + origin + " is not in the closest ring");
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
