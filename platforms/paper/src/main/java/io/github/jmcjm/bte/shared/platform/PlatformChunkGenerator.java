package io.github.jmcjm.bte.shared.platform;

import io.github.jmcjm.bte.shared.gen.PresetStructureSets;
import io.papermc.paper.configuration.WorldConfiguration;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** The Paper version of the class of this name in {@code platforms/shared}. */
public abstract class PlatformChunkGenerator extends ChunkGenerator {

    protected PlatformChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    /** Hands the seed to the generator and returns the structure sets of this dimension. */
    protected abstract HolderLookup<StructureSet> prepareStructureSets(
            HolderLookup<StructureSet> structureSets, RandomState randomState, long seed);

    protected abstract void decorateBiomes(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager);

    // The constructor of ChunkGeneratorStructureState is private and a plugin cannot widen it, so there is no
    // subclass that answers exclusion zones and the origin on demand: the zones are rebuilt and the origin is
    // searched up front, both with the same result.
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState, long seed, WorldConfiguration config) {
        HolderLookup<StructureSet> sets = PresetStructureSets.withExclusionZones(
                prepareStructureSets(structureSets, randomState, seed), MinecraftServer.getServer().registryAccess());
        return ChunkGeneratorStructureState.createForNormal(randomState, seed, getOrigin(randomState), this.getBiomeSource(), sets, config);
    }

    // applyBiomeDecoration calls this and then the block populators of other plugins, which keep working.
    @Override
    public void addVanillaDecorations(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        decorateBiomes(level, chunk, structureManager);
    }
}
