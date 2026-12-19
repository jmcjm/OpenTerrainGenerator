package com.pg85.otg.platform.noise;

import com.pg85.otg.config.settings.preset.NoiseCaveSettings;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.interfaces.IUndergroundBiomeMap;
import it.unimi.dsi.fastutil.floats.FloatList;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.OverworldBiomeBuilder;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseRouterData;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;
import net.minecraft.world.level.levelgen.material.rule.OreVeinRule;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.util.List;

/**
 * Partial reimplementation of NoiseRouterData.overworld with tunable cave scales.
 * Uses vanilla noise keys but applies per-component scaling and offsets from preset.
 * Cell size of every upscaled (linearly interpolated) function matches the OTG noise settings (4 x 8 blocks).
 */
public class OTGNoiseRouterData {

    /**
     * Debug container: individual cave density functions per type.
     * Evaluate each separately to determine which cave type carved a given block.
     */
    public record CaveDensityComponents(
            DensityFunction spaghetti,
            DensityFunction cheese,
            DensityFunction noodle,
            DensityFunction entrances,
            DensityFunction combined
    ) {}

    private static final int CELL_XZ = 4;
    private static final int CELL_Y = 8;

    private static Identifier rl(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private static Identifier noiseRl(String presetName, String path) {
        return Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, presetName + "/" + path);
    }

    private static Holder<NormalNoise> noiseHolder(HolderGetter<NormalNoise> noise, String presetName, String path) {
        if (presetName == null) {
            // Use vanilla minecraft: namespace keys (for caveDensityForCarving with randomState.noises)
            return noise.getOrThrow(ResourceKeyUtil.noise(Identifier.withDefaultNamespace(path)));
        }
        return noise.getOrThrow(ResourceKeyUtil.noise(noiseRl(presetName, path)));
    }

    public static NoiseRouter overworld(
            HolderGetter<DensityFunction> df,
            HolderGetter<NormalNoise> noise,
            NoiseCaveSettings settings,
            String presetName,
            boolean large,
            boolean amplified
    ) {
        DensityFunction shiftX = get(df, rl("shift_x"));
        DensityFunction shiftZ = get(df, rl("shift_z"));

        DensityFunction temperature = DensityFunctions.shiftedNoise2d(shiftX, shiftZ, 0.25, noise.getOrThrow(large ? Noises.TEMPERATURE_LARGE : Noises.TEMPERATURE));
        DensityFunction vegetation = DensityFunctions.shiftedNoise2d(shiftX, shiftZ, 0.25, noise.getOrThrow(large ? Noises.VEGETATION_LARGE : Noises.VEGETATION));

        DensityFunction continents = get(df, rl(large ? "overworld_large_biomes/continents" : "overworld/continents"));
        DensityFunction erosion = get(df, rl(large ? "overworld_large_biomes/erosion" : "overworld/erosion"));
        DensityFunction ridges = get(df, rl("overworld/ridges"));

        DensityFunction depth = get(df, rl(terrainFunction("depth", large, amplified)));
        DensityFunction slopedCheese = get(df, rl(terrainFunction("sloped_cheese", large, amplified)));

        DensityFunction y = get(df, rl("y"));
        DensityFunction spaghettiRough = scaleDF(spaghettiRoughnessFunction(noise, presetName), settings.getSpaghetti3dScale());
        DensityFunction spaghetti2d = scaleDF(spaghetti2D(noise, presetName), settings.getSpaghetti2dScale());
        DensityFunction entrances = scaleDF(entrances(spaghettiRough, noise, presetName), settings.getSpaghetti3dScale());
        DensityFunction noodle = scaleDF(noodle(y, noise, presetName), settings.getNoodleScale());
        DensityFunction pillars = scaleDF(pillars(noise, presetName), settings.getPillarScale());

        DensityFunction caveCheese = DensityFunctions.min(slopedCheese, DensityFunctions.mul(DensityFunctions.constant(5.0F), entrances));
        DensityFunction underground = underground(noise, presetName, slopedCheese, spaghetti2d, spaghettiRough, entrances, pillars, settings);

        DensityFunction caves = DensityFunctions.rangeChoice(slopedCheese, -1000000.0F, 1.5625F, caveCheese, underground);
        DensityFunction finalDensity = DensityFunctions.min(postProcess(slideOverworld(amplified, caves)), noodle);

        if (!settings.isCavesEnabled()) {
            finalDensity = DensityFunctions.constant(1.0F);
        } else {
            finalDensity = DensityFunctions.add(
                    DensityFunctions.mul(finalDensity, DensityFunctions.constant((float) settings.getFinalDensityScale())),
                    DensityFunctions.constant((float) settings.getFinalDensityOffset())
            );
        }

        return new NoiseRouter(
                temperature,
                vegetation,
                continents,
                erosion,
                depth,
                ridges,
                // Pre-26.1 OTG fed its own copy of vanilla's initial density into this slot;
                // 26.1 replaced the slot with a surface height, which vanilla registers ready-made.
                get(df, rl(terrainFunction("chunk_surface_level", large, amplified))),
                // Until 26.1 NoiseChunk added the beardifier to final_density implicitly.
                DensityFunctions.add(finalDensity, DensityFunctions.beardifier())
        );
    }

