package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/** Fullscreen triangle-strip pass shared by blur and bloom shader stages. */
public final class FullscreenPass {
    private FullscreenPass() { }

    public static void draw(int program, int vao, int vbo, int texture,
                            int samplerLocation, int texelLocation, int offsetLocation,
                            float texelX, float texelY, float offset) {
        RenderSystem.assertOnRenderThread();
        if (program == 0 || vao == 0 || texture == 0) return;
        com.necrozd.client.core.RenderBudget.passExecuted();
        GL20.glUseProgram(program);
        if (samplerLocation >= 0) GL20.glUniform1i(samplerLocation, 0);
        if (texelLocation >= 0) GL20.glUniform2f(texelLocation, texelX, texelY);
        if (offsetLocation >= 0) GL20.glUniform1f(offsetLocation, offset);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL30.glBindVertexArray(vao);
        if (vbo != 0) GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
    }
}
