package io.github.jmcjm.bte.client.editor.widget;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import io.github.jmcjm.bte.client.preview.OrbitCamera;
import io.github.jmcjm.bte.client.preview.PreviewRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.GlobalSettingsUniform;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * MC 26.3 GUI rendering is deferred, so instead of drawing into the main framebuffer with a
 * scissor/glViewport, the preview is rendered immediately (during extractRenderState, render
 * thread, same frame) into an offscreen colour+depth texture sized to the viewport, then blitted
 * into the GUI as a premultiplied-alpha quad. Same scheme as vanilla PictureInPictureRenderer.
 */
public final class Viewport3DRenderer {

    private static GpuTexture colorTexture;
    private static GpuTextureView colorView;
    private static GpuTexture depthTexture;
    private static GpuTextureView depthView;
    private static ProjectionMatrixBuffer projectionBuffer;
    private static GpuBuffer globalsBuffer;
    private static GpuBuffer terrainBuffer;
    private static GpuBuffer fogBuffer;

    private Viewport3DRenderer() {}

    /** Renders the 3D viewport into the given bounds (GUI coordinates). */
    public static void render(GuiGraphicsExtractor graphics, int vpX, int vpY, int vpW, int vpH,
                              OrbitCamera camera, PreviewRenderer renderer) {
        if (vpW <= 0 || vpH <= 0) return;
        RenderSystem.assertOnRenderThread();

        Minecraft mc = Minecraft.getInstance();
        GpuDevice device = RenderSystem.getDevice();
        int guiScale = mc.getWindow().getGuiScale();
        int texW = vpW * guiScale;
        int texH = vpH * guiScale;
        ensureResources(device, texW, texH);

        CommandEncoder encoder = device.createCommandEncoder();
        // Reversed-Z: depth cleared to 0, pipelines test GREATER_THAN_OR_EQUAL
        encoder.clearColorAndDepthTextures(colorTexture, GuiRenderer.CLEAR_COLOR, depthTexture, 0.0);

        camera.setAspectRatio((float) vpW / vpH);
        Matrix4f view = camera.getViewMatrix();
        Matrix4f proj = camera.getProjectionMatrixReversedZ(device.getDeviceInfo().isZZeroToOne());
        GpuTextureView atlas = mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
        boolean rgss = mc.options.textureFiltering().get() == TextureFilteringMethod.RGSS;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            // Camera at origin: terrain.vsh computes Position + (ChunkPosition - CameraBlockPos) + CameraOffset,
            // so with zeros the vertex lands at its world position and ModelViewMat is the orbit lookAt.
            ByteBuffer globals = Std140Builder.onStack(stack, GlobalSettingsUniform.UBO_SIZE)
                .putIVec3(0, 0, 0)      // CameraBlockPos
                .putFloat(0.0F)         // GlintAlpha
                .putVec3(0.0F, 0.0F, 0.0F) // CameraOffset
                .putFloat(0.0F)         // GameTime
                .putVec2(texW, texH)    // ScreenSize
                .putInt(0)              // MenuBlurRadius
                .putInt(rgss ? 1 : 0)   // UseRgss
                .get();
            encoder.writeToBuffer(globalsBuffer.slice(), globals);

            ByteBuffer terrain = Std140Builder.onStack(stack, DynamicGpuData.TERRAIN_TRANSFORM_UBO_SIZE)
                .putMat4f(view)
                .putIVec2(atlas.getWidth(0), atlas.getHeight(0))
                .get();
            encoder.writeToBuffer(terrainBuffer.slice(), terrain);
        }
        GpuBufferSlice projection = projectionBuffer.getBuffer(proj);

        RenderSystem.AutoStorageIndexBuffer autoIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        GpuBuffer indexBuffer = autoIndices.getBuffer(Math.max(6, renderer.getMaxIndexCount()));
        IndexType indexType = autoIndices.type();

