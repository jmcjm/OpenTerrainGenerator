package com.pg85.otg.client.preview;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.pg85.otg.client.preview.world.PreviewWorld;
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
import java.util.EnumMap;
import java.util.Map;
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
    /** Reused across compileSection calls; render thread only. */
    private SectionBufferBuilderPack bufferPack;
    private int maxIndexCount;

    public PreviewRenderer(PreviewWorld world) {
        this.world = world;
    }

    /**
     * Compile mesh for a single section. Must be called on the render thread
     * (creates GPU buffers).
     */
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
                        () -> "OTG preview section " + layer.label(), GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, mesh.vertexBuffer());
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
                        sectionInfo = device.createBuffer(() -> "OTG preview section info " + layer.label(), GpuBuffer.USAGE_UNIFORM, info);
                    }
                    section.setMesh(layer, new PreviewSection.LayerMesh(vertexBuffer, sectionInfo, indexCount));
                    maxIndexCount = Math.max(maxIndexCount, indexCount);
                }
            }
        } catch (RuntimeException e) {
            section.close();
            throw e;
        } finally {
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
     * Compile all sections that have non-air blocks in PreviewWorld.
     * Must be called on render thread.
     */
    public void compileAll() {
        int minSection = world.getMinY() >> 4;
        int maxSection = (world.getMinY() + world.getHeight()) >> 4;

        for (long chunkKey : world.getChunkKeys()) {
            int cx = PreviewWorld.chunkXFromKey(chunkKey);
            int cz = PreviewWorld.chunkZFromKey(chunkKey);
            for (int sy = minSection; sy < maxSection; sy++) {
                if (sectionHasBlocks(cx, sy, cz)) {
                    compileSection(cx, sy, cz);
                }
            }
        }
    }

    private boolean sectionHasBlocks(int sectionX, int sectionY, int sectionZ) {
        int baseX = SectionPos.sectionToBlockCoord(sectionX);
        int baseY = SectionPos.sectionToBlockCoord(sectionY);
        int baseZ = SectionPos.sectionToBlockCoord(sectionZ);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int x = 0; x < 16; x += 2) {
            for (int y = 0; y < 16; y += 2) {
                for (int z = 0; z < 16; z += 2) {
                    pos.set(baseX + x, baseY + y, baseZ + z);
                    if (!world.getBlockState(pos).isAir()) return true;
                }
            }
        }
        return false;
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
