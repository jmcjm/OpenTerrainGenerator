package io.github.jmcjm.bte.client.preview;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import io.github.jmcjm.bte.client.preview.world.PreviewWorld;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Compiles block meshes from PreviewWorld into GPU buffers and draws them.
 *
 * Compilation mirrors vanilla SectionCompiler.compile (which only accepts a ClientLevel-backed
 * RenderSectionRegion): ModelBlockRenderer/FluidRenderer tesselate into one SectionBufferBuilder
 * per ChunkSectionLayer, vertices are section-relative (0-15).
 *
 * Drawing mirrors ChunkSectionsToRender.DrawSeparate: vanilla terrain pipeline per layer, one
 * ChunkSection UBO per section carrying the section origin. Since 26.4 the terrain shader reads
 * its vertices from a texel buffer (TerrainVertexBuffer): per-face data first, then the baked
 * quads, whose start the ChunkSection UBO carries.
 */
public class PreviewRenderer {

    private final Map<Long, PreviewSection> sections = new ConcurrentHashMap<>();
    private final PreviewWorld world;
    private final Queue<SectionPos> queue = new ArrayDeque<>();
    /** Reused across compileSection calls; render thread only. */
    private SectionBufferBuilderPack bufferPack;
    private int maxIndexCount;

    public PreviewRenderer(PreviewWorld world) {
        this.world = world;
    }