    /** Vanilla overworld router, from the density functions vanilla registers. */
    public static NoiseRouter vanillaOverworld(HolderGetter<DensityFunction> df, boolean large, boolean amplified) {
        return new NoiseRouter(
                get(df, rl(large ? "overworld_large_biomes/temperature" : "overworld/temperature")),
                get(df, rl(large ? "overworld_large_biomes/vegetation" : "overworld/vegetation")),
                get(df, rl(large ? "overworld_large_biomes/continents" : "overworld/continents")),
                get(df, rl(large ? "overworld_large_biomes/erosion" : "overworld/erosion")),
                get(df, rl(terrainFunction("depth", large, amplified))),
                get(df, rl("overworld/ridges")),
                get(df, rl(terrainFunction("chunk_surface_level", large, amplified))),
                get(df, rl(terrainFunction("final_density", large, amplified)))
        );
    }

    /**
     * Aquifer functions, which left the router in 26.1. A null presetName selects the vanilla
     * noises; otherwise the preset's own aquifer noises are used. The deep dark exclusion and
     * the preliminary surface level are the vanilla ones, as on 1.21.1, where the aquifer
     * derived both from vanilla erosion/depth and the vanilla surface estimate.
     */
    public static Aquifer.Config aquifers(
            HolderGetter<DensityFunction> df,
            HolderGetter<NormalNoise> noise,
            String presetName,
            boolean large,
            boolean amplified
    ) {
        DensityFunction erosion = get(df, rl(large ? "overworld_large_biomes/erosion" : "overworld/erosion"));
        DensityFunction depth = get(df, rl(terrainFunction("depth", large, amplified)));
        return new Aquifer.Config(
                DensityFunctions.noise(aquiferNoise(noise, presetName, "aquifer_barrier", Noises.AQUIFER_BARRIER), 0.5),
                DensityFunctions.noise(aquiferNoise(noise, presetName, "aquifer_floodedness", Noises.AQUIFER_FLUID_LEVEL_FLOODEDNESS), 0.67),
                DensityFunctions.noise(aquiferNoise(noise, presetName, "aquifer_spread", Noises.AQUIFER_FLUID_LEVEL_SPREAD), 0.7142857142857143),
                DensityFunctions.noise(aquiferNoise(noise, presetName, "aquifer_lava", Noises.AQUIFER_LAVA)),
                OverworldBiomeBuilder.deepDarkRegion(erosion, depth),
                get(df, rl(terrainFunction("preliminary_surface_level", large, amplified)))
        );
    }

    private static Holder<NormalNoise> aquiferNoise(
            HolderGetter<NormalNoise> noise, String presetName, String presetPath, ResourceKey<NormalNoise> vanillaKey
    ) {
        // OTG names its aquifer noises differently from vanilla, so the null fallback of
        // noiseHolder() would look up keys vanilla does not have.
        return presetName == null ? noise.getOrThrow(vanillaKey) : noiseHolder(noise, presetName, presetPath);
    }

