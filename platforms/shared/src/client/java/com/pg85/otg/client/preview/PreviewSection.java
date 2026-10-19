package com.pg85.otg.client.preview;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.util.EnumMap;
import java.util.Map;

/**
 * GPU data for one compiled 16x16x16 preview section: one vertex buffer per terrain layer
 * plus a static ChunkSection UBO holding the section origin (replaces the 1.21.1 CHUNK_OFFSET uniform).
 */
public class PreviewSection {

    public record LayerMesh(GpuBuffer vertexBuffer, int indexCount) {}

    private final Map<ChunkSectionLayer, LayerMesh> meshes = new EnumMap<>(ChunkSectionLayer.class);
    private GpuBuffer sectionInfo;

    public void setMesh(ChunkSectionLayer layer, LayerMesh mesh) {
        LayerMesh old = meshes.put(layer, mesh);
        if (old != null) old.vertexBuffer().close();
    }

    /** @return the mesh for the layer, or null when the section has no geometry in it */
    public LayerMesh getMesh(ChunkSectionLayer layer) {
        return meshes.get(layer);
    }

    public void setSectionInfo(GpuBuffer sectionInfo) {
        if (this.sectionInfo != null) this.sectionInfo.close();
        this.sectionInfo = sectionInfo;
    }

    public GpuBuffer getSectionInfo() {
        return sectionInfo;
    }

    public void close() {
        meshes.values().forEach(mesh -> mesh.vertexBuffer().close());
        meshes.clear();
        if (sectionInfo != null) {
            sectionInfo.close();
            sectionInfo = null;
        }
    }
}
