package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.clouds.render.CloudFrame;

import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** GL pass submission and composite for one cloud frame; {@link GlState} puts the game's state back afterwards. */
final class GlPasses implements AutoCloseable {
    /** Own framebuffer around the game's textures; versions since 1.21.5 expose no framebuffer to bind. */
    private int sceneFbo;

    void drawPasses(Minecraft client, CloudTargets targets, PuffPass puffPass, boolean baseInstance,
                    CloudFrame frame) {
        boolean reversedDepth = GlContext.reversedDepth();
        targets.bind();
        GL11.glClearColor(0.0f, 0.0f, 0.0f, 0.0f);
        GL11.glClearDepth(reversedDepth ? 0.0 : 1.0);
        GL20.glDrawBuffers(new int[] {CloudTargets.SURFACE, CloudTargets.DETAIL, CloudTargets.THICKNESS});
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(true);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

        GL13.glActiveTexture(GL13.GL_TEXTURE0 + PuffPass.SCENE_DEPTH_UNIT);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, SceneTarget.sceneDepth(client));
        DhDepth.Frame dh = DhDepth.take();
        if (dh != null) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + PuffPass.DH_DEPTH_UNIT);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, dh.texture());
        }
        // Only the far faces of each box: every ray through a box rasterizes it exactly once.
        GL11.glEnable(GL11.GL_CULL_FACE);
        puffPass.beginFrame(frame.cloudViewProj(), frame.view());
        puffPass.setDistantTerrain(dh);

        // Pass 0: nearest surface, depth tested.
        GL20.glDrawBuffers(new int[] {CloudTargets.SURFACE, CloudTargets.DETAIL});
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(reversedDepth ? GL11.GL_GREATER : GL11.GL_LESS);
        GL11.glDisable(GL11.GL_BLEND);
        puffPass.setPass(0);
        drawBands(puffPass, baseInstance, frame);

        // Pass 1: optical depth of every puff, added up.
        GL20.glDrawBuffers(new int[] {CloudTargets.THICKNESS});
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendEquation(GL14.GL_FUNC_ADD);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        puffPass.setPass(1);
        drawBands(puffPass, baseInstance, frame);
    }

    private static void drawBands(PuffPass puffPass, boolean baseInstance, CloudFrame frame) {
        for (CloudFrame.Band band : frame.bands()) {
            puffPass.setBand(band.index(), band.originX(), frame.view().originY(), band.originZ(), band.shift(),
                band.weight());
            GlBandMesh mesh = (GlBandMesh) band.mesh();
            mesh.bind();
            mesh.draw(band.starts(), band.counts(), band.runs(), baseInstance);
        }
    }

    private void bindScene(Minecraft client) {
        if (sceneFbo == 0) {
            sceneFbo = GL30.glGenFramebuffers();
        }
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneFbo);
        // Attached anew every frame: the game recreates its textures on resize.
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
            SceneTarget.color(client), 0);
        GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D,
            SceneTarget.depth(client), 0);
        GL11.glViewport(0, 0, SceneTarget.width(client), SceneTarget.height(client));
    }

    void drawComposite(Minecraft client, CompositePass composite, CloudTargets targets, CloudFrame frame) {
        bindScene(client);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GlContext.reversedDepth() ? GL11.GL_GEQUAL : GL11.GL_LEQUAL);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendEquation(GL14.GL_FUNC_ADD);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
            GL11.GL_ONE_MINUS_SRC_ALPHA);

        CloudFrame.Shading shading = frame.shading();
        composite.draw(frame.viewProj(), targets, shading.light(), shading.lightDir(), shading.fogColor(),
            shading.sigma(), shading.sunSin(), frame.view().resolutionScale(), frame.view().fogHide(),
            shading.bright(), frame.view().depthRemapA(), frame.view().depthRemapB());
        // The clouds within a few blocks of the camera are haze without faces, over everything behind them. The
        // thickness pass already stopped their optical depth at the terrain, so no depth test; no depth written.
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        composite.drawHaze();
    }

    @Override
    public void close() {
        if (sceneFbo != 0) {
            GL30.glDeleteFramebuffers(sceneFbo);
        }
        sceneFbo = 0;
    }
}
