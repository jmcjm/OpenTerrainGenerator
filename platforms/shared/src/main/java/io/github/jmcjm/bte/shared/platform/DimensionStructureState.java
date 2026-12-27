package io.github.jmcjm.bte.shared.platform;

import io.github.jmcjm.bte.shared.gen.PresetStructureSets;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.Map;
import java.util.function.Supplier;

/**
 * The structure state of a dimension whose lookup came from {@link PresetStructureSets#withPlacements}. Other sets keep clear of
 * villages through holders resolved against the shared registry (a vanilla exclusion zone, a mod placement's
 * tag or list), and every such check ends in {@link ChunkGeneratorStructureState#hasStructureChunkInRange};
 * answering it with the dimension's own set makes all of them, and chains of them, see the preset's grid.
 * The dimension origin ({@code minecraft:dimension_origin} placement) is taken from {@code origin} when asked.
 */
public final class DimensionStructureState extends ChunkGeneratorStructureState {
    private final Map<ResourceKey<StructureSet>, Holder.Reference<StructureSet>> replaced;
    private final Supplier<ChunkPos> origin;

    // Concentric rings are seeded with the level seed, as in createForNormal.
    public DimensionStructureState(ChunkGeneratorStructureState state, HolderLookup<StructureSet> lookup, BiomeSource biomeSource,
                            long seed, Supplier<ChunkPos> origin) {
        super(state.randomState(), biomeSource, seed, state.getDimensionOrigin(), seed, state.possibleStructureSets());
        this.replaced = PresetStructureSets.replaced(lookup);
        this.origin = origin;
    }

    @Override
    public ChunkPos getDimensionOrigin() {
        return origin.get();
    }

    @Override
    public boolean hasStructureChunkInRange(Holder<StructureSet> structureSet, int sourceX, int sourceZ, int range) {
        Holder.Reference<StructureSet> own = structureSet instanceof Holder.Reference<StructureSet> reference ? replaced.get(reference.key()) : null;
        return super.hasStructureChunkInRange(own != null ? own : structureSet, sourceX, sourceZ, range);
    }
}
