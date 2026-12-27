package io.github.jmcjm.bte.shared.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.jmcjm.bte.config.settings.biome.BiomeStructureSettings;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Applies {@code VillageSize} of the biome a village starts in. The registry's village is shared by every
 * dimension, so the start is generated as usual and its pieces are then replaced by those of a copy of the
 * structure with another size. The centre stays the same, and so do {@code /locate} and the biome check.
 */
final class PresetVillages {
    static final int VANILLA_SIZE = BiomeStructureSettings.VILLAGE_SIZE.getDefaultValue();
    /** Chunks look for structure starts this many chunks away; what lies further from the start is never placed. */
    static final int REFERENCE_REACH = 8;
    /** Blocks around a structure in which its terrain adaptation shapes the ground, see {@link Structure#adjustBoundingBox}. */
    private static final int ADAPTATION_MARGIN = 12;

    private PresetVillages() {
    }

    static Set<Structure> startsIn(ChunkAccess chunk) {
        return new HashSet<>(chunk.getAllStarts().keySet());
    }

    /**
     * @param existing the structures that started in this chunk before, which keep their size
     * @param sizeAt   the {@code VillageSize} at a position
     */
    static void resize(ChunkAccess chunk, Set<Structure> existing, ToIntFunction<BlockPos> sizeAt, ChunkGenerator generator,
                       HolderGetter.Provider registries, RandomState randomState, StructureTemplateManager templates,
                       long seed, ResourceKey<Level> level) {
        if (chunk.getAllStarts().size() == existing.size()) {
            return;
        }
        Climate.Sampler climate = randomState.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        for (Holder<Structure> village : registries.lookupOrThrow(Registries.STRUCTURE).getOrThrow(StructureTags.VILLAGE)) {
            StructureStart start = chunk.getAllStarts().get(village.value());
            if (start == null || existing.contains(village.value()) || !(village.value() instanceof JigsawStructure structure)
                    || start.getPieces().isEmpty() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece centre)) {
                continue;
            }
            BoundingBox box = centre.getBoundingBox();
            // The position whose biome allowed the village, see JigsawPlacement.addPieces.
            BlockPos position = new BlockPos((box.maxX() + box.minX()) / 2, box.minY() + centre.getGroundLevelDelta(), (box.maxZ() + box.minZ()) / 2);
            int size = sizeAt.applyAsInt(position);
            if (size == VANILLA_SIZE) {
                continue;
            }
            Optional<JigsawStructure> resized = withSize(structure, size, reach(structure, chunk.getPos(), position), registries);
            if (resized.isEmpty()) {
                continue;
            }
            StructureStart pieces = resized.get().generate(village, level, registries, generator, generator.getBiomeSource(), climate,
                    randomState, templates, seed, chunk.getPos(), chunk, biome -> true);
            if (pieces != null) {
                chunk.setStartForStructure(structure,
                        new StructureStart(structure, chunk.getPos(), start.getReferences(), new PiecesContainer(pieces.getPieces())));
            }
        }
    }

    /** How far a village can extend from its centre with every block, and the ground it shapes, in reach of its start. */
    private static int reach(Structure structure, ChunkPos start, BlockPos centre) {
        int reach = REFERENCE_REACH * 16;
        int west = centre.getX() - (start.getMinBlockX() - reach);
        int east = start.getMaxBlockX() + reach - centre.getX();
        int north = centre.getZ() - (start.getMinBlockZ() - reach);
        int south = start.getMaxBlockZ() + reach - centre.getZ();
        return Math.min(Math.min(Math.min(west, east), Math.min(north, south)), JigsawStructure.MAX_TOTAL_STRUCTURE_RANGE)
                - (structure.terrainAdaptation() == TerrainAdjustment.NONE ? 0 : ADAPTATION_MARGIN);
    }

    /** A copy of the structure, made through its codec as its fields are private. Above vanilla's size the village may use the whole reach. */
    private static Optional<JigsawStructure> withSize(JigsawStructure structure, int size, int reach, HolderGetter.Provider registries) {
        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, registries);
        return JigsawStructure.CODEC.codec().encodeStart(ops, structure).flatMap(encoded -> {
            JsonObject json = encoded.getAsJsonObject();
            json.addProperty("size", size);
            if (size > VANILLA_SIZE) {
                JsonElement distance = json.get("max_distance_from_center");
                JsonObject full = new JsonObject();
                if (distance.isJsonObject()) {
                    full = distance.getAsJsonObject();
                } else {
                    full.add("vertical", distance);
                }
                full.addProperty("horizontal", reach);
                json.add("max_distance_from_center", full);
            }
            return JigsawStructure.CODEC.codec().parse(ops, json);
        }).resultOrPartial(error -> BTELog.warn(LogCategory.MAIN, "Could not apply VillageSize {}, the village keeps its size: {}", size, error));
    }
}
