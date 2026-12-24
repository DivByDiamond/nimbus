package dev.sborka.nimbus.clouds.gpu;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderPassDescriptor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.sborka.nimbus.clouds.field.mesh.PuffWriter;
import dev.sborka.nimbus.clouds.render.CloudBackend;
import dev.sborka.nimbus.clouds.render.CloudFrame;
import dev.sborka.nimbus.clouds.render.CloudMesh;
import dev.sborka.nimbus.clouds.render.band.BoxMesh;
import dev.sborka.nimbus.clouds.shade.CloudLight;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniformStorage;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Vulkan cloud backend for 26.2, built on the game's GpuDevice / RenderPass API. */
public final class GpuCloudBackend implements CloudBackend {
    private static final int USAGE = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING;
    private static final int PUFF_UBO_SIZE = 144;
    private static final int SHADE_UBO_SIZE = 192;
    private static final int STRIDE = PuffWriter.FLOATS_PER_PUFF * Float.BYTES;

    private static final VertexFormat POSITION = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT).build();
    private static final VertexFormat PUFF_INSTANCE = VertexFormat.builder(1)
        .addAttribute("Pos", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Radius", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Heap", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Orient", GpuFormat.RGBA32_FLOAT).build();

    private RenderPipeline surfacePipeline;
    private RenderPipeline thicknessPipeline;
    private RenderPipeline compositePipeline;
    private RenderPipeline hazePipeline;

    private GpuBuffer boxBuffer;
    private GpuBuffer skyBuffer;
    private GpuSampler nearest;
    private GpuSampler linear;
    private DynamicUniformStorage<PuffUniform> puffUniforms;
    private DynamicUniformStorage<ShadeUniform> shadeUniforms;
    private GpuTexture surfaceTexture;
    private GpuTextureView surfaceView;
    private GpuTexture detailTexture;
    private GpuTextureView detailView;
    private GpuTexture thicknessTexture;
    private GpuTextureView thicknessView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private int width;
    private int height;

    @Override
    @Nullable
    public String unavailableReason() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return "GPU device is not initialized";
        }
        String backend = device.getDeviceInfo().backendName();
        if (!"Vulkan".equalsIgnoreCase(backend)) {
            return "Minecraft is using the " + backend + " graphics backend";
        }
        return null;
    }

    @Override
    public boolean outdated() {
        return false;
    }

    @Override
    public void load(ResourceManager manager) throws IOException {
        closePipelines();
        GpuDevice device = RenderSystem.getDevice();
        nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        var puffLayout = com.mojang.blaze3d.pipeline.BindGroupLayout.builder()
            .withUniform("CloudPuff", UniformType.UNIFORM_BUFFER)
            .withSampler("u_scene_depth").build();
        var shadeLayout = com.mojang.blaze3d.pipeline.BindGroupLayout.builder()
            .withUniform("CloudShading", UniformType.UNIFORM_BUFFER)
            .withSampler("u_surface").withSampler("u_detail")
            .withSampler("u_thickness").withSampler("u_depth").build();

        surfacePipeline = compile(device, RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_surface"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_puff"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_puff"))
            .withBindGroupLayout(puffLayout)
            .withVertexBinding(0, POSITION)
            .withVertexBinding(1, PUFF_INSTANCE)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP)
            .withColorTargetState(0, new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM,
                ColorTargetState.WRITE_ALL))
            .withColorTargetState(1, new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM,
                ColorTargetState.WRITE_ALL))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN, true))
            .withCull(true).build(), "surface");

        thicknessPipeline = compile(device, RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_thickness"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_puff"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_puff"))
            .withShaderDefine("THICKNESS")
            .withBindGroupLayout(puffLayout)
            .withVertexBinding(0, POSITION)
            .withVertexBinding(1, PUFF_INSTANCE)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.ADDITIVE),
                GpuFormat.RGBA16_FLOAT, ColorTargetState.WRITE_ALL))
            .withCull(true).build(), "thickness");

        compositePipeline = compile(device, RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_composite"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withBindGroupLayout(shadeLayout)
            .withVertexBinding(0, POSITION)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT),
                GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withCull(false).build(), "composite");

        hazePipeline = compile(device, RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_haze"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withShaderDefine("NO_DEPTH_OUTPUT")
            .withBindGroupLayout(shadeLayout)
            .withVertexBinding(0, POSITION)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT),
                GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
            .withCull(false).build(), "haze");

        boxBuffer = uploadFloats(device, "Nimbus puff box", BoxMesh.puffBox());
        skyBuffer = uploadFloats(device, "Nimbus sky cube", BoxMesh.skyCube());
        puffUniforms = new DynamicUniformStorage<>("Nimbus cloud puff UBO", PUFF_UBO_SIZE, 16);
        shadeUniforms = new DynamicUniformStorage<>("Nimbus cloud shade UBO", SHADE_UBO_SIZE, 4);
    }

    private static RenderPipeline compile(GpuDevice device, RenderPipeline pipeline, String name) throws IOException {
        CompiledRenderPipeline compiled = device.precompilePipeline(pipeline);
        if (!compiled.isValid()) {
            throw new IOException("Could not compile cloud pipeline " + name);
        }
        return pipeline;
    }

    private static GpuBuffer uploadFloats(GpuDevice device, String label, float[] data) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(data.length * Float.BYTES).order(ByteOrder.nativeOrder());
        for (float value : data) {
            buffer.putFloat(value);
        }
        buffer.flip();
        return device.createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, buffer);
    }

    @Override
    public boolean resize(int w, int h) {
        if (surfacePipeline == null || w <= 0 || h <= 0) {
            return false;
        }
        if (surfaceView != null && width == w && height == h) {
            return true;
        }
        closeTargets();
        GpuDevice device = RenderSystem.getDevice();
        try {
            surfaceTexture = device.createTexture(() -> "Nimbus cloud surface", USAGE, GpuFormat.RGBA8_UNORM,
                w, h, 1, 1);
            surfaceView = device.createTextureView(surfaceTexture);
            detailTexture = device.createTexture(() -> "Nimbus cloud detail", USAGE, GpuFormat.RGBA8_UNORM,
                w, h, 1, 1);
            detailView = device.createTextureView(detailTexture);
            thicknessTexture = device.createTexture(() -> "Nimbus cloud thickness", USAGE, GpuFormat.RGBA16_FLOAT,
                w, h, 1, 1);
            thicknessView = device.createTextureView(thicknessTexture);
            depthTexture = device.createTexture(() -> "Nimbus cloud depth", USAGE, GpuFormat.D32_FLOAT,
                w, h, 1, 1);
            depthView = device.createTextureView(depthTexture);
            width = w;
            height = h;
            return true;
        } catch (RuntimeException e) {
            closeTargets();
            return false;
        }
    }

    @Override
    public CloudMesh createMesh() {
        return new GpuMesh();
    }

    @Override
    public void beginFrame() {
    }

    @Override
    public void draw(CloudFrame frame) {
        GpuDevice device = RenderSystem.getDevice();
        Minecraft client = Minecraft.getInstance();
        RenderTarget main = client.gameRenderer.mainRenderTarget();
        RenderTarget cloudTarget = client.levelRenderer.cloudsTarget();
        GpuTextureView sceneDepth = main.getDepthTextureView();
        RenderTarget target = cloudTarget != null ? cloudTarget : main;
        GpuTextureView targetColor = target.getColorTextureView();
        GpuTextureView targetDepth = target.getDepthTextureView();

        drawOffscreen(frame, sceneDepth);
        // Composite straight into the scene target.
        drawComposite(frame, targetColor, targetDepth, false);
        if (frame.shading().immersion() > 0.0f) {
            drawComposite(frame, targetColor, null, true);
        }
        if (puffUniforms != null) {
            puffUniforms.endFrame();
        }
        if (shadeUniforms != null) {
            shadeUniforms.endFrame();
        }
    }

    private void drawOffscreen(CloudFrame frame, GpuTextureView sceneDepth) {
        GpuDevice device = RenderSystem.getDevice();
        Minecraft client = Minecraft.getInstance();
        // Pass 0: nearest surface with depth.
        RenderPassDescriptor surfaceDesc = RenderPassDescriptor.create(() -> "Nimbus cloud nearest")
            .withColorAttachment(surfaceView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f)))
            .withColorAttachment(detailView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f)))
            .withDepthAttachment(depthView, OptionalDouble.of(0.0))
            .withRenderArea(new RenderPass.RenderArea(0, 0, width, height));
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(surfaceDesc)) {
            pass.setPipeline(surfacePipeline);
            pass.bindTexture("u_scene_depth", sceneDepth, nearest);
            drawBands(pass, frame, 0);
        }

        // Pass 1: additive optical depth.
        RenderPassDescriptor thickDesc = RenderPassDescriptor.create(() -> "Nimbus cloud thickness")
            .withColorAttachment(thicknessView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f)))
            .withRenderArea(new RenderPass.RenderArea(0, 0, width, height));
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(thickDesc)) {
            pass.setPipeline(thicknessPipeline);
            pass.bindTexture("u_scene_depth", sceneDepth, nearest);
            drawBands(pass, frame, 1);
        }
    }

    private void drawBands(RenderPass pass, CloudFrame frame, int passIndex) {
        CloudFrame.View view = frame.view();
        boolean reversed = true;
        for (CloudFrame.Band band : frame.bands()) {
            PuffUniform uniform = new PuffUniform(frame.viewProj(), view, band, passIndex, reversed);
            GpuBufferSlice slice = puffUniforms.writeUniform(uniform);
            pass.setUniform("CloudPuff", slice);
            GpuMesh mesh = (GpuMesh) band.mesh();
            if (mesh.buffer == null) {
                continue;
            }
            pass.setVertexBuffer(0, boxBuffer.slice());
            for (int i = 0; i < band.runs(); i++) {
                long offset = (long) band.starts()[i] * STRIDE;
                long length = (long) band.counts()[i] * STRIDE;
                pass.setVertexBuffer(1, mesh.buffer.slice(offset, length));
                pass.draw(BoxMesh.PUFF_BOX_VERTICES, band.counts()[i], 0, 0);
            }
        }
    }

    private void drawComposite(CloudFrame frame, GpuTextureView targetColor, @Nullable GpuTextureView targetDepth,
                               boolean haze) {
        GpuDevice device = RenderSystem.getDevice();
        RenderPassDescriptor desc = RenderPassDescriptor.create(() -> haze ? "Nimbus cloud haze" : "Nimbus cloud composite")
            .withColorAttachment(targetColor)
            .withRenderArea(new RenderPass.RenderArea(0, 0, targetColor.getWidth(0), targetColor.getHeight(0)));
        if (targetDepth != null) {
            desc.withDepthAttachment(targetDepth);
        }
        CloudFrame.Shading shading = frame.shading();
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(desc)) {
            if (haze) {
                pass.setPipeline(hazePipeline);
            } else {
                pass.setPipeline(compositePipeline);
            }
            pass.bindTexture("u_surface", surfaceView, nearest);
            pass.bindTexture("u_detail", detailView, nearest);
            pass.bindTexture("u_thickness", thicknessView, linear);
            pass.bindTexture("u_depth", depthView, nearest);
            float inside = haze ? shading.immersion() : 0.0f;
            ShadeUniform uniform = new ShadeUniform(frame.viewProj(), shading, frame.view(), inside);
            pass.setUniform("CloudShading", shadeUniforms.writeUniform(uniform));
            pass.setVertexBuffer(0, skyBuffer.slice());
            pass.draw(BoxMesh.SKY_CUBE_VERTICES, 1, 0, 0);
        }
    }

    @Override
    public void endFrame() {
    }

    @Override
    public String name() {
        return "VULKAN_GPU_API";
    }

    @Override
    public String description() {
        GpuDevice device = RenderSystem.tryGetDevice();
        if (device == null) {
            return "Vulkan GPU API (device not initialized)";
        }
        var info = device.getDeviceInfo();
        return "GPU '" + info.name() + "', backend '" + info.backendName() + "'";
    }

    @Override
    public double gpuMillis() {
        return -1.0;
    }

    private void closePipelines() {
        surfacePipeline = null;
        thicknessPipeline = null;
        compositePipeline = null;
        hazePipeline = null;
        if (boxBuffer != null) {
            boxBuffer.close();
            boxBuffer = null;
        }
        if (skyBuffer != null) {
            skyBuffer.close();
            skyBuffer = null;
        }
        if (puffUniforms != null) {
            puffUniforms.close();
            puffUniforms = null;
        }
        if (shadeUniforms != null) {
            shadeUniforms.close();
            shadeUniforms = null;
        }
    }

    private void closeTargets() {
        if (surfaceView != null) surfaceView.close();
        if (surfaceTexture != null) surfaceTexture.close();
        if (detailView != null) detailView.close();
        if (detailTexture != null) detailTexture.close();
        if (thicknessView != null) thicknessView.close();
        if (thicknessTexture != null) thicknessTexture.close();
        if (depthView != null) depthView.close();
        if (depthTexture != null) depthTexture.close();
        surfaceView = null; surfaceTexture = null;
        detailView = null; detailTexture = null;
        thicknessView = null; thicknessTexture = null;
        depthView = null; depthTexture = null;
        width = 0;
        height = 0;
    }

    @Override
    public void close() {
        closePipelines();
        closeTargets();
        nearest = null;
        linear = null;
    }

    private final class GpuMesh implements CloudMesh {
        private GpuBuffer buffer;

        @Override
        public void upload(float[] data, int count) {
            GpuDevice device = RenderSystem.getDevice();
            if (count <= 0) {
                if (buffer != null) {
                    GpuBuffer old = buffer;
                    buffer = null;
                    RenderSystem.queueFencedTask(old::close);
                }
                return;
            }
            ByteBuffer bytes = ByteBuffer.allocateDirect(count * STRIDE).order(ByteOrder.nativeOrder());
            bytes.asFloatBuffer().put(data, 0, count * PuffWriter.FLOATS_PER_PUFF);
            bytes.position(0);
            bytes.limit(count * STRIDE);
            GpuBuffer fresh = device.createBuffer(() -> "Nimbus cloud instances", GpuBuffer.USAGE_VERTEX, bytes);
            if (buffer != null) {
                GpuBuffer old = buffer;
                RenderSystem.queueFencedTask(old::close);
            }
            buffer = fresh;
        }

        @Override
        public void close() {
            if (buffer != null) {
                GpuBuffer old = buffer;
                buffer = null;
                RenderSystem.queueFencedTask(old::close);
            }
        }
    }

    private static final class PuffUniform implements DynamicUniformStorage.DynamicUniform {
        private final float[] viewProj;
        private final float[] fade;
        private final float[] origin;
        private final float[] depthRange;
        private final float[] camForwardTime;
        private final float[] misc;

        PuffUniform(Matrix4f viewProj, CloudFrame.View view, CloudFrame.Band band, int passIndex, boolean reversed) {
            this.viewProj = new float[16];
            viewProj.get(this.viewProj);
            this.fade = new float[] {view.drawDistance(), view.fogStart(), view.fogEnd(), view.fogHide()};
            this.origin = new float[] {band.originX(), view.originY(), band.originZ(), band.shift()};
            this.depthRange = new float[] {view.near(), view.far(), view.resolutionScale(), reversed ? 1.0f : 0.0f};
            this.camForwardTime = new float[] {view.forwardX(), view.forwardY(), view.forwardZ(), view.seconds()};
            this.misc = new float[] {view.curvature(), passIndex, band.index(), 0.0f};
        }

        @Override
        public void write(ByteBuffer buffer) {
            writeMat4(buffer, viewProj);
            writeVec4(buffer, fade);
            writeVec4(buffer, origin);
            writeVec4(buffer, depthRange);
            writeVec4(buffer, camForwardTime);
            writeVec4(buffer, misc);
        }
    }

    private static final class ShadeUniform implements DynamicUniformStorage.DynamicUniform {
        private final float[] viewProj;
        private final float[] lightDir;
        private final float[] sun;
        private final float[] skyTop;
        private final float[] skyBottom;
        private final float[] haze;
        private final float[] params;
        private final float[] misc;
        private final float[] misc2;

        ShadeUniform(Matrix4f viewProj, CloudFrame.Shading shading, CloudFrame.View view, float inside) {
            this.viewProj = new float[16];
            viewProj.get(this.viewProj);
            CloudLight.Result light = shading.light();
            this.lightDir = new float[] {shading.lightDir()[0], shading.lightDir()[1], shading.lightDir()[2], 0.0f};
            this.sun = new float[] {light.sunColor().r(), light.sunColor().g(), light.sunColor().b(), 0.0f};
            this.skyTop = new float[] {light.skyTop().r(), light.skyTop().g(), light.skyTop().b(), 0.0f};
            this.skyBottom = new float[] {light.skyBottom().r(), light.skyBottom().g(), light.skyBottom().b(), 0.0f};
            this.haze = new float[] {shading.fogColor()[0], shading.fogColor()[1], shading.fogColor()[2], 0.0f};
            this.params = new float[] {shading.sigma(), light.opacity(), light.greyness(), light.sunsetness()};
            this.misc = new float[] {view.resolutionScale(), view.fogHide(), inside, shading.bright() ? 1.0f : 0.0f};
            this.misc2 = new float[] {1.0f, shading.sunSin(), 0.0f, 0.0f};
        }

        @Override
        public void write(ByteBuffer buffer) {
            writeMat4(buffer, viewProj);
            writeVec4(buffer, lightDir);
            writeVec4(buffer, sun);
            writeVec4(buffer, skyTop);
            writeVec4(buffer, skyBottom);
            writeVec4(buffer, haze);
            writeVec4(buffer, params);
            writeVec4(buffer, misc);
            writeVec4(buffer, misc2);
        }
    }

    private static void writeMat4(ByteBuffer buffer, float[] m) {
        for (int i = 0; i < 16; i++) {
            buffer.putFloat(m[i]);
        }
    }

    private static void writeVec4(ByteBuffer buffer, float[] v) {
        for (int i = 0; i < 4; i++) {
            buffer.putFloat(v[i]);
        }
    }
}
