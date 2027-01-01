package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.clouds.render.CloudFrame;

import java.io.IOException;
import java.util.Map;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * The puff program, used by both coverage passes: the nearest surface pass (G-buffer and depth) and the additive
 * thickness pass. Holds the uniform locations and sets the per frame, per pass and per band values.
 */
final class PuffPass implements AutoCloseable {
    /** Texture unit of the scene depth. */
    static final int SCENE_DEPTH_UNIT = 0;
    /** Texture unit of the Distant Horizons depth. */
    static final int DH_DEPTH_UNIT = 1;

    private Shader shader;
    private Shader.Uniform viewProj;
    private Shader.Uniform origin;
    private Shader.Uniform coverShift;
    private Shader.Uniform weight;
    private Shader.Uniform time;
    private Shader.Uniform curvature;
    private Shader.Uniform depthRange;
    private Shader.Uniform camForward;
    private Shader.Uniform fade;
    private Shader.Uniform pass;
    private Shader.Uniform band;
    private Shader.Uniform resScale;
    private Shader.Uniform reversedDepth;
    private Shader.Uniform cloudFar;
    private Shader.Uniform dhEnabled;
    private Shader.Uniform dhInverseProj;
    private Shader.Uniform dhEmptyDepth;
    private Shader.Uniform dhZeroToOne;

    void load(ResourceManager manager) throws IOException {
        close();
        shader = new Shader(manager, "clouds_puff", Map.of());
        shader.bind();
        shader.uniform("u_scene_depth").setInt(SCENE_DEPTH_UNIT);
        shader.uniform("u_dh_depth").setInt(DH_DEPTH_UNIT);
        dhEnabled = shader.uniform("u_dh_enabled");
        dhInverseProj = shader.uniform("u_dh_inverse_proj");
        dhEmptyDepth = shader.uniform("u_dh_empty_depth");
        dhZeroToOne = shader.uniform("u_dh_zero_to_one");
        viewProj = shader.uniform("u_view_proj");
        origin = shader.uniform("u_origin");
        coverShift = shader.uniform("u_cover_shift");
        weight = shader.uniform("u_weight");
        time = shader.uniform("u_time");
        curvature = shader.uniform("u_curvature");
        depthRange = shader.uniform("u_depth_range");
        camForward = shader.uniform("u_cam_forward");
        fade = shader.uniform("u_fade");
        pass = shader.uniform("u_pass");
        band = shader.uniform("u_band");
        resScale = shader.uniform("u_res_scale");
        reversedDepth = shader.uniform("u_reversed_depth");
        cloudFar = shader.uniform("u_cloud_far");
    }

    boolean ready() {
        return shader != null && shader.isComplete();
    }

    /** Binds the program and sets everything that is the same for all bands and both passes. */
    void beginFrame(Matrix4f cloudViewProj, CloudFrame.View view) {
        shader.bind();
        viewProj.setMat4(cloudViewProj);
        time.setFloat(view.seconds());
        curvature.setFloat(view.curvature());
        depthRange.setVec2(view.near(), view.far());
        cloudFar.setFloat(view.cloudFar());
        camForward.setVec3(view.forwardX(), view.forwardY(), view.forwardZ());
        fade.setVec4(view.drawDistance(), view.fogStart(), view.fogEnd(), view.fogHide());
        resScale.setFloat(view.resolutionScale());
        reversedDepth.setFloat(GlContext.reversedDepth() ? 1.0f : 0.0f);
    }

    /** Adds the Distant Horizons terrain to the scene depth; null when there is none this frame. */
    void setDistantTerrain(@Nullable DhDepth.Frame dh) {
        dhEnabled.setFloat(dh == null ? 0.0f : 1.0f);
        if (dh != null) {
            dhInverseProj.setMat4(dh.inverseProj());
            dhEmptyDepth.setFloat(dh.empty());
            dhZeroToOne.setFloat(dh.zeroToOne() ? 1.0f : 0.0f);
        }
    }

    /** 0 for the nearest surface pass, 1 for the thickness pass. */
    void setPass(int index) {
        pass.setFloat(index);
    }

    void setBand(int index, float originX, float originY, float originZ, float shift, float share) {
        band.setFloat(index);
        weight.setFloat(share);
        origin.setVec3(originX, originY, originZ);
        coverShift.setFloat(shift);
    }

    @Override
    public void close() {
        if (shader != null) {
            shader.close();
        }
        shader = null;
    }
}
