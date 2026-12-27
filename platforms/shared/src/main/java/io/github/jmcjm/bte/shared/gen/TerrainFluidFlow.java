package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.config.settings.biome.SurfaceSettings;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ICachedBiomeProvider;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import it.unimi.dsi.fastutil.shorts.ShortList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;

import java.util.BitSet;

/**
 * Makes terrain fluids flow into blocks that carving left dry.
 * <p>
 * Terrain fluids (oceans, rivers, lakes) are placed by BTE's terrain fill, not by the aquifer, so nothing schedules
 * them to flow. Where noise caves or a carver left a block dry beside or under one, the fluid is marked for
 * post-processing, which makes it flow when the chunk is promoted (vanilla's own aquifer marks its fluid in the same
 * way where two fluid levels meet). One instance collects what carving did to one chunk; neighbouring chunks are
 * compared when the chunk is decorated, the first stage at which their terrain is guaranteed to exist.
 */
final class TerrainFluidFlow {
    private final ChunkAccess chunk;
    private final int minX;
    private final int minY;
    private final int minZ;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    // Positions packed as y - minY, local z, local x.
    private final BitSet carvedDry = new BitSet();
    private final BitSet aquiferFluid = new BitSet();
    private int lowestTerrainFluidY;

    TerrainFluidFlow(ChunkAccess chunk) {
        this.chunk = chunk;
        this.minX = chunk.getPos().getMinBlockX();
        this.minY = chunk.getMinY();
        this.minZ = chunk.getPos().getMinBlockZ();
        this.lowestTerrainFluidY = this.minY;
    }

    /** Narrows the search to the blocks beside or under the chunk's lowest terrain fluid. */
    void setLowestTerrainFluidY(int y) {
        this.lowestTerrainFluidY = y;
    }

    /** Carving turned the block at local x, z and world y into air. */
    void carvedDry(int x, int y, int z) {
        this.carvedDry.set(pack(x, y, z));
    }

    /** The aquifer filled a carved block; its fluid is left to the aquifer's own marking, as in vanilla. */
    void aquiferFluid(int x, int y, int z) {
        this.aquiferFluid.set(pack(x, y, z));
    }

    /** A sea, river or lake filled a block carved out of its bed; it flows on into the caves the block opens. */
    void terrainFluidInCarvedBed(BlockPos filled) {
        this.lowestTerrainFluidY = Math.min(this.lowestTerrainFluidY, filled.getY());
        for (Direction side : Direction.values()) {
            this.pos.setWithOffset(filled, side);
            if (side != Direction.UP && ChunkPos.containing(this.pos).equals(this.chunk.getPos())
                    && this.chunk.getBlockState(this.pos).isAir()) {
                markOnce(this.chunk, filled);
                return;
            }
        }
    }

    /** Marks the terrain fluid beside and above the blocks carved dry, inside the chunk. */
    void markInsideChunk() {
        if (this.lowestTerrainFluidY == Integer.MAX_VALUE) {
            return;
        }
        int first = pack(0, Math.max(this.lowestTerrainFluidY - 1, this.minY), 0);
        for (int packed = this.carvedDry.nextSetBit(first); packed >= 0; packed = this.carvedDry.nextSetBit(packed + 1)) {
            int x = packed & 15;
            int z = (packed >> 4) & 15;
            int y = (packed >> 8) + this.minY;
            // A block carved out of the bed of a lake can have been filled again.
            if (!this.chunk.getBlockState(this.pos.set(this.minX + x, y, this.minZ + z)).isAir()) {
                continue;
            }
            markTerrainFluid(x, y + 1, z);
            if (x > 0) markTerrainFluid(x - 1, y, z);
            if (x < 15) markTerrainFluid(x + 1, y, z);
            if (z > 0) markTerrainFluid(x, y, z - 1);
            if (z < 15) markTerrainFluid(x, y, z + 1);
        }
    }

    private void markTerrainFluid(int x, int y, int z) {
        if (this.aquiferFluid.get(pack(x, y, z))) {
            return;
        }
        this.pos.set(this.minX + x, y, this.minZ + z);
        if (!this.chunk.getBlockState(this.pos).getFluidState().isEmpty()) {
            markOnce(this.chunk, this.pos);
        }
    }

    private int pack(int x, int y, int z) {
        return (y - this.minY) << 8 | z << 4 | x;
    }

    /**
     * Marks the chunk's fluid beside a dry carved block of a neighbouring chunk. Runs in the decoration stage, which
     * may read the direct neighbours; only the chunk itself is written, and each neighbour does the same for its side.
     * <p>
     * The neighbour's terrain fill leaves no air between its {@code WaterLevelMin} and {@code WaterLevelMax}, so air
     * there was carved. Air outside that range is not touched: fluid standing beside it can be the meeting of two
     * biomes with different water levels.
     */
    static void markAcrossBorders(WorldGenLevel level, ChunkAccess chunk, ICachedBiomeProvider biomeProvider) {
        boolean hasFluid = false;
        for (LevelChunkSection section : chunk.getSections()) {
            hasFluid |= section.hasFluid();
        }
        if (!hasFluid) {
            return;
        }
        ChunkPos chunkPos = chunk.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighbourPos = new BlockPos.MutableBlockPos();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            ChunkAccess neighbour = level.getChunk(chunkPos.x() + side.getStepX(), chunkPos.z() + side.getStepZ());
            IBiome[] neighbourBiomes = biomeProvider.getBiomesForChunk(
                    ChunkCoordinate.fromChunkCoords(neighbour.getPos().x(), neighbour.getPos().z()));
            for (int i = 0; i < Constants.CHUNK_SIZE; i++) {
                int x = chunkPos.getBlockX(side.getStepX() == 0 ? i : side.getStepX() > 0 ? 15 : 0);
                int z = chunkPos.getBlockZ(side.getStepZ() == 0 ? i : side.getStepZ() > 0 ? 15 : 0);
                int neighbourX = x + side.getStepX();
                int neighbourZ = z + side.getStepZ();
                SurfaceSettings surface = neighbourBiomes[SectionPos.sectionRelative(neighbourX) * Constants.CHUNK_SIZE
                        + SectionPos.sectionRelative(neighbourZ)].getBiomeSettings().getSurfaceSettings();
                int minY = Math.max(chunk.getMinY(), surface.getWaterLevelMin() + 1);
                int maxY = Math.min(chunk.getMaxY(), surface.getWaterLevelMax() - 1);
                for (int y = maxY; y >= minY; y--) {
                    if (!chunk.getSection(chunk.getSectionIndex(y)).hasFluid()) {
                        y = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(y));
                        continue;
                    }
                    if (!chunk.getBlockState(pos.set(x, y, z)).getFluidState().isEmpty()
                            && neighbour.getBlockState(neighbourPos.set(neighbourX, y, neighbourZ)).isAir()) {
                        markOnce(chunk, pos);
                    }
                }
            }
        }
    }

    /**
     * Marks a position for post-processing unless it already is: the chunk's list keeps duplicates, and
     * carving masks often cross noise caves whose aquifer already marked the same fluid.
     */
    static void markOnce(ChunkAccess chunk, BlockPos pos) {
        int section = chunk.getSectionIndex(pos.getY());
        ShortList[] lists = chunk.getPostProcessing();
        if (section >= 0 && section < lists.length && lists[section] != null
                && lists[section].contains(ProtoChunk.packOffsetCoordinates(pos))) {
            return;
        }
        chunk.markPosForPostProcessing(pos);
    }
}
