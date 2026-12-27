package io.github.jmcjm.bte.shared.platform;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/**
 * Connects BTE's generator to the {@link ChunkGenerator} methods that Paper changes. This is the Fabric and
 * NeoForge version; {@code platforms/paper} replaces it with a class of the same name.
 */
public abstract class PlatformChunkGenerator extends ChunkGenerator {

    protected PlatformChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    /** Hands the seed to the generator and returns the structure sets of this dimension. */
    protected abstract HolderLookup<StructureSet> prepareStructureSets(
            HolderLookup<StructureSet> structureSets, RandomState randomState, long seed);

    protected abstract void decorateBiomes(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager);

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState, long seed) {
        HolderLookup<StructureSet> sets = prepareStructureSets(structureSets, randomState, seed);
        // Vanilla hands getOrigin to the state eagerly; asked lazily, an existing world, whose spawn is already
        // set, searches only if a dimension_origin structure set asks where to generate.
        ChunkGeneratorStructureState state = ChunkGeneratorStructureState.createForNormal(randomState, seed, ChunkPos.ZERO,
                this.getBiomeSource(), sets);
        return new DimensionStructureState(state, sets, this.getBiomeSource(), seed, () -> getOrigin(randomState));
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        decorateBiomes(level, chunk, structureManager);
    }
}
