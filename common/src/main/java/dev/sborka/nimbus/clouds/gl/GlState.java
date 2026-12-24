package dev.sborka.nimbus.clouds.gl;

import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

/**
 * Remembers every piece of GL state the cloud passes touch and puts it back. The game caches GL state in ways that
 * differ between versions; leaving the context exactly as found keeps every one of those caches right.
 */
final class GlState {
    private static final int UNITS = 5;
    private static final int[] SWITCHES = {GL11.GL_BLEND, GL11.GL_DEPTH_TEST, GL11.GL_CULL_FACE,
        GL11.GL_SCISSOR_TEST, GL11.GL_STENCIL_TEST, GL11.GL_POLYGON_OFFSET_FILL, GL11.GL_COLOR_LOGIC_OP};

    private final boolean[] switches = new boolean[SWITCHES.length];
    private final int[] textures = new int[UNITS];
    private final int[] samplers = new int[UNITS];
    private final int[] viewport = new int[4];
    private final int[] colorMask = new int[4];
    private final float[] clearColor = new float[4];
    private final float[] clearDepth = new float[1];
    private boolean depthMask;
    private boolean hasSamplers;
    private int depthFunc;
    private int blendSrcRgb;
    private int blendDstRgb;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private int blendEquationRgb;
    private int blendEquationAlpha;
    private int program;
    private int vertexArray;
    private int arrayBuffer;
    private int drawFramebuffer;
    private int readFramebuffer;
    private int activeTexture;

    /** Saves the current state and switches off what the cloud passes never want. */
    void save() {
        for (int i = 0; i < SWITCHES.length; i++) {
            switches[i] = GL11.glIsEnabled(SWITCHES[i]);
        }
        hasSamplers = GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_sampler_objects;
        activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        for (int unit = 0; unit < UNITS; unit++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            textures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            if (hasSamplers) {
                // A sampler left on the unit would override the filtering of the cloud textures.
                samplers[unit] = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
                GL33.glBindSampler(unit, 0);
            }
        }
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMask);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        GL11.glGetFloatv(GL11.GL_DEPTH_CLEAR_VALUE, clearDepth);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        blendEquationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        blendEquationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glDisable(GL11.GL_COLOR_LOGIC_OP);
    }

    void restore() {
        for (int i = 0; i < SWITCHES.length; i++) {
            if (switches[i]) {
                GL11.glEnable(SWITCHES[i]);
            } else {
                GL11.glDisable(SWITCHES[i]);
            }
        }
        for (int unit = 0; unit < UNITS; unit++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[unit]);
            if (hasSamplers) {
                GL33.glBindSampler(unit, samplers[unit]);
            }
        }
        GL13.glActiveTexture(activeTexture);
        GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        GL11.glColorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
        GL11.glClearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        GL11.glClearDepth(clearDepth[0]);
        GL11.glDepthMask(depthMask);
        GL11.glDepthFunc(depthFunc);
        GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        GL20.glBlendEquationSeparate(blendEquationRgb, blendEquationAlpha);
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vertexArray);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
    }
}
