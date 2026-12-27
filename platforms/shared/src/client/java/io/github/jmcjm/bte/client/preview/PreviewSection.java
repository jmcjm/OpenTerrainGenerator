package io.github.jmcjm.bte.client.preview;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import java.util.EnumMap;
import java.util.Map;

/**
 * GPU data for one compiled 16x16x16 preview section, per terrain layer: the vertex texel buffer
 * and a static ChunkSection UBO holding the section origin and where the layer's baked quads
 * start in that buffer (the start differs per layer, so each layer has its own UBO).
 */
public class PreviewSection {

    public record LayerMesh(GpuBuffer vertexBuffer, GpuBuffer sectionInfo, int indexCount) {
        void close() {
            vertexBuffer.close();
            sectionInfo.close();
        }
    }

    private final Map<ChunkSectionLayer, LayerMesh> meshes = new EnumMap<>(ChunkSectionLayer.class);

    public void setMesh(ChunkSectionLayer layer, LayerMesh mesh) {
        LayerMesh old = meshes.put(layer, mesh);
        if (old != null) old.close();
    }

    /** @return the mesh for the layer, or null when the section has no geometry in it */
    public LayerMesh getMesh(ChunkSectionLayer layer) {
        return meshes.get(layer);
    }

    public void close() {
        meshes.values().forEach(LayerMesh::close);
        meshes.clear();
    }
}
