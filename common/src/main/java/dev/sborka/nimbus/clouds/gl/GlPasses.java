package dev.sborka.nimbus.clouds.gl;

import dev.sborka.nimbus.clouds.render.CloudFrame;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** GL pass submission, composite and state restore for one cloud frame. */
final class GlPasses {
    private GlPasses() {}

    static void drawPasses(Minecraft client, CloudTargets targets, PuffPass puffPass, boolean baseInstance,
                           CloudFrame frame) {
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
        puffPass.beginFrame(frame.viewProj(), frame.view());

        // Pass 0: nearest surface, depth tested.
        GL20.glDrawBuffers(new int[] {CloudTargets.SURFACE, CloudTargets.DETAIL});
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LESS);
        RenderSystem.disableBlend();
        puffPass.setPass(0);
        drawBands(puffPass, baseInstance, frame);

        // Pass 1: optical depth of every puff, added up.
        int[] drawBuffer = new int[] {CloudTargets.THICKNESS};
        GL20.glDrawBuffers(drawBuffer);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        puffPass.setPass(1);
        drawBands(puffPass, baseInstance, frame);
    }

    private static void drawBands(PuffPass puffPass, boolean baseInstance, CloudFrame frame) {
        for (CloudFrame.Band band : frame.bands()) {
            puffPass.setBand(band.index(), band.originX(), frame.view().originY(), band.originZ(), band.shift());
            GlBandMesh mesh = (GlBandMesh) band.mesh();
            mesh.bind();
            mesh.draw(band.starts(), band.counts(), band.runs(), baseInstance);
        }
    }

    static void drawComposite(Minecraft client, CompositePass composite, CloudTargets targets, CloudFrame frame) {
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

        CloudFrame.Shading shading = frame.shading();
        composite.draw(frame.viewProj(), targets, shading.light(), shading.lightDir(), shading.fogColor(),
            shading.sigma(), shading.sunSin(), frame.view().resolutionScale(), frame.view().fogHide());
        if (shading.immersion() > 0.0f) {
            // Inside a cloud the haze covers the whole view, terrain included, and must not write depth.
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            composite.drawHaze(shading.immersion());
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