    /**
     * Copper and iron ore vein rules, which left the router in 26.1 and became material rules.
     * Null settings select the vanilla vein functions. Otherwise the 1.21.1 OTG vein functions
     * (preset noises, preset vein Y range) are rebuilt in the shape vanilla's OreVeinRule
     * expects: a vein density that is positive inside a vein, richness, and a filler gap that
     * is negative where ore may replace filler.
     */
    public static List<MaterialRule> oreVeinRules(
            HolderGetter<DensityFunction> df,
            HolderGetter<NormalNoise> noise,
            NoiseCaveSettings settings,
            String presetName
    ) {
        if (settings == null) {
            DensityFunction richness = get(df, NoiseRouterData.ORE_VEIN_RICHNESS.identifier());
            DensityFunction gap = get(df, NoiseRouterData.ORE_VEIN_GAP.identifier());
            return List.of(
                    OreVeinRule.VeinType.COPPER.create(get(df, NoiseRouterData.ORE_VEIN_COPPER_DENSITY.identifier()), richness, gap),
                    OreVeinRule.VeinType.IRON.create(get(df, NoiseRouterData.ORE_VEIN_IRON_DENSITY.identifier()), richness, gap)
            );
        }

        DensityFunction y = get(df, rl("y"));
        int minY = settings.getVeinMinY();
        int maxY = settings.getVeinMaxY();
        DensityFunction veinToggle = DensityFunctions.cache(
                yLimitedInterpolatable(y, DensityFunctions.noise(noiseHolder(noise, presetName, "ore_veininess"), 1.5, 1.5), minY, maxY, 0));
        DensityFunction veinA = yLimitedInterpolatable(y, DensityFunctions.noise(noiseHolder(noise, presetName, "ore_vein_a"), 4.0, 4.0), minY, maxY, 0).abs();
        DensityFunction veinB = yLimitedInterpolatable(y, DensityFunctions.noise(noiseHolder(noise, presetName, "ore_vein_b"), 4.0, 4.0), minY, maxY, 0).abs();
        // 1.21.1 vein_ridged was max(a, b) - 0.08 and had to be negative; the 26.3 mask is its negation.
        DensityFunction veinMask = DensityFunctions.cache(DensityFunctions.rangeChoice(
                veinToggle, -0.4F, 0.4F, DensityFunctions.constant(-1.0F),
                DensityFunctions.constant(0.08F).sub(DensityFunctions.max(veinA, veinB))));
        DensityFunction richness = DensityFunctions.clampedMap(veinToggle.abs(), 0.4F, 0.6F, 0.1F, 0.3F);
        // 1.21.1 placed ore where vein_gap > -0.3; OreVeinRule places it where filler_gap < 0.
        DensityFunction gap = DensityFunctions.constant(-0.3F).sub(DensityFunctions.noise(noiseHolder(noise, presetName, "ore_gap")));
        return List.of(
                OreVeinRule.VeinType.COPPER.create(oreVeinDensity(OreVeinRule.VeinType.COPPER, y, veinToggle, veinMask, true), richness, gap),
                OreVeinRule.VeinType.IRON.create(oreVeinDensity(OreVeinRule.VeinType.IRON, y, veinToggle, veinMask, false), richness, gap)
        );
    }

    /** Same shape as vanilla NoiseRouterData.createOreVeinDensity. */
    private static DensityFunction oreVeinDensity(
            OreVeinRule.VeinType type, DensityFunction y, DensityFunction toggle, DensityFunction veinMask, boolean whenTogglePositive
    ) {
        DensityFunction noVein = DensityFunctions.constant(-1.0F);
        DensityFunction distanceFromEdge = DensityFunctions.min(DensityFunctions.constant(type.maxY).sub(y), y.sub(type.minY));
        DensityFunction edgeRoundoff = DensityFunctions.clampedMap(distanceFromEdge, 0.0F, 20.0F, -0.2F, 0.0F);
        DensityFunction veininess = whenTogglePositive ? toggle : toggle.negate();
        return DensityFunctions.rangeChoice(
                y, type.minY, type.maxY,
                DensityFunctions.rangeChoice(
                        veinMask, 0.0F, 1000000.0F,
                        DensityFunctions.rangeChoice(veininess.sub(0.4F).add(edgeRoundoff), 0.0F, 1000000.0F, DensityFunctions.constant(0.7F), noVein),
                        noVein),
                noVein);
    }

    private static String terrainFunction(String name, boolean large, boolean amplified) {
        return (large ? "overworld_large_biomes/" : (amplified ? "overworld_amplified/" : "overworld/")) + name;
    }