        try (RenderPass pass = encoder.createRenderPass(
                () -> "BTE preview viewport", RenderPassLayouts.COLOR_DEPTH, colorView, Optional.empty(), depthView, OptionalDouble.empty())) {
            pass.setUniform("Globals", globalsBuffer);
            pass.setUniform("Fog", fogBuffer);
            pass.setUniform("Projection", projection);
            pass.setUniform("TerrainUniform", terrainBuffer);
            pass.setUniform("Sampler0", atlas, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true));
            pass.setUniform("Sampler2", mc.gameRenderer.levelLightmap(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));

            // Opaque passes, then translucent (blend + depth state baked into the vanilla pipelines)
            renderer.draw(pass, ChunkSectionLayer.SOLID, indexBuffer, indexType);
            renderer.draw(pass, ChunkSectionLayer.CUTOUT, indexBuffer, indexType);
            renderer.draw(pass, ChunkSectionLayer.TRANSLUCENT, indexBuffer, indexType);
        }

        // Same blit PictureInPictureRenderer.blitTexture issues (v flipped, premultiplied alpha).
        mc.gameRenderer.gameRenderState().guiRenderState.addGuiElement(new BlitRenderState(
            GuiPipeline.TEXTURED_PREMULTIPLIED_ALPHA,
            TextureSetup.singleTexture(colorView, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
            new Matrix3x2f(graphics.pose()),
            vpX, vpY, vpX + vpW, vpY + vpH,
            0.0F, 1.0F, 1.0F, 0.0F,
            -1,
            null));
    }

    private static void ensureResources(GpuDevice device, int width, int height) {
        if (projectionBuffer == null) {
            projectionBuffer = new ProjectionMatrixBuffer("BTE preview viewport");
            globalsBuffer = device.createBuffer(() -> "BTE preview globals UBO",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, GlobalSettingsUniform.UBO_SIZE);
            terrainBuffer = device.createBuffer(() -> "BTE preview terrain UBO",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, DynamicGpuData.TERRAIN_TRANSFORM_UBO_SIZE);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                // Same contents as FogRenderer's "Empty fog" buffer: fog never applies
                ByteBuffer noFog = Std140Builder.onStack(stack, FogRenderer.FOG_UBO_SIZE)
                    .putVec4(0.0F, 0.0F, 0.0F, 0.0F)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE)
                    .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE)
                    .get();
                fogBuffer = device.createBuffer(() -> "BTE preview no-fog UBO", GpuBuffer.USAGE_UNIFORM, noFog);
            }
        }

        if (colorTexture == null || colorTexture.getWidth(0) != width || colorTexture.getHeight(0) != height) {
            closeTargets();
            colorTexture = device.createTexture(() -> "BTE preview viewport color",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                GpuFormat.RGBA8_UNORM, width, height, 1, 1);
            colorView = device.createTextureView(colorTexture);
            depthTexture = device.createTexture(() -> "BTE preview viewport depth",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_RENDER_ATTACHMENT,
                GpuFormat.D32_FLOAT, width, height, 1, 1);
            depthView = device.createTextureView(depthTexture);
        }
    }

    private static void closeTargets() {
        if (colorView != null) { colorView.close(); colorView = null; }
        if (colorTexture != null) { colorTexture.close(); colorTexture = null; }
        if (depthView != null) { depthView.close(); depthView = null; }
        if (depthTexture != null) { depthTexture.close(); depthTexture = null; }
    }

    /** Optional: frees the offscreen targets and UBOs (call from a screen's onClose/removed). */
    public static void releaseResources() {
        RenderSystem.assertOnRenderThread();
        closeTargets();
        if (projectionBuffer != null) { projectionBuffer.close(); projectionBuffer = null; }
        if (globalsBuffer != null) { globalsBuffer.close(); globalsBuffer = null; }
        if (terrainBuffer != null) { terrainBuffer.close(); terrainBuffer = null; }
        if (fogBuffer != null) { fogBuffer.close(); fogBuffer = null; }
    }
}
