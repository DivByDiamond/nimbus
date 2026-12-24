package dev.sborka.nimbus.clouds.gpu;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import dev.sborka.nimbus.clouds.field.mesh.PuffWriter;
import dev.sborka.nimbus.clouds.render.CloudBackend;
import dev.sborka.nimbus.clouds.render.CloudFrame;
import dev.sborka.nimbus.clouds.render.CloudMesh;
import dev.sborka.nimbus.clouds.render.band.BoxMesh;
import dev.sborka.nimbus.clouds.shade.CloudLight;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Vulkan cloud backend for 26.3 (renderpearl). Prepares offscreen targets before the main pass and composites in it. */
public final class GpuCloudBackend implements CloudBackend {
    private int usage() { return GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING; }
    private static final int PUFF_UBO_SIZE = 144;
    private static final int SHADE_UBO_SIZE = 192;
    private static final int STRIDE = PuffWriter.FLOATS_PER_PUFF * Float.BYTES;
    private static final int RING_BLOCKS = 16;

    private static final VertexFormat POSITION = VertexFormat.builder(0)
        .addAttribute("Position", GpuFormat.RGB32_FLOAT).build();
    private static final VertexFormat PUFF_INSTANCE = VertexFormat.builder(1)
        .addAttribute("Pos", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Radius", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Heap", GpuFormat.RGBA32_FLOAT)
        .addAttribute("Orient", GpuFormat.RGBA32_FLOAT).build();

    private CompiledRenderPipeline surfacePipeline;
    private CompiledRenderPipeline thicknessPipeline;
    private CompiledRenderPipeline compositePipeline;
    private CompiledRenderPipeline hazePipeline;

    private GpuBuffer boxBuffer;
    private GpuBuffer skyBuffer;
    private GpuSampler nearest;
    private GpuSampler linear;
    private UniformRing uniforms;
    private GpuTexture surfaceTexture;
    private GpuTextureView surfaceView;
    private GpuTexture detailTexture;
    private GpuTextureView detailView;
    private GpuTexture thicknessTexture;
    private GpuTextureView thicknessView;
    private GpuTexture depthTexture;
    private GpuTextureView depthView;
    private GpuTexture dummyDepthTexture;
    private GpuTextureView dummyDepthView;
    private int width;
    private int height;
    private boolean direct;
    private @Nullable CloudFrame pending;
    private boolean rotatePending;
    private int blockSize;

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
    public boolean deferred() {
        return true;
    }

    @Override
    public void setDirect(boolean direct) {
        this.direct = direct;
    }