    private static DensityFunction underground(
            HolderGetter<NormalNoise> noise,
            String presetName,
            DensityFunction slopedCheese,
            DensityFunction spaghetti2d,
            DensityFunction spaghettiRough,
            DensityFunction entrances,
            DensityFunction pillars,
            NoiseCaveSettings settings
    ) {
        DensityFunction caveLayer = DensityFunctions.noise(noiseHolder(noise, presetName, "cave_layer"), 8.0);
        DensityFunction layer = DensityFunctions.mul(DensityFunctions.constant(4.0F), caveLayer.square());
        DensityFunction caveCheese = DensityFunctions.noise(
                noiseHolder(noise, presetName, "cave_cheese"),
                0.6666666666666666 * settings.getSpaghetti3dScale()
        );
        DensityFunction cheese = DensityFunctions.add(
                DensityFunctions.add(DensityFunctions.constant(0.27F), caveCheese).clamp(-1.0F, 1.0F),
                DensityFunctions.add(DensityFunctions.constant(1.5F), DensityFunctions.mul(DensityFunctions.constant(-0.64F), slopedCheese)).clamp(0.0F, 0.5F)
        );
        DensityFunction mix = DensityFunctions.add(layer, cheese);
        DensityFunction min = DensityFunctions.min(DensityFunctions.min(mix, entrances), DensityFunctions.add(spaghetti2d, spaghettiRough));

        DensityFunction pillar = DensityFunctions.rangeChoice(pillars, -1000000.0F, 0.03F, DensityFunctions.constant(-1000000.0F), pillars);
        return DensityFunctions.max(min, pillar);
    }

    public static DensityFunction caveDensity(
            HolderGetter<DensityFunction> df,
            HolderGetter<NormalNoise> noise,
            NoiseCaveSettings settings,
            String presetName,
            boolean large,
            boolean amplified
    ) {
        DensityFunction slopedCheese = get(df, rl(large ? "overworld_large_biomes/sloped_cheese" : (amplified ? "overworld_amplified/sloped_cheese" : "overworld/sloped_cheese")));

        DensityFunction y = get(df, rl("y"));
        DensityFunction spaghettiRough = scaleDF(spaghettiRoughnessFunction(noise, presetName), settings.getSpaghetti3dScale());
        DensityFunction spaghetti2d = scaleDF(spaghetti2D(noise, presetName), settings.getSpaghetti2dScale());
        DensityFunction entrances = scaleDF(entrances(spaghettiRough, noise, presetName), settings.getSpaghetti3dScale());
        DensityFunction noodle = scaleDF(noodle(y, noise, presetName), settings.getNoodleScale());
        DensityFunction pillars = scaleDF(pillars(noise, presetName), settings.getPillarScale());

        DensityFunction caveCheese = DensityFunctions.min(slopedCheese, DensityFunctions.mul(DensityFunctions.constant(5.0F), entrances));
        DensityFunction underground = underground(noise, presetName, slopedCheese, spaghetti2d, spaghettiRough, entrances, pillars, settings);

        DensityFunction caves = DensityFunctions.rangeChoice(slopedCheese, -1000000.0F, 1.5625F, caveCheese, underground);
        DensityFunction caveDensity = DensityFunctions.min(caves, noodle);

        if (!settings.isCavesEnabled()) {
            return DensityFunctions.constant(1.0F);
        }

        return DensityFunctions.add(
                DensityFunctions.mul(caveDensity, DensityFunctions.constant((float) settings.getFinalDensityScale())),
                DensityFunctions.constant((float) settings.getFinalDensityOffset())
        );
    }

