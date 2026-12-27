package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.shared.platform.GameInternals;
import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Vanilla's {@link ChunkGenerator#applyBiomeDecoration} split into ranges of generation steps, so that BTE's
 * resources can run between them: after the last step in which a structure piece in this chunk is placed, as OTG 1.12
 * placed a chunk's default structures before its resources. Within and across the ranges the steps, structures,
 * features and their random seeds are exactly vanilla's.
 */
final class SplitBiomeDecoration {
    private final ChunkGenerator generator;
    private final WorldGenLevel level;
    private final ChunkAccess chunk;
    private final StructureManager structureManager;
    private final SectionPos sectionPos;
    private final BlockPos origin;
    private final Registry<Structure> structureRegistry;
    private final Map<Integer, List<Structure>> structuresByStep;
    private final List<FeatureSorter.StepFeatureData> featureList;
    private final Set<Holder<Biome>> possibleBiomes = new ObjectArraySet<>();
    private final WorldgenRandom random;
    private final long decorationSeed;
    private final boolean placeStructures;
    private final Map<Structure, List<StructureStart>> starts = new HashMap<>();
    private final int lastStructureStep;
    private final BiConsumer<String, ReportedException> featureFailure;

    SplitBiomeDecoration(ChunkGenerator generator, WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager,
                         BiConsumer<String, ReportedException> featureFailure) {
        this.featureFailure = featureFailure;
        this.generator = generator;
        this.level = level;
        this.chunk = chunk;
        this.structureManager = structureManager;
        this.sectionPos = SectionPos.of(chunk.getPos(), level.getMinSectionY());
        this.origin = this.sectionPos.origin();
        this.structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        this.structuresByStep = this.structureRegistry.stream().collect(Collectors.groupingBy(structure -> structure.step().ordinal()));
        this.featureList = GameInternals.featuresPerStep(generator);
        this.random = new WorldgenRandom(new XoroshiroRandomSource(RandomSupport.generateUniqueSeed()));
        this.decorationSeed = this.random.setDecorationSeed(level.getSeed(), this.origin.getX(), this.origin.getZ());
        ChunkPos.rangeClosed(this.sectionPos.chunk(), 1).forEach(chunkPos ->
                level.getChunk(chunkPos.x(), chunkPos.z()).collectBiomesInPalette(this.possibleBiomes));
        this.possibleBiomes.retainAll(generator.getBiomeSource().possibleBiomes());
        this.placeStructures = structureManager.shouldGenerateStructures();
        this.lastStructureStep = findLastStructureStep();
    }

    /** The last generation step in which a piece of a structure lies in this chunk; -1 if none does. */
    int lastStructureStep() {
        return this.lastStructureStep;
    }

    int stepCount() {
        return Math.max(GenerationStep.Decoration.values().length, this.featureList.size());
    }

    private int findLastStructureStep() {
        if (!this.placeStructures || SharedConstants.debugVoidTerrain(this.chunk.getPos())) {
            return -1;
        }
        int last = -1;
        for (Map.Entry<Integer, List<Structure>> entry : this.structuresByStep.entrySet()) {
            for (Structure structure : entry.getValue()) {
                if (hasPieceInChunk(structure)) {
                    last = Math.max(last, entry.getKey());
                }
            }
        }
        return last;
    }

