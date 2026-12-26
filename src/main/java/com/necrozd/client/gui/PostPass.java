package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.RenderBudget;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import java.nio.FloatBuffer;

/** Reusable raw-GL fullscreen pass for multi-texture post effects. */
public final class PostPass implements AutoCloseable {
    private static final int MAX_UNIFORMS = 32, MAX_SAMPLERS = 8;
    private static final float[] QUAD = {-1F,-1F, 1F,-1F, -1F,1F, 1F,1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static final FloatBuffer MATRIX_BUFFER = BufferUtils.createFloatBuffer(16);
    private final String[] uniformNames = new String[MAX_UNIFORMS];
    private final int[] uniformLocations = new int[MAX_UNIFORMS];
    private int uniformCount, program, vao, vbo;
    private boolean initialized, broken, logged;
    private GlStateSnapshot activeSnapshot;

    public boolean initialize(String vertexSource, String fragmentSource, String[] uniforms) {
        RenderSystem.assertOnRenderThread();
        if (initialized) return !broken;
        if (broken || vertexSource == null || fragmentSource == null) return false;
        int vertex = 0, fragment = 0;
        GlStateSnapshot snapshot = GlStateSnapshot.capture();
        try {
            vertex = compile(GL20.GL_VERTEX_SHADER, vertexSource);
            fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            if (uniforms != null) {
                for (int i = 0; i < uniforms.length && uniformCount < MAX_UNIFORMS; i++) {
                    String name = uniforms[i];
                    int location = GL20.glGetUniformLocation(program, name);
                    if (location < 0) throw new IllegalStateException("Missing post uniform: " + name);
                    uniformNames[uniformCount] = name;
                    uniformLocations[uniformCount++] = location;
                }
            }
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            QUAD_BUFFER.clear();
            QUAD_BUFFER.put(QUAD).flip();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, QUAD_BUFFER, GL15.GL_STATIC_DRAW);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 2 * Float.BYTES, 0L);
            initialized = true;
            return true;
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            releaseObjects();
            logOnce("Post-process shader initialization failed; this pass is disabled", error);
            return false;
        } finally {
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
            snapshot.close();
        }
    }
    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            String info = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(info);
        }
        return shader;
    }
    public int uniform(String name) {
        for (int i = 0; i < uniformCount; i++) if (uniformNames[i].equals(name)) return uniformLocations[i];
        return -1;
    }
    /** Captures GL state before binding the program; pair with end() in finally. */
    public boolean begin() {
        RenderSystem.assertOnRenderThread();
        if (!initialized || broken || activeSnapshot != null) return false;
        activeSnapshot = GlStateSnapshot.capture();
        GL20.glUseProgram(program);
        return true;
    }
    public void end() {
        if (activeSnapshot == null) return;
        GlStateSnapshot snapshot = activeSnapshot;
        activeSnapshot = null;
        snapshot.close();
    }
    public void set1f(int location, float x) { if (location >= 0) GL20.glUniform1f(location, x); }
    public void set2f(int location, float x, float y) { if (location >= 0) GL20.glUniform2f(location, x, y); }
    public void set3f(int location, float x, float y, float z) {
        if (location >= 0) GL20.glUniform3f(location, x, y, z);
    }
    public void set4f(int location, float x, float y, float z, float w) {
        if (location >= 0) GL20.glUniform4f(location, x, y, z, w);
    }
    public void setMatrix4(int location, Matrix4f matrix) {
        if (location < 0 || matrix == null) return;
        MATRIX_BUFFER.clear();
        matrix.get(MATRIX_BUFFER);
        MATRIX_BUFFER.flip();
        GL20.glUniformMatrix4fv(location, false, MATRIX_BUFFER);
    }
    public void bindSampler(int unit, int location, int textureId) {
        if (unit < 0 || unit >= MAX_SAMPLERS || location < 0 || textureId == 0) return;
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
        GL20.glUniform1i(location, unit);
    }
    /** Draws the quad while a begin()/end() scope is active. */
    public boolean drawBound(int targetFramebuffer, int viewportWidth, int viewportHeight,
                             int[] textures, int[] samplerLocations, int samplerCount) {
        RenderSystem.assertOnRenderThread();
        if (activeSnapshot == null || !initialized || broken || vao == 0 || viewportWidth <= 0
                || viewportHeight <= 0 || textures == null || samplerLocations == null
                || samplerCount < 0 || samplerCount > MAX_SAMPLERS
                || samplerCount > textures.length || samplerCount > samplerLocations.length) return false;
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, targetFramebuffer);
        GL11.glViewport(0, 0, viewportWidth, viewportHeight);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDepthMask(false);
        for (int i = 0; i < samplerCount; i++) bindSampler(i, samplerLocations[i], textures[i]);
        GL30.glBindVertexArray(vao);
        GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
        RenderBudget.passExecuted();
        return true;
    }
    public boolean draw(int targetFramebuffer, int viewportWidth, int viewportHeight,
                        int[] textures, int[] samplerLocations, int samplerCount) {
        if (!begin()) return false;
        try {
            return drawBound(targetFramebuffer, viewportWidth, viewportHeight, textures, samplerLocations, samplerCount);
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            releaseObjects();
            logOnce("Post-process pass failed; this pass is disabled", error);
            return false;
        } finally { end(); }
    }
    private void logOnce(String message, Throwable error) {
        if (logged) return;
        logged = true;
        NecrozDLCClient.LOGGER.warn(message, error);
    }
    private void releaseObjects() {
        if (vbo != 0) GL15.glDeleteBuffers(vbo);
        if (vao != 0) GL30.glDeleteVertexArrays(vao);
        if (program != 0) GL20.glDeleteProgram(program);
        vbo = vao = program = 0;
        initialized = false;
    }
    @Override public void close() {
        RenderSystem.assertOnRenderThread();
        end();
        releaseObjects();
        uniformCount = 0;
    }
    public boolean isBroken() { return broken; }
}