    /**
     * Standalone cave density for carving into OTG terrain.
     * Completely independent of vanilla terrain shape — no slopedCheese, no rangeChoice.
     * Each cave type is built directly from noise functions and combined.
     * Result: negative = cave, positive = solid.
     */
    public static DensityFunction caveDensityForCarving(
            HolderGetter<NormalNoise> noise,
            NoiseCaveSettings settings,
            String presetName,
            int minY,
            int maxY
    ) {
        if (!settings.isCavesEnabled()) {
            return DensityFunctions.constant(1.0F);
        }

        DensityFunction y = DensityFunctions.yClampedGradient(minY, maxY, (float) minY, (float) maxY);

        // === Individual cave components (all terrain-independent) ===
        // Pass null as presetName to use vanilla minecraft: noise keys from randomState.noises
        DensityFunction spaghettiRough = scaleDF(spaghettiRoughnessFunction(noise, null), settings.getSpaghetti3dScale());
        DensityFunction spaghetti2d = scaleDF(spaghetti2D(noise, null), settings.getSpaghetti2dScale());
        DensityFunction entranceFunc = scaleDF(entrances(spaghettiRough, noise, null), settings.getSpaghetti3dScale());
        DensityFunction noodleFunc = scaleDF(noodle(y, noise, null), settings.getNoodleScale());
        DensityFunction pillarsFunc = scaleDF(pillars(noise, null), settings.getPillarScale());

        // === Spaghetti + entrance tunnels (all depths) ===
        DensityFunction spaghettiCaves = DensityFunctions.min(
                DensityFunctions.add(spaghetti2d, spaghettiRough),
                entranceFunc
        );

        // === Cheese caves (large caverns) ===
        // Cheese suppression moved to carveWithNoise() for surface-relative behavior.
        DensityFunction caveLayer = DensityFunctions.noise(noiseHolder(noise, null, "cave_layer"), 8.0);
        DensityFunction layer = DensityFunctions.mul(DensityFunctions.constant(4.0F), caveLayer.square());
        DensityFunction caveCheeseNoise = DensityFunctions.noise(
                noiseHolder(noise, null, "cave_cheese"),
                0.6666666666666666 * settings.getSpaghetti3dScale()
        );
        // NoiseCaveCheeseOffset: vanilla 0.27, OTG default 0.35 (slightly smaller cheese caverns).
        DensityFunction cheese = DensityFunctions.add(DensityFunctions.constant((float) settings.getCheeseOffset()), caveCheeseNoise).clamp(-1.0F, 1.0F);
        DensityFunction cheeseCaves = DensityFunctions.add(layer, cheese);

        // === Combine all cave types (min = most aggressive carving wins) ===
        // NoiseCaveBottomSlide: vanilla's bottom slide, on everything but the noodle caves.
        DensityFunction allCaves = bottomSlide(settings, minY, DensityFunctions.min(spaghettiCaves, cheeseCaves));
        allCaves = DensityFunctions.min(allCaves, noodleFunc);

        // Pillars: positive values inside pillar areas prevent carving.
        // NoiseCavePillarCutoff: vanilla 0.03, OTG default 0.15, where only strong pillar
        // signals form columns, reducing pillar count while keeping the most prominent ones.
        DensityFunction pillarMask = DensityFunctions.rangeChoice(
                pillarsFunc, -1000000.0F, (float) settings.getPillarCutoff(),
                DensityFunctions.constant(-1000000.0F), pillarsFunc
        );
        allCaves = DensityFunctions.max(allCaves, pillarMask);

        // Suppress caves near bedrock
        DensityFunction bedrockProtection = DensityFunctions.yClampedGradient(minY, minY + 5, 0.2F, 0.0F);
        allCaves = DensityFunctions.add(allCaves, bedrockProtection);

        // Surface suppression moved to carveWithNoise() for surface-relative behavior.
        // See OTGFabricChunkGenerator.carveWithNoise() for breakthrough logic.

        DensityFunction scaled = DensityFunctions.add(
                DensityFunctions.mul(allCaves, DensityFunctions.constant((float) settings.getFinalDensityScale())),
                DensityFunctions.constant((float) settings.getFinalDensityOffset())
        );

        return scaled;
    }

