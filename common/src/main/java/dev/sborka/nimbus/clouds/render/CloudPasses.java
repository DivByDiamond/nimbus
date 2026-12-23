package dev.sborka.nimbus.clouds.render;

import dev.sborka.nimbus.WeatherState;
import dev.sborka.nimbus.clouds.config.CloudConfig;
import dev.sborka.nimbus.clouds.config.CloudSettings;
import dev.sborka.nimbus.clouds.field.BandSpec;
import dev.sborka.nimbus.clouds.field.mesh.BandGeometry;
import dev.sborka.nimbus.clouds.gl.CloudTargets;
import dev.sborka.nimbus.clouds.gl.GlSupport;
import dev.sborka.nimbus.clouds.render.band.BandCuller;
import dev.sborka.nimbus.clouds.render.band.BandStreamer;
import dev.sborka.nimbus.clouds.render.pass.CompositePass;
import dev.sborka.nimbus.clouds.render.pass.PuffPass;
import dev.sborka.nimbus.clouds.shade.CloudFog;
import dev.sborka.nimbus.clouds.shade.CloudLight;
import dev.sborka.nimbus.fog.FogConfig;
import dev.sborka.nimbus.fog.FogHooks;
import dev.sborka.nimbus.fog.control.FogOverride;
import dev.sborka.nimbus.math.SkyMath;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** GL pass submission, composite and state restore for one cloud frame. */
final class CloudPasses {
    /** Extinction per unit of optical depth at the default density. */
    private static final float SIGMA = 0.075f;

    private CloudPasses() {}

    static void drawPasses(Minecraft client, CloudTargets targets, PuffPass puffPass, GlSupport.Path activePath,
                           List<BandStreamer> streamers, BandGeometry[] drawn, BandCuller[] cullers,
                           float[] hidden, float[] originX, float[] originZ, float[] shift, float originY) {
        targets.bind();
        RenderSystem.clearColor(0.0f, 0.0f, 0.0f, 0.0f);
        RenderSystem.clearDepth(1.0);
        GL20.glDrawBuffers(new int[] {CloudTargets.SURFACE, CloudTargets.DETAIL, CloudTargets.THICKNESS});
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.depthMask(true);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + PuffPass.SCENE_DEPTH_UNIT);
        RenderSystem.bindTexture(client.getMainRenderTarget().getDepthTextureId());
        // Only the far faces of each box: every ray through a box rasterizes it exactly once.
        RenderSystem.enableCull();
        boolean baseInstance = activePath == GlSupport.Path.MODERN;

        // Pass 0: nearest surface, depth tested.
        GL20.glDrawBuffers(new int[] {CloudTargets.SURFACE, CloudTargets.DETAIL});
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LESS);
        RenderSystem.disableBlend();
        puffPass.setPass(0);
        drawBands(puffPass, baseInstance, streamers, drawn, cullers, hidden, originX, originY, originZ, shift);

        // Pass 1: optical depth of every puff, added up.
        int[] drawBuffer = new int[] {CloudTargets.THICKNESS};
        GL20.glDrawBuffers(drawBuffer);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        puffPass.setPass(1);
        drawBands(puffPass, baseInstance, streamers, drawn, cullers, hidden, originX, originY, originZ, shift);
    }

    private static void drawBands(PuffPass puffPass, boolean baseInstance, List<BandStreamer> streamers,
                                  BandGeometry[] drawn, BandCuller[] cullers, float[] hidden, float[] originX,
                                  float originY, float[] originZ, float[] shift) {
        for (int b = 0; b < BandSpec.COUNT; b++) {
            if (drawn[b] == null || cullers[b].runs() == 0 || hidden[b] >= 0.995f) {
                continue;
            }
            puffPass.setBand(b, originX[b], originY, originZ[b], shift[b]);
            BandStreamer streamer = streamers.get(b);
            streamer.mesh().bind();
            streamer.mesh().draw(cullers[b].starts(), cullers[b].counts(), cullers[b].runs(), baseInstance);
        }
    }

    static void drawComposite(ClientLevel level, CloudSettings settings, float partialTick, Minecraft client,
                              CompositePass composite, CloudTargets targets, Matrix4f rotationViewProj,
                              int resolutionScale, float[] lightDir, float immersion) {
        RenderTarget target = client.levelRenderer.getCloudsTarget();
        if (target == null) {
            target = client.getMainRenderTarget();
        }
        target.bindWrite(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

        float[] sun = SkyMath.sunDirection(level.getTimeOfDay(partialTick));
        float rain = level.getRainLevel(partialTick);
        float thunder = level.getThunderLevel(partialTick);
        float cover = (float) WeatherState.cloudiness(level.getGameTime(), level.getDayTime(), rain, thunder,
            FogOverride.client().frequency(FogConfig.frequency()), FogConfig.morningFog());
        CloudLight.Result light = CloudLight.compute(sun[1], cover, rain, thunder, settings.density());
        float sign = CloudLight.sunLights(sun[1]) ? 1.0f : -1.0f;
        lightDir[0] = sun[0] * sign;
        lightDir[1] = sun[1] * sign;
        lightDir[2] = sun[2] * sign;
        float sigma = SIGMA * (settings.density() / (float) CloudConfig.DEFAULT_DENSITY)
            * (1.0f + 0.3f * light.greyness());
        composite.draw(rotationViewProj, targets, light, lightDir, FogCompat.shaderFogColor(), sigma, sun[1],
            resolutionScale, CloudFog.hideAll((float) SkyMath.clamp01(FogHooks.density(partialTick))));
        if (immersion > 0.0f) {
            // Inside a cloud the haze covers the whole view, terrain included, and must not write depth.
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            composite.drawHaze(immersion);
        }
    }

    /**
     * Leaves GL the way vanilla expects it outside a draw call: no program, VAO or array buffer bound, default
     * blending, depth and culling, texture units cleared, the main target bound.
     */
    static void restoreState(Minecraft client) {
        GL30.glBindVertexArray(0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL20.glUseProgram(0);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.colorMask(true, true, true, true);
        for (int unit = 4; unit >= 0; unit--) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
            RenderSystem.bindTexture(0);
        }
        client.getMainRenderTarget().bindWrite(true);
    }
}