    // A chunk's structure references come from the box of the whole start, which structures with terrain
    // adaptation (villages, trial chambers) pad by 12 blocks; only a piece in the chunk places anything here.
    private boolean hasPieceInChunk(Structure structure) {
        ChunkPos pos = this.chunk.getPos();
        for (StructureStart start : startsFor(structure)) {
            for (StructurePiece piece : start.getPieces()) {
                if (piece.getBoundingBox().intersects(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Places the structures and features of steps {@code fromStep} to {@code toStep}, both inclusive. */
    void placeSteps(int fromStep, int toStep) {
        ChunkPos centerPos = this.chunk.getPos();
        if (fromStep > toStep || SharedConstants.debugVoidTerrain(centerPos)) {
            return;
        }
        FeaturePlacer placer = new FeaturePlacer(this.level, this.generator);
        Registry<PlacedFeature> featureRegistry = this.level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        try {
            for (int stepIndex = fromStep; stepIndex <= toStep; stepIndex++) {
                placeStructures(stepIndex, centerPos);
                placeFeatures(stepIndex, placer, featureRegistry);
            }
            this.level.setCurrentlyGenerating(null);
        } catch (Exception e) {
            CrashReport report = CrashReport.forThrowable(e, "Biome decoration");
            report.addCategory("Generation").setDetail("CenterX", centerPos.x()).setDetail("CenterZ", centerPos.z())
                    .setDetail("Decoration Seed", this.decorationSeed);
            throw new ReportedException(report);
        }
    }

    private void placeStructures(int stepIndex, ChunkPos centerPos) {
        if (!this.placeStructures) {
            return;
        }
        int index = 0;
        for (Structure structure : this.structuresByStep.getOrDefault(stepIndex, Collections.emptyList())) {
            this.random.setFeatureSeed(this.decorationSeed, index, stepIndex);
            Supplier<String> currentlyGenerating = () -> this.structureRegistry.getResourceKey(structure)
                    .map(Object::toString).orElseGet(structure::toString);
            try {
                this.level.setCurrentlyGenerating(currentlyGenerating);
                for (StructureStart start : startsFor(structure)) {
                    start.placeInChunk(this.level, this.structureManager, this.generator, this.random, writableArea(), centerPos);
                }
            } catch (Exception e) {
                throw featureCrash(e, currentlyGenerating);
            }
            index++;
        }
    }

    private void placeFeatures(int stepIndex, FeaturePlacer placer, Registry<PlacedFeature> featureRegistry) {
        if (stepIndex >= this.featureList.size()) {
            return;
        }
        FeatureSorter.StepFeatureData stepFeatureData = this.featureList.get(stepIndex);
        IntSet possibleFeaturesThisStep = new IntArraySet();
        for (Holder<Biome> biome : this.possibleBiomes) {
            List<HolderSet<PlacedFeature>> featuresInBiome =
                    GameInternals.generationSettingsGetter(this.generator).apply(biome).features();
            if (stepIndex < featuresInBiome.size()) {
                featuresInBiome.get(stepIndex).stream().map(Holder::value)
                        .forEach(feature -> possibleFeaturesThisStep.add(stepFeatureData.indexMapping().applyAsInt(feature)));
            }
        }
        int[] indexArray = possibleFeaturesThisStep.toIntArray();
        Arrays.sort(indexArray);
        for (int globalIndexOfFeature : indexArray) {
            PlacedFeature feature = stepFeatureData.features().get(globalIndexOfFeature);
            Supplier<String> currentlyGenerating = () -> featureRegistry.getResourceKey(feature)
                    .map(Object::toString).orElseGet(feature::toString);
            GameInternals.setFeatureSeed(this.random, this.decorationSeed, globalIndexOfFeature, stepIndex, this.level, this.origin, feature);
            try {
                this.level.setCurrentlyGenerating(currentlyGenerating);
                placer.placeWithBiomeCheck(feature, this.random, this.origin);
            } catch (Exception e) {
                this.featureFailure.accept(currentlyGenerating.get(), featureCrash(e, currentlyGenerating));
                // The one that failed still holds the positions it had not reached.
                placer = new FeaturePlacer(this.level, this.generator);
            }
        }
    }

    private List<StructureStart> startsFor(Structure structure) {
        return this.starts.computeIfAbsent(structure, s -> this.structureManager.startsForStructure(this.sectionPos.x(), this.sectionPos.z(), s));
    }

    private BoundingBox writableArea() {
        ChunkPos chunkPos = this.chunk.getPos();
        LevelHeightAccessor height = this.chunk.getHeightAccessorForGeneration();
        return new BoundingBox(chunkPos.getMinBlockX(), height.getMinY() + 1, chunkPos.getMinBlockZ(),
                chunkPos.getMinBlockX() + 15, height.getMaxY(), chunkPos.getMinBlockZ() + 15);
    }

    private static ReportedException featureCrash(Exception e, Supplier<String> currentlyGenerating) {
        CrashReport report = CrashReport.forThrowable(e, "Feature placement");
        report.addCategory("Feature").setDetail("Description", currentlyGenerating::get);
        return new ReportedException(report);
    }
}