    /**
     * Debug version: returns individual density functions per cave type for visual debugging.
     * Each component has bedrock protection and final scaling applied independently.
     */
    public static CaveDensityComponents caveDensityComponentsForCarving(
            HolderGetter<NormalNoise> noise,
            NoiseCaveSettings settings,
            String presetName,
            int minY,
            int maxY,
            boolean regionScaling
    ) {
        DensityFunction one = DensityFunctions.constant(1.0F);
        if (!settings.isCavesEnabled()) {
            return new CaveDensityComponents(one, one, one, one, one);
        }

        DensityFunction y = DensityFunctions.yClampedGradient(minY, maxY, (float) minY, (float) maxY);

        DensityFunction spaghettiRough = caveScale(regionScaling, spaghettiRoughnessFunction(noise, null), IUndergroundBiomeMap.CAVE_SPAGHETTI3D, settings.getSpaghetti3dScale());
        DensityFunction spaghetti2d = caveScale(regionScaling, spaghetti2D(noise, null), IUndergroundBiomeMap.CAVE_SPAGHETTI2D, settings.getSpaghetti2dScale());
        DensityFunction entranceFunc = caveScale(regionScaling, entrances(spaghettiRough, noise, null), IUndergroundBiomeMap.CAVE_SPAGHETTI3D, settings.getSpaghetti3dScale());
        DensityFunction noodleFunc = caveScale(regionScaling, noodle(y, noise, null), IUndergroundBiomeMap.CAVE_NOODLE, settings.getNoodleScale());
        DensityFunction pillarsFunc = caveScale(regionScaling, pillars(noise, null), IUndergroundBiomeMap.CAVE_PILLAR, settings.getPillarScale());

        // Spaghetti (includes entrances)
        DensityFunction spaghettiCaves = DensityFunctions.min(
                DensityFunctions.add(spaghetti2d, spaghettiRough),
                entranceFunc
        );

        // Cheese
        DensityFunction caveLayer = DensityFunctions.noise(noiseHolder(noise, null, "cave_layer"), 8.0);
        DensityFunction layer = DensityFunctions.mul(DensityFunctions.constant(4.0F), caveLayer.square());
        DensityFunction caveCheeseNoise = DensityFunctions.noise(
                noiseHolder(noise, null, "cave_cheese"),
                0.6666666666666666 * settings.getSpaghetti3dScale()
        );
        DensityFunction cheeseAmplitude = regionScaling
                ? DensityFunctions.mul(caveCheeseNoise, new RegionScaleFunction(IUndergroundBiomeMap.CAVE_CHEESE, 1.0))
                : caveCheeseNoise;
        DensityFunction cheese = DensityFunctions.add(DensityFunctions.constant((float) settings.getCheeseOffset()), cheeseAmplitude).clamp(-1.0F, 1.0F);
        DensityFunction cheeseCaves = DensityFunctions.add(layer, cheese);

        // NoiseCaveBottomSlide: vanilla's bottom slide, on everything but the noodle caves.
        spaghettiCaves = bottomSlide(settings, minY, spaghettiCaves);
        cheeseCaves = bottomSlide(settings, minY, cheeseCaves);
        entranceFunc = bottomSlide(settings, minY, entranceFunc);

        // Combined (same as caveDensityForCarving)
        DensityFunction allCaves = DensityFunctions.min(spaghettiCaves, cheeseCaves);
        allCaves = DensityFunctions.min(allCaves, noodleFunc);

        DensityFunction pillarMask = DensityFunctions.rangeChoice(
                pillarsFunc, -1000000.0F, (float) settings.getPillarCutoff(),
                DensityFunctions.constant(-1000000.0F), pillarsFunc
        );
        allCaves = DensityFunctions.max(allCaves, pillarMask);

        DensityFunction bedrockProtection = DensityFunctions.yClampedGradient(minY, minY + 5, 0.2F, 0.0F);

        // Apply bedrock protection + scaling to each component individually
        double scale = settings.getFinalDensityScale();
        double offset = settings.getFinalDensityOffset();

        DensityFunction spaghettiScaled = applyScaling(DensityFunctions.add(spaghettiCaves, bedrockProtection), scale, offset);
        DensityFunction cheeseScaled = applyScaling(DensityFunctions.add(cheeseCaves, bedrockProtection), scale, offset);
        DensityFunction noodleScaled = applyScaling(DensityFunctions.add(noodleFunc, bedrockProtection), scale, offset);
        DensityFunction entrancesScaled = applyScaling(DensityFunctions.add(entranceFunc, bedrockProtection), scale, offset);
        DensityFunction combinedScaled = applyScaling(DensityFunctions.add(allCaves, bedrockProtection), scale, offset);

        return new CaveDensityComponents(spaghettiScaled, cheeseScaled, noodleScaled, entrancesScaled, combinedScaled);
    }

    /**
     * Vanilla's bottom slide ({@code slideOverworld}): over the lowest 24 blocks the density is blended
     * towards 0.1171875, which is solid. Vanilla applies it to the cave term before its 0.64 factor,
     * the same space as OTG's cave density, and leaves the noodle caves outside it. The range is relative
     * to the world's minimum Y, as vanilla's slide is relative to its dimension's. Unlike vanilla, the pillars
     * stay outside the blend: at the lattice corners that keeps the sign with a pillar cutoff above 0, but the
     * interpolation between corners does not, so in the lowest 24 blocks pillars come out slightly thinner than
     * vanilla's.
     */
    private static DensityFunction bottomSlide(NoiseCaveSettings settings, int minY, DensityFunction caves) {
        if (!settings.isBottomSlide()) {
            return caves;
        }
        DensityFunction t = DensityFunctions.yClampedGradient(minY, minY + 24, 0.0F, 1.0F);
        return DensityFunctions.lerp(t, 0.1171875F, caves);
    }

    private static DensityFunction applyScaling(DensityFunction df, double scale, double offset) {
        return DensityFunctions.add(
                DensityFunctions.mul(df, DensityFunctions.constant((float) scale)),
                DensityFunctions.constant((float) offset)
        );
    }

