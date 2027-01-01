package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.Nimbus;
import dev.sborka.nimbus.clouds.render.CloudBackend;
import dev.sborka.nimbus.clouds.render.CloudFrame;
import dev.sborka.nimbus.clouds.render.CloudMesh;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;

/**
 * Raw OpenGL backend: the nearest surface pass and the thickness pass into an offscreen G-buffer, then the composite
 * into the scene. Both GL paths share all of it; they differ only in texture allocation and instance submission.
 */
public final class GlCloudBackend implements CloudBackend {
    private static final int MAX_ERRORS_PER_STAGE = 8;

    private final PuffPass puffPass = new PuffPass();
    private final CompositePass composite = new CompositePass();
    private final CloudTargets targets = new CloudTargets();
    private final GpuTimer timer = new GpuTimer();
    private final GlPasses passes = new GlPasses();
    private final GlState state = new GlState();
    private final Set<String> seenErrors = new HashSet<>();
    private GlSupport.Path activePath = GlSupport.Path.NONE;

    @Override
    @Nullable
    public String unavailableReason() {
        return GlSupport.unavailableReason();
    }

    @Override
    public boolean outdated() {
        return GlSupport.path() != activePath;
    }

    @Override
    public void load(ResourceManager manager) throws IOException {
        DhDepth.register();
        puffPass.load(manager);
        composite.load(manager);
        activePath = GlSupport.path();
    }

    @Override
    public boolean resize(int width, int height) {
        if (!targets.matches(width, height, activePath) && !targets.create(width, height, activePath)) {
            return false;
        }
        return puffPass.ready() && composite.ready();
    }

    @Override
    public CloudMesh createMesh() {
        return new GlBandMesh();
    }

    @Override
    public void beginFrame() {
        state.save();
        // Errors left over from earlier rendering must not be blamed on the clouds.
        int left = MAX_ERRORS_PER_STAGE;
        while (left > 0 && GL11.glGetError() != GL11.GL_NO_ERROR) {
            left--;
        }
    }

    @Override
    public void draw(CloudFrame frame) {
        checkStage("upload");
        Minecraft client = Minecraft.getInstance();
        timer.begin();
        try {
            passes.drawPasses(client, targets, puffPass, activePath == GlSupport.Path.MODERN, frame);
            checkStage("cloud passes");
            passes.drawComposite(client, composite, targets, frame);
            checkStage("composite");
        } finally {
            timer.end();
        }
    }

    @Override
    public boolean crossFades() {
        return true;
    }

    @Override
    public int distantReach() {
        return DhDepth.reach();
    }

    @Override
    public boolean terrainFogRemoved() {
        return DhDepth.fogRemoved();
    }

    @Override
    public void endFrame() {
        state.restore();
    }

    private void checkStage(String stage) {
        int error = GL11.glGetError();
        if (error != GL11.GL_NO_ERROR && seenErrors.add(stage + error)) {
            Nimbus.LOGGER.warn("Cloud rendering: OpenGL error 0x{} after {}", Integer.toHexString(error), stage);
        }
    }

    @Override
    public String name() {
        return activePath.name();
    }

    @Override
    public String description() {
        return "GPU '" + GL11.glGetString(GL11.GL_RENDERER) + "', OpenGL '" + GL11.glGetString(GL11.GL_VERSION) + "'";
    }

    @Override
    public double gpuMillis() {
        return timer.averageMs();
    }

    @Override
    public void close() {
        puffPass.close();
        composite.close();
        targets.close();
        passes.close();
        timer.close();
        activePath = GlSupport.Path.NONE;
    }
}