    /** Render thread only (creates GPU buffers). */
    public void compileSection(int sectionX, int sectionY, int sectionZ) {
        RenderSystem.assertOnRenderThread();
        Minecraft mc = Minecraft.getInstance();
        ModelManager models = mc.getModelManager();
        BlockStateModelSet blockModels = models.getBlockStateModelSet();
        boolean cutoutLeaves = mc.options.cutoutLeaves().get();
        ModelBlockRenderer blockRenderer = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), true, mc.getBlockColors());
        FluidRenderer fluidRenderer = new FluidRenderer(models.getFluidStateModelSet());
        GpuDevice device = RenderSystem.getDevice();

        if (bufferPack == null) {
            bufferPack = new SectionBufferBuilderPack();
        }
        SectionBufferBuilderPack pack = bufferPack;
        Map<ChunkSectionLayer, SectionBufferBuilder> builders = new EnumMap<>(ChunkSectionLayer.class);
        BlockQuadOutput quadOutput = (x, y, z, quad, instance) ->
            getOrBeginLayer(builders, pack, quad.materialInfo().layer()).addQuad(x, y, z, quad, instance);
        BlockQuadOutput opaqueQuadOutput = (x, y, z, quad, instance) ->
            getOrBeginLayer(builders, pack, ChunkSectionLayer.SOLID).addQuad(x, y, z, quad, instance);
        FluidRenderer.Output fluidOutput = (layer, x, y, z, quad, color, brightness, lightCoords) ->
            getOrBeginLayer(builders, pack, layer).addFluidQuad(x, y, z, quad, color, brightness, lightCoords);

        int baseX = SectionPos.sectionToBlockCoord(sectionX);
        int baseY = SectionPos.sectionToBlockCoord(sectionY);
        int baseZ = SectionPos.sectionToBlockCoord(sectionZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        PreviewSection section = new PreviewSection();
        boolean finished = false;
        try {
            BlockModelLighter.enableCaching();

            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        pos.set(baseX + x, baseY + y, baseZ + z);
                        BlockState state = world.getBlockState(pos);
                        if (state.isAir()) continue;

                        FluidState fluidState = state.getFluidState();
                        if (!fluidState.isEmpty()) {
                            fluidRenderer.tesselate(world, pos, fluidOutput, state, fluidState);
                        }

                        if (state.getRenderShape() == RenderShape.MODEL) {
                            blockRenderer.tesselateBlock(
                                ModelBlockRenderer.forceOpaque(cutoutLeaves, state) ? opaqueQuadOutput : quadOutput,
                                x, y, z, world, pos, state, blockModels.get(state), state.getSeed(pos));
                        }
                    }
                }
            }

            int texelSize = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
            for (Map.Entry<ChunkSectionLayer, SectionBufferBuilder> entry : builders.entrySet()) {
                ChunkSectionLayer layer = entry.getKey();
                try (MeshData mesh = entry.getValue().build()) {
                    if (mesh == null) continue;
                    int indexCount = mesh.drawState().indexCount();
                    GpuBuffer vertexBuffer = device.createBuffer(
                        () -> "BTE preview section " + layer.label(), GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, mesh.vertexBuffer());
                    // Same offsets as LevelRenderer.extractSectionDrawGroups for a buffer of its own:
                    // the faces start at texel 0, the baked quads after the last face.
                    long bakedFaceStartOffset = (long) (indexCount / 6) * layer.vertexBufferFaceSize();
                    GpuBuffer sectionInfo;
                    try (MemoryStack stack = MemoryStack.stackPush()) {
                        ByteBuffer info = Std140Builder.onStack(stack, DynamicGpuData.CHUNK_SECTION_UBO_SIZE)
                            .putIVec3(baseX, baseY, baseZ)
                            .putFloat(1.0F) // ChunkVisibility: no fade-in
                            .putIVec2(0, (int) (bakedFaceStartOffset / texelSize))
                            .get();
                        sectionInfo = device.createBuffer(() -> "BTE preview section info " + layer.label(), GpuBuffer.USAGE_UNIFORM, info);
                    }
                    section.setMesh(layer, new PreviewSection.LayerMesh(vertexBuffer, sectionInfo, indexCount));
                    maxIndexCount = Math.max(maxIndexCount, indexCount);
                }
            }
            finished = true;
        } finally {
            if (!finished) section.close();
            BlockModelLighter.clearCache();
            pack.discardAll();
        }

        long key = SectionPos.asLong(sectionX, sectionY, sectionZ);
        PreviewSection old = sections.put(key, section);
        if (old != null) old.close();
    }

    private static SectionBufferBuilder getOrBeginLayer(
            Map<ChunkSectionLayer, SectionBufferBuilder> builders, SectionBufferBuilderPack pack, ChunkSectionLayer layer) {
        return builders.computeIfAbsent(layer,
            l -> new SectionBufferBuilder(pack.buffer(l), PrimitiveTopology.QUADS, l));
    }

    /**
     * Logs why there is no picture. A block of another mod whose model or colour throws must not end the game, and the
     * unsaved work of the editor with it, so whoever compiles catches {@link Exception} and {@link LinkageError}.
     *
     * @return the text for the player
     */
    public static String describeFailure(String what, Throwable failure) {
        BTELog.error("Failed to show " + what, new Exception(failure));
        // The text of a NullPointerException is about code.
        return "Failed: " + (failure.getMessage() == null || failure instanceof NullPointerException
            ? "error in the game or a mod, see the log" : failure.getMessage());
    }

    /** Compiles every section with non-air blocks. Render thread only. */
    public void compileAll() {
        queueAll();
        compileQueued(Long.MAX_VALUE);
    }

    /** Leaves the work to {@link #compileQueued}; the upper ones come first, from the middle outwards. */
    public void queueAll() {
        int minSection = world.getMinY() >> 4;
        int maxSection = (world.getMinY() + world.getHeight()) >> 4;
        Collection<Long> chunkKeys = world.getChunkKeys();
        double middleX = chunkKeys.stream().mapToInt(PreviewWorld::chunkXFromKey).average().orElse(0);
        double middleZ = chunkKeys.stream().mapToInt(PreviewWorld::chunkZFromKey).average().orElse(0);

        List<SectionPos> sections = new ArrayList<>();
        for (long chunkKey : chunkKeys) {
            int cx = PreviewWorld.chunkXFromKey(chunkKey);
            int cz = PreviewWorld.chunkZFromKey(chunkKey);
            for (int sy = minSection; sy < maxSection; sy++) {
                if (world.hasBlocks(cx, sy, cz)) {
                    sections.add(SectionPos.of(cx, sy, cz));
                }
            }
        }
        sections.sort(Comparator.<SectionPos>comparingInt(s -> -s.y()).thenComparingDouble(s -> Math.hypot(s.x() - middleX, s.z() - middleZ)));
        queue.clear();
        queue.addAll(sections);
    }

    /**
     * Compiles queued sections until the time is up, one at least. Render thread only.
     *
     * @return whether sections are left
     */
    public boolean compileQueued(long nanos) {
        long start = System.nanoTime();
        while (!queue.isEmpty()) {
            SectionPos section = queue.remove();
            compileSection(section.x(), section.y(), section.z());
            if (System.nanoTime() - start > nanos) {
                break;
            }
        }
        return !queue.isEmpty();
    }

    /**
     * Draw every compiled section's mesh for one layer into an already configured render pass
     * (Globals/Fog/Projection/TerrainUniform/Sampler0/Sampler2 bound by Viewport3DRenderer).
     */
    public void draw(RenderPass pass, ChunkSectionLayer layer, GpuBuffer indexBuffer, IndexType indexType) {
        // Separate draws, no improved fog, no clouds, no wireframe, no OIT, no water mask
        pass.setPipeline(RenderSystem.getCompiledPipeline(layer.pipeline(false, false, false, false, null, false), pass.activeSubpass()));
        pass.setIndexBuffer(indexBuffer, indexType);
        for (PreviewSection section : sections.values()) {
            PreviewSection.LayerMesh mesh = section.getMesh(layer);
            if (mesh == null) continue;
            pass.setUniform("ChunkSection", mesh.sectionInfo());
            pass.setUniform("TerrainVertexBuffer", mesh.vertexBuffer().slice());
            pass.drawIndexed(mesh.indexCount(), 1, 0, 0, 0);
        }
    }

    /** Largest per-mesh index count, used to size the shared sequential quad index buffer. */
    public int getMaxIndexCount() {
        return maxIndexCount;
    }

    public void releaseBuffers() {
        queue.clear();
        sections.values().forEach(PreviewSection::close);
        sections.clear();
        maxIndexCount = 0;
        if (bufferPack != null) {
            bufferPack.close();
            bufferPack = null;
        }
    }

    public boolean isEmpty() {
        return sections.isEmpty();
    }
}