    private static DensityFunction spaghettiRoughnessFunction(HolderGetter<NormalNoise> noise, String presetName) {
        DensityFunction roughness = DensityFunctions.noise(noiseHolder(noise, presetName, "spaghetti_roughness"));
        DensityFunction modulator = DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "spaghetti_roughness_modulator"), 0.0F, -0.1F);
        return DensityFunctions.cache(DensityFunctions.mul(modulator, DensityFunctions.add(roughness.abs(), DensityFunctions.constant(-0.4F))));
    }

    private static DensityFunction entrances(
            DensityFunction spaghettiRoughness,
            HolderGetter<NormalNoise> noise,
            String presetName
    ) {
        DensityFunction rarity = DensityFunctions.cache(DensityFunctions.noise(noiseHolder(noise, presetName, "spaghetti_3d_rarity"), 2.0, 1.0));
        DensityFunction thickness = DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "spaghetti_3d_thickness"), -0.065F, -0.088F);
        DensityFunction spaghetti3d1 = spaghettiRarity3d(rarity, noiseHolder(noise, presetName, "spaghetti_3d_1"));
        DensityFunction spaghetti3d2 = spaghettiRarity3d(rarity, noiseHolder(noise, presetName, "spaghetti_3d_2"));
        DensityFunction spaghetti = DensityFunctions.add(DensityFunctions.max(spaghetti3d1, spaghetti3d2), thickness).clamp(-1.0F, 1.0F);
        DensityFunction caveEntrance = DensityFunctions.noise(noiseHolder(noise, presetName, "cave_entrance"), 0.75, 0.5);
        DensityFunction entrance = DensityFunctions.add(
                DensityFunctions.add(caveEntrance, DensityFunctions.constant(0.37F)), DensityFunctions.yClampedGradient(-10, 30, 0.3F, 0.0F)
        );
        return DensityFunctions.cache(DensityFunctions.min(entrance, DensityFunctions.add(spaghettiRoughness, spaghetti)));
    }

    private static DensityFunction noodle(
            DensityFunction y,
            HolderGetter<NormalNoise> noise,
            String presetName
    ) {
        DensityFunction noodle = yLimitedInterpolatable(
                y, DensityFunctions.noise(noiseHolder(noise, presetName, "noodle"), 1.0, 1.0), -60, 320, -1
        );
        DensityFunction thickness = yLimitedInterpolatable(
                y, DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "noodle_thickness"), 1.0, 1.0, -0.05F, -0.1F), -60, 320, 0
        );
        double spacing = 2.6666666666666665;
        DensityFunction ridgeA = yLimitedInterpolatable(
                y, DensityFunctions.noise(noiseHolder(noise, presetName, "noodle_ridge_a"), spacing, spacing), -60, 320, 0
        );
        DensityFunction ridgeB = yLimitedInterpolatable(
                y, DensityFunctions.noise(noiseHolder(noise, presetName, "noodle_ridge_b"), spacing, spacing), -60, 320, 0
        );
        DensityFunction ridge = DensityFunctions.mul(DensityFunctions.constant(1.5F), DensityFunctions.max(ridgeA.abs(), ridgeB.abs()));
        return DensityFunctions.rangeChoice(noodle, -1000000.0F, 0.0F, DensityFunctions.constant(64.0F), DensityFunctions.add(thickness, ridge));
    }

    private static DensityFunction pillars(HolderGetter<NormalNoise> noise, String presetName) {
        DensityFunction pillar = DensityFunctions.noise(noiseHolder(noise, presetName, "pillar"), 25.0, 0.3);
        DensityFunction rareness = DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "pillar_rareness"), 0.0F, -2.0F);
        DensityFunction thickness = DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "pillar_thickness"), 0.0F, 1.1F);
        DensityFunction pillarValue = DensityFunctions.add(DensityFunctions.mul(pillar, DensityFunctions.constant(2.0F)), rareness);
        return DensityFunctions.cache(DensityFunctions.mul(pillarValue, thickness.cube()));
    }

    private static DensityFunction spaghetti2D(HolderGetter<NormalNoise> noise, String presetName) {
        DensityFunction modulator = DensityFunctions.noise(noiseHolder(noise, presetName, "spaghetti_2d_modulator"), 2.0, 1.0);
        DensityFunction spaghetti = spaghettiRarity2d(modulator, noiseHolder(noise, presetName, "spaghetti_2d"));
        DensityFunction elevation = DensityFunctions.mappedNoise(
                noiseHolder(noise, presetName, "spaghetti_2d_elevation"), 0.0, Math.floorDiv(-64, 8), 8.0F
        );
        DensityFunction thicknessModulator = DensityFunctions.cache(
                DensityFunctions.mappedNoise(noiseHolder(noise, presetName, "spaghetti_2d_thickness"), 2.0, 1.0, -0.6F, -1.3F)
        );
        DensityFunction combined = DensityFunctions.add(elevation, DensityFunctions.yClampedGradient(-64, 320, 8.0F, -40.0F)).abs();
        DensityFunction thickness = DensityFunctions.add(combined, thicknessModulator).cube();
        DensityFunction spaghettiWithThickness = DensityFunctions.add(spaghetti, DensityFunctions.mul(DensityFunctions.constant(0.083F), thicknessModulator));
        return DensityFunctions.max(spaghettiWithThickness, thickness).clamp(-1.0F, 1.0F);
    }

    /**
     * The removed weird_scaled_sampler type_1 (3D spaghetti): the input picks a rarity, and the
     * noise is sampled at 1/rarity frequency and scaled by rarity. Same as vanilla 26.3
     * NoiseRouterData.QuantizedSpaghettiRarity.wrapRarity3d, which is not accessible from here.
     */
    private static DensityFunction spaghettiRarity3d(DensityFunction input, Holder<NormalNoise> noise) {
        return DensityFunctions.intervalSelect(
                input,
                FloatList.of(-0.5F, 0.0F, 0.5F),
                List.of(rarityScaledNoise(noise, 0.75F), rarityScaledNoise(noise, 1.0F), rarityScaledNoise(noise, 1.5F), rarityScaledNoise(noise, 2.0F))
        ).abs();
    }

    /** The removed weird_scaled_sampler type_2 (2D spaghetti); see {@link #spaghettiRarity3d}. */
    private static DensityFunction spaghettiRarity2d(DensityFunction input, Holder<NormalNoise> noise) {
        return DensityFunctions.intervalSelect(
                input,
                FloatList.of(-0.75F, -0.5F, 0.5F, 0.75F),
                List.of(rarityScaledNoise(noise, 0.5F), rarityScaledNoise(noise, 0.75F), rarityScaledNoise(noise, 1.0F),
                        rarityScaledNoise(noise, 2.0F), rarityScaledNoise(noise, 3.0F))
        ).abs();
    }

    private static DensityFunction rarityScaledNoise(Holder<NormalNoise> noise, float rarity) {
        return DensityFunctions.noise(noise, 1.0 / rarity, 1.0 / rarity).mul(rarity);
    }

    private static DensityFunction scaleDF(DensityFunction df, double scale) {
        return scale == 1.0 ? df : DensityFunctions.mul(df, DensityFunctions.constant((float) scale));
    }

    private static DensityFunction caveScale(boolean regionScaling, DensityFunction df, int caveType, double presetScale) {
        return regionScaling
                ? DensityFunctions.mul(df, new RegionScaleFunction(caveType, presetScale))
                : scaleDF(df, presetScale);
    }

    private static DensityFunction get(HolderGetter<DensityFunction> df, Identifier id) {
        Holder<DensityFunction> holder = df.getOrThrow(ResourceKeyUtil.df(id));
        return new DensityFunctions.HolderHolder(holder);
    }

    private static DensityFunction yLimitedInterpolatable(DensityFunction y, DensityFunction value, int min, int max, int out) {
        return DensityFunctions.linearUpscale(
                DensityFunctions.rangeChoice(y, (float) min, (float) (max + 1), value, DensityFunctions.constant((float) out)),
                CELL_XZ, CELL_Y
        );
    }

    private static DensityFunction postProcess(DensityFunction d) {
        DensityFunction blend = DensityFunctions.blendDensity(d);
        return DensityFunctions.mul(DensityFunctions.linearUpscale(blend, CELL_XZ, CELL_Y), DensityFunctions.constant(0.64F)).squeeze();
    }

    private static DensityFunction slideOverworld(boolean amplified, DensityFunction d) {
        return slide(d, -64, 384, amplified ? 16 : 80, amplified ? 0 : 64, -0.078125F, 0, 24, amplified ? 0.4F : 0.1171875F);
    }

    private static DensityFunction slide(DensityFunction d, int i, int j, int k, int l, float d1, int m, int n, float d2) {
        DensityFunction t = DensityFunctions.yClampedGradient(i + j - k, i + j - l, 1.0F, 0.0F);
        DensityFunction lerp = DensityFunctions.lerp(t, d1, d);
        DensityFunction t2 = DensityFunctions.yClampedGradient(i + m, i + n, 0.0F, 1.0F);
        return DensityFunctions.lerp(t2, d2, lerp);
    }
}
