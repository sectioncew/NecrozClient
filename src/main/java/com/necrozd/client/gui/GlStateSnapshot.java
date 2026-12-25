package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Scoped snapshot for the GL state touched by Necroz's post-processing passes.
 * Capture/restore is render-thread-only and does not allocate after construction
 * of the reusable viewport array.
 */
public final class GlStateSnapshot implements AutoCloseable {
    private final int readFramebuffer;
    private final int drawFramebuffer;
    private final int program;
    private final int vao;
    private final int arrayBuffer;
    private final int activeTexture;
    private final int texture0;
    private final int viewportX;
    private final int viewportY;
    private final int viewportW;
    private final int viewportH;
    private final int blendSrcRgb;
    private final int blendDstRgb;
    private final int blendSrcAlpha;
    private final int blendDstAlpha;
    private final boolean blend;
    private final boolean depth;
    private final boolean cull;
    private final boolean scissor;
    private final boolean depthMask;
    private boolean closed;

    private GlStateSnapshot() {
        RenderSystem.assertOnRenderThread();
        readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        texture0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        GL13.glActiveTexture(activeTexture);
        viewportX = GL11.glGetInteger(GL11.GL_VIEWPORT);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        viewportY = viewport[1];
        viewportW = viewport[2];
        viewportH = viewport[3];
        blend = GL11.glIsEnabled(GL11.GL_BLEND);
        depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        blendSrcRgb = GL11.glGetInteger(0x80C9);
        blendDstRgb = GL11.glGetInteger(0x80C8);
        blendSrcAlpha = GL11.glGetInteger(0x80CB);
        blendDstAlpha = GL11.glGetInteger(0x80CA);
    }

    public static GlStateSnapshot capture() {
        return new GlStateSnapshot();
    }

    @Override
    public void close() {
        if (closed) return;
        RenderSystem.assertOnRenderThread();
        closed = true;
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL11.glViewport(viewportX, viewportY, viewportW, viewportH);
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture0);
        GL13.glActiveTexture(activeTexture);
        GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        GL11.glDepthMask(depthMask);
        setEnabled(GL11.GL_BLEND, blend);
        setEnabled(GL11.GL_DEPTH_TEST, depth);
        setEnabled(GL11.GL_CULL_FACE, cull);
        setEnabled(GL11.GL_SCISSOR_TEST, scissor);
    }

    private static void setEnabled(int capability, boolean enabled) {
        if (enabled) GL11.glEnable(capability); else GL11.glDisable(capability);
    }
}