    @Override
    public void load(ResourceManager manager) throws IOException {
        closePipelines();
        GpuDevice device = RenderSystem.getDevice();
        int alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        blockSize = roundUp(SHADE_UBO_SIZE, alignment);
        uniforms = new UniformRing(blockSize * RING_BLOCKS, blockSize);
        nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        BindGroupLayout puffLayout = BindGroupLayout.builder()
            .withUniform("CloudPuff", UniformType.UNIFORM_BUFFER)
            .withUniform("u_scene_depth", UniformType.COMBINED_IMAGE_SAMPLER).build();
        BindGroupLayout shadeLayout = BindGroupLayout.builder()
            .withUniform("CloudShading", UniformType.UNIFORM_BUFFER)
            .withUniform("u_surface", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("u_detail", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("u_thickness", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("u_depth", UniformType.COMBINED_IMAGE_SAMPLER).build();

        RenderPipeline surface = RenderPipeline.builder()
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
            .withCull(true).build();
        RenderPipeline thickness = RenderPipeline.builder()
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
            .withCull(true).build();
        RenderPipeline composite = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_composite"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withBindGroupLayout(shadeLayout)
            .withVertexBinding(0, POSITION)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT),
                GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withCull(false).build();
        RenderPipeline haze = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("nimbus", "gpu_clouds_haze"))
            .withVertexShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("nimbus", "core/gpu_clouds_shading"))
            .withShaderDefine("NO_DEPTH_OUTPUT")
            .withBindGroupLayout(shadeLayout)
            .withVertexBinding(0, POSITION)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT),
                GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false).build();

        Map<Identifier, ShaderSource.CachedIncludeSource> includes = ShaderManager.listAllIncludes(manager);
        ShaderSource source = new ShaderSource() {
            @Override
            public @Nullable String getShader(Identifier id, ShaderType type) {
                Identifier location = type.idConverter().idToFile(id);
                try {
                    return manager.getResourceOrThrow(location).readAllAsString();
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public ShaderSource.@Nullable CachedIncludeSource getInclude(Identifier id) {
                return includes.get(id);
            }

            @Override
            public void close() {
                includes.values().forEach(ShaderSource.CachedIncludeSource::close);
            }
        };
        try {
            surfacePipeline = compile(device, source, surface, "surface");
            thicknessPipeline = compile(device, source, thickness, "thickness");
            compositePipeline = compile(device, source, composite, "composite");
            hazePipeline = compile(device, source, haze, "haze");
        } finally {
            source.close();
        }

        boxBuffer = uploadFloats(device, "Nimbus puff box", BoxMesh.puffBox());
        skyBuffer = uploadFloats(device, "Nimbus sky cube", BoxMesh.skyCube());
        dummyDepthTexture = device.createTexture("Nimbus scene depth dummy", 13, GpuFormat.D32_FLOAT, 1, 1, 1, 1);
        dummyDepthView = device.createTextureView(dummyDepthTexture);
        device.createCommandEncoder().clearDepthTexture(dummyDepthTexture, 0.0);
    }

    private static int roundUp(int value, int alignment) {
        return (value + alignment - 1) / alignment * alignment;
    }

    private CompiledRenderPipeline compile(GpuDevice device, ShaderSource source, RenderPipeline pipeline, String name)
        throws IOException {
        var future = device.compilePipeline(pipeline, source, Runnable::run);
        CompiledRenderPipeline.Pending pending = future.join();
        CompiledRenderPipeline compiled = pending == null ? null : pending.finishCompile();
        if (compiled == null) {
            throw new IOException("Could not compile cloud pipeline " + name);
        }
        return compiled;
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
            surfaceTexture = device.createTexture(() -> "Nimbus cloud surface", usage(), GpuFormat.RGBA8_UNORM, w, h, 1, 1);
            surfaceView = device.createTextureView(surfaceTexture);
            detailTexture = device.createTexture(() -> "Nimbus cloud detail", usage(), GpuFormat.RGBA8_UNORM, w, h, 1, 1);
            detailView = device.createTextureView(detailTexture);
            thicknessTexture = device.createTexture(() -> "Nimbus cloud thickness", usage(), GpuFormat.RGBA16_FLOAT, w, h, 1, 1);
            thicknessView = device.createTextureView(thicknessTexture);
            depthTexture = device.createTexture(() -> "Nimbus cloud depth", usage(), GpuFormat.D32_FLOAT, w, h, 1, 1);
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
        if (uniforms != null) {
            // Rotation creates a fence through the single command encoder, which is illegal while a pass is open.
            // The deferred composite runs inside the game's main pass, so rotate here, before the next pass opens.
            if (pending != null || rotatePending) {
                pending = null;
                rotatePending = false;
                uniforms.rotate();
            }
            uniforms.beginFrame();
        }
    }

    @Override
    public void draw(CloudFrame frame) {
        Minecraft client = Minecraft.getInstance();
        RenderTarget target = client.gameRenderer.mainRenderTarget();
        GpuTextureView sceneDepth = direct ? target.getDepthTextureView() : dummyDepthView;
        uniforms.beginFrame();
        drawOffscreen(frame, sceneDepth);
        pending = frame;
        if (direct) {
            GpuTextureView color = target.getColorTextureView();
            GpuTextureView depth = target.getDepthTextureView();
            RenderPassDescriptor.Builder desc = RenderPassDescriptor.builder(() -> "Nimbus cloud composite")
                .withColorAttachment(color)
                .withDepthAttachment(depth);
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(desc.build())) {
                drawCompositeInPass(frame, pass);
            }
            pending = null;
            rotatePending = false;
            uniforms.rotate();
        }
    }

    private void drawOffscreen(CloudFrame frame, GpuTextureView sceneDepth) {
        GpuDevice device = RenderSystem.getDevice();
        RenderPassDescriptor surfaceDesc = RenderPassDescriptor.builder(() -> "Nimbus cloud nearest")
            .withColorAttachment(surfaceView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f)))
            .withColorAttachment(detailView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f)))
            .withDepthAttachment(depthView, OptionalDouble.of(0.0)).build();
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(surfaceDesc)) {
            pass.setPipeline(surfacePipeline);
            pass.setUniform("u_scene_depth", sceneDepth, nearest);
            drawBandsForPass(pass, frame, 0);
        }

        RenderPassDescriptor thickDesc = RenderPassDescriptor.builder(() -> "Nimbus cloud thickness")
            .withColorAttachment(thicknessView, Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 0.0f))).build();
        try (RenderPass pass = device.createCommandEncoder().createRenderPass(thickDesc)) {
            pass.setPipeline(thicknessPipeline);
            pass.setUniform("u_scene_depth", sceneDepth, nearest);
            drawBandsForPass(pass, frame, 1);
        }
    }

    // Draws both passes; the caller sets the pipeline per pass. Kept simple: the pass is called once per pipeline.
    private void drawBandsForPass(RenderPass pass, CloudFrame frame, int passIndex) {
        CloudFrame.View view = frame.view();
        for (CloudFrame.Band band : frame.bands()) {
            GpuBufferSlice slice = uniforms.write(writePuff(frame.viewProj(), view, band, passIndex));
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

    private void drawCompositeInPass(CloudFrame frame, RenderPass pass) {
        CloudFrame.Shading shading = frame.shading();
        pass.setPipeline(compositePipeline);
        bindShadeTextures(pass);
        pass.setUniform("CloudShading", uniforms.write(writeShade(frame.viewProj(), shading, frame.view(), 0.0f)));
        pass.setVertexBuffer(0, skyBuffer.slice());
        pass.draw(BoxMesh.SKY_CUBE_VERTICES, 1, 0, 0);
        if (shading.immersion() > 0.0f) {
            pass.setPipeline(hazePipeline);
            bindShadeTextures(pass);
            pass.setUniform("CloudShading", uniforms.write(writeShade(frame.viewProj(), shading, frame.view(),
                shading.immersion())));
            pass.setVertexBuffer(0, skyBuffer.slice());
            pass.draw(BoxMesh.SKY_CUBE_VERTICES, 1, 0, 0);
        }
    }

    private void bindShadeTextures(RenderPass pass) {
        pass.setUniform("u_surface", surfaceView, nearest);
        pass.setUniform("u_detail", detailView, nearest);
        pass.setUniform("u_thickness", thicknessView, linear);
        pass.setUniform("u_depth", depthView, nearest);
    }

    @Override
    public void composite(Object renderPass) {
        if (!(renderPass instanceof RenderPass pass) || pending == null) {
            return;
        }
        drawCompositeInPass(pending, pass);
        pending = null;
        rotatePending = true;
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
        if (surfacePipeline != null) surfacePipeline.close();
        if (thicknessPipeline != null) thicknessPipeline.close();
        if (compositePipeline != null) compositePipeline.close();
        if (hazePipeline != null) hazePipeline.close();
        surfacePipeline = null; thicknessPipeline = null; compositePipeline = null; hazePipeline = null;
        if (boxBuffer != null) { boxBuffer.close(); boxBuffer = null; }
        if (skyBuffer != null) { skyBuffer.close(); skyBuffer = null; }
        if (uniforms != null) { uniforms.close(); uniforms = null; }
        pending = null;
        rotatePending = false;
        if (dummyDepthView != null) { dummyDepthView.close(); dummyDepthView = null; }
        if (dummyDepthTexture != null) { dummyDepthTexture.close(); dummyDepthTexture = null; }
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
        width = 0; height = 0;
    }

    @Override
    public void close() {
        closePipelines();
        closeTargets();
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

    private final class UniformRing implements AutoCloseable {
        private final MappableRingBuffer ring;
        private final int blockSize;
        private int next;

        UniformRing(int size, int blockSize) {
            this.ring = new MappableRingBuffer(() -> "Nimbus cloud UBO", 130, size);
            this.blockSize = blockSize;
        }

        void beginFrame() {
            next = 0;
        }

        GpuBufferSlice write(CloudUniform uniform) {
            if (next >= RING_BLOCKS) {
                next = 0;
            }
            int offset = next * blockSize;
            GpuBuffer buffer = ring.currentBuffer();
            try (GpuBufferSlice.MappedView view = buffer.slice(offset, blockSize).map(false, true)) {
                uniform.write(view.data());
            }
            next++;
            return buffer.slice(offset, blockSize);
        }

        void rotate() {
            ring.rotate();
        }

        @Override
        public void close() {
            ring.close();
        }
    }

    private interface CloudUniform {
        void write(ByteBuffer buffer);
    }

    private static CloudUniform writePuff(Matrix4f viewProj, CloudFrame.View view, CloudFrame.Band band, int passIndex) {
        float[] m = new float[16];
        viewProj.get(m);
        float[] fade = {view.drawDistance(), view.fogStart(), view.fogEnd(), view.fogHide()};
        float[] origin = {band.originX(), view.originY(), band.originZ(), band.shift()};
        float[] depthRange = {view.near(), view.far(), view.resolutionScale(), 1.0f};
        float[] camForwardTime = {view.forwardX(), view.forwardY(), view.forwardZ(), view.seconds()};
        float[] misc = {view.curvature(), passIndex, band.index(), 0.0f};
        return buffer -> {
            writeMat4(buffer, m);
            writeVec4(buffer, fade);
            writeVec4(buffer, origin);
            writeVec4(buffer, depthRange);
            writeVec4(buffer, camForwardTime);
            writeVec4(buffer, misc);
        };
    }

    private static CloudUniform writeShade(Matrix4f viewProj, CloudFrame.Shading shading, CloudFrame.View view,
                                           float inside) {
        float[] m = new float[16];
        viewProj.get(m);
        CloudLight.Result light = shading.light();
        float[] lightDir = {shading.lightDir()[0], shading.lightDir()[1], shading.lightDir()[2], 0.0f};
        float[] sun = {light.sunColor().r(), light.sunColor().g(), light.sunColor().b(), 0.0f};
        float[] skyTop = {light.skyTop().r(), light.skyTop().g(), light.skyTop().b(), 0.0f};
        float[] skyBottom = {light.skyBottom().r(), light.skyBottom().g(), light.skyBottom().b(), 0.0f};
        float[] haze = {shading.fogColor()[0], shading.fogColor()[1], shading.fogColor()[2], 0.0f};
        float[] params = {shading.sigma(), light.opacity(), light.greyness(), light.sunsetness()};
        float[] misc = {view.resolutionScale(), view.fogHide(), inside, shading.bright() ? 1.0f : 0.0f};
        float[] misc2 = {1.0f, shading.sunSin(), 0.0f, 0.0f};
        return buffer -> {
            writeMat4(buffer, m);
            writeVec4(buffer, lightDir);
            writeVec4(buffer, sun);
            writeVec4(buffer, skyTop);
            writeVec4(buffer, skyBottom);
            writeVec4(buffer, haze);
            writeVec4(buffer, params);
            writeVec4(buffer, misc);
            writeVec4(buffer, misc2);
        };
    }

    private static void writeMat4(ByteBuffer buffer, float[] m) {
        for (int i = 0; i < 16; i++) buffer.putFloat(m[i]);
    }

    private static void writeVec4(ByteBuffer buffer, float[] v) {
        for (int i = 0; i < 4; i++) buffer.putFloat(v[i]);
    }
}
