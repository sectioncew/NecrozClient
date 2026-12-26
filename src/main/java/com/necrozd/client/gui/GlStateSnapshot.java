package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Scoped snapshot for the GL state touched by Necroz's post-processing passes. */
public final class GlStateSnapshot implements AutoCloseable {
    private static final int[] VIEWPORT = new int[4];
    private static final GlStateSnapshot[] STACK = {
            new GlStateSnapshot(), new GlStateSnapshot(), new GlStateSnapshot(), new GlStateSnapshot()
    };
    private final int[] textureBindings = new int[8];
    private static int stackDepth;
    private int readFramebuffer, drawFramebuffer, program, vao, arrayBuffer, activeTexture;
    private int viewportX, viewportY, viewportW, viewportH;
    private int blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha, blendEquationRgb, blendEquationAlpha;
    private boolean blend, depth, cull, scissor, depthMask, closed;

    private GlStateSnapshot() { }
    public static GlStateSnapshot capture() {
        RenderSystem.assertOnRenderThread();
        if (stackDepth >= STACK.length) throw new IllegalStateException("Post-process GL state nesting limit exceeded");
        GlStateSnapshot snapshot = STACK[stackDepth++];
        snapshot.captureState();
        return snapshot;
    }
    private void captureState() {
        closed = false;
        readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        for (int i = 0; i < textureBindings.length; i++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
            textureBindings[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        GL13.glActiveTexture(activeTexture);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT);
        viewportX = VIEWPORT[0]; viewportY = VIEWPORT[1]; viewportW = VIEWPORT[2]; viewportH = VIEWPORT[3];
        blend = GL11.glIsEnabled(GL11.GL_BLEND);
        depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        blendSrcRgb = GL11.glGetInteger(0x80C9);
        blendDstRgb = GL11.glGetInteger(0x80C8);
        blendSrcAlpha = GL11.glGetInteger(0x80CB);
        blendDstAlpha = GL11.glGetInteger(0x80CA);
        blendEquationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        blendEquationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
    }
    @Override public void close() {
        if (closed) return;
        RenderSystem.assertOnRenderThread();
        if (stackDepth <= 0 || STACK[stackDepth - 1] != this)
            throw new IllegalStateException("GL state snapshots must close in reverse capture order");
        closed = true;
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL11.glViewport(viewportX, viewportY, viewportW, viewportH);
        GL20.glUseProgram(program);
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
        for (int i = 0; i < textureBindings.length; i++) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + i);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureBindings[i]);
        }
        GL13.glActiveTexture(activeTexture);
        GL14.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        GL20.glBlendEquationSeparate(blendEquationRgb, blendEquationAlpha);
        GL11.glDepthMask(depthMask);
        setEnabled(GL11.GL_BLEND, blend);
        setEnabled(GL11.GL_DEPTH_TEST, depth);
        setEnabled(GL11.GL_CULL_FACE, cull);
        setEnabled(GL11.GL_SCISSOR_TEST, scissor);
        stackDepth--;
    }
    private static void setEnabled(int capability, boolean enabled) {
        if (enabled) GL11.glEnable(capability); else GL11.glDisable(capability);
    }
}
