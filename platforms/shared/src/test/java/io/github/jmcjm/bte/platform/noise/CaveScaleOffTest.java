package io.github.jmcjm.bte.platform.noise;

import io.github.jmcjm.bte.config.settings.preset.NoiseCaveSettings;
import io.github.jmcjm.bte.gen.BTEChunkGenerator;
import io.github.jmcjm.bte.interfaces.IUndergroundBiomeMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaveScaleOffTest {

    private static HolderGetter<NormalNoise> noises;
    private static HolderLookup.Provider lookup;
    private static RandomState vanillaState;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        lookup = VanillaRegistries.createWorldLookup();
        noises = lookup.lookupOrThrow(Registries.NOISE);
        vanillaState = RandomState.createForTesting(lookup.lookupOrThrow(Registries.NOISE), 1L,
                lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value());
    }

    @AfterEach
    void unbindCaveMap() {
        BTEChunkGenerator.CURRENT_CAVE_MAP.remove();
    }

    // The scaled density would be 0 everywhere; a slightly negative final offset, as presets use, then carves every block.
    @ParameterizedTest(name = "noodle scale 0 in the {0} carves nothing")
    @CsvSource({"preset, 0.0, 1.0", "underground biome, 1.0, 0.0"})
    void aCaveScaleOfZeroTurnsTheTypeOff(String where, double presetScale, float biomeScale) {
        bindBiomeScale(IUndergroundBiomeMap.CAVE_NOODLE, biomeScale);
        DensityFunction noodle = components(settings().noodleScale(presetScale).build()).noodle();
        DensityVolume volume = new DensityVolume(16, 96, 16, 0, -64, 0, 4, 4, 4);
        try (ScopedDensityBuffer values = sample(noodle, volume)) {
            for (int i = 0; i < volume.size(); i++) {
                assertTrue(values.get(i) > 0, where + ": noodle density " + values.get(i) + " at " + i);
            }
        }
    }

    // The 3D scale reaches the roughness added to the 2D spaghetti and, before, the cheese noise's frequency too.
    @ParameterizedTest(name = "3D spaghetti scale 0 in the {0} keeps the 2D spaghetti and the cheese")
    @CsvSource({"preset, 0.0, 1.0", "underground biome, 1.0, 0.0"})
    void aSpaghetti3DScaleOfZeroLeavesThe2DSpaghettiAndTheCheese(String where, double presetScale, float biomeScale) {
        bindBiomeScale(IUndergroundBiomeMap.CAVE_SPAGHETTI3D, biomeScale);
        BTENoiseRouterData.CaveDensityComponents off = components(settings().spaghetti3dScale(presetScale).build());
        BTENoiseRouterData.CaveDensityComponents on = components(settings().build());
        DensityVolume volume = new DensityVolume(64, 48, 64, 0, -64, 0, 4, 8, 4);
        try (ScopedDensityBuffer spaghetti = sample(off.spaghetti(), volume);
             ScopedDensityBuffer cheeseOff = sample(off.cheese(), volume);
             ScopedDensityBuffer cheeseOn = sample(on.cheese(), volume)) {
            boolean carves = false;
            for (int i = 0; i < volume.size(); i++) {
                carves |= spaghetti.get(i) < 0;
                assertEquals(cheeseOn.get(i), cheeseOff.get(i), where + ": cheese at " + i);
            }
            assertTrue(carves, where + ": the 2D spaghetti carves nowhere");
        }
    }

    // NoiseCaveVanillaEvaluation samples the noodle component at every block, so its sub-noises interpolate on their own.
    @Test
    void theNoodleSampledPerBlockIsVanillasNoodle() {
        DensityFunction bte = BTENoiseRouterData.caveDensityComponentsForCarving(noises,
                settings().finalDensityOffset(0.0).build(), "test", -64, 320, false).noodle();
        DensityFunction vanilla = lookup.lookupOrThrow(Registries.DENSITY_FUNCTION)
                .getOrThrow(ResourceKey.create(Registries.DENSITY_FUNCTION, Identifier.withDefaultNamespace("overworld/caves/noodle"))).value();
        DensityVolume volume = new DensityVolume(16, 64, 16, 3, -40, -21);
        try (ScopedDensityBuffer a = sample(bte, volume); ScopedDensityBuffer b = sample(vanilla, volume)) {
            int open = 0;
            for (int i = 0; i < volume.size(); i++) {
                assertEquals(b.get(i), a.get(i), 1e-6, "noodle at " + i);
                open += a.get(i) < 0 ? 1 : 0;
            }
            assertTrue(open > 0, "no noodle in the volume");
        }
    }

    private static NoiseCaveSettings.NoiseCaveSettingsBuilder settings() {
        return NoiseCaveSettings.builder().cavesEnabled(true).noodleScale(1.0).spaghetti2dScale(1.0).spaghetti3dScale(1.0)
                .pillarScale(1.0).finalDensityScale(1.0).finalDensityOffset(-0.05).cheeseOffset(0.35).pillarCutoff(0.15);
    }

    private static void bindBiomeScale(int scaledType, float biomeScale) {
        BTEChunkGenerator.CURRENT_CAVE_MAP.set(new IUndergroundBiomeMap() {
            @Override public int getUndergroundBiomeId(int x, int y, int z) { return 0; }
            @Override public boolean isEmpty() { return false; }
            @Override public float caveScaleAt(int x, int y, int z, int caveType) {
                return caveType == scaledType ? biomeScale : 1.0f;
            }
        });
    }

    private static BTENoiseRouterData.CaveDensityComponents components(NoiseCaveSettings settings) {
        return BTENoiseRouterData.caveDensityComponentsForCarving(noises, settings, "test", -64, 320, true);
    }

    private static ScopedDensityBuffer sample(DensityFunction function, DensityVolume volume) {
        DensityFunction zero = DensityFunctions.zero();
        RandomState state = new RandomState(noises, 1L, false,
                new NoiseRouter(zero, zero, zero, zero, zero, zero, zero, function), vanillaState.verticalAnchors());
        return state.getSampler(function).bind(SamplerContext.builder().build()).sampleVolume(volume);
    }
}
