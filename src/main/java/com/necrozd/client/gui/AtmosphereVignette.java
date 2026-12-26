package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.RenderBudget;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.modules.render.AtmosphereModule;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

/** High-tier, direct-to-main-target vignette. No intermediate framebuffer is required. */
public final class AtmosphereVignette {
    private static final float[] QUAD = {-1F,-1F, -1F,1F, 1F,-1F, 1F,1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static int program;
    private static int vao;
    private static int vbo;
    private static int screenUniform = -1;
    private static int strengthUniform = -1;
    private static boolean attempted;
    private static boolean available;

    private AtmosphereVignette() { }

    public static void render() {
        RenderSystem.assertOnRenderThread();
        if (PanicModule.isPanicking() || !AtmosphereModule.isActive()
                || RenderBudget.tier() != RenderBudget.QualityTier.HIGH) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null
                || client.getFramebuffer() == null || client.getFramebuffer().getColorAttachment() == 0
                || !ensureInitialized()) return;

        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL20.glUseProgram(program);
            GL20.glUniform2f(screenUniform, client.getWindow().getFramebufferWidth(),
                    client.getWindow().getFramebufferHeight());
            GL20.glUniform1f(strengthUniform, 0.30F * AtmosphereModule.intensity());
            FullscreenPass.draw(program, vao, vbo, client.getFramebuffer().getColorAttachment(),
                    -1, -1, -1, 0F, 0F, 0F);
        } catch (RuntimeException | LinkageError error) {
            available = false;
            if (program != 0) GL20.glDeleteProgram(program);
            if (vao != 0) GL30.glDeleteVertexArrays(vao);
            if (vbo != 0) GL15.glDeleteBuffers(vbo);
            program = vao = vbo = 0;
            screenUniform = strengthUniform = -1;
            NecrozDLCClient.LOGGER.warn("Atmosphere vignette disabled after render failure", error);
        }
    }

    private static boolean ensureInitialized() {
        if (available) return true;
        if (attempted) return false;
        attempted = true;
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int vertex = 0;
        int fragment = 0;
        try {
            vertex = compile(GL20.GL_VERTEX_SHADER, readShader("atmosphere_vignette.vsh"));
            fragment = compile(GL20.GL_FRAGMENT_SHADER, readShader("atmosphere_vignette.fsh"));
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            screenUniform = uniform("ScreenSize");
            strengthUniform = uniform("Strength");
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            QUAD_BUFFER.clear();
            QUAD_BUFFER.put(QUAD).flip();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, QUAD_BUFFER, GL15.GL_STATIC_DRAW);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 2 * Float.BYTES, 0L);
            available = true;
            return true;
        } catch (Exception | LinkageError error) {
            releaseObjects();
            NecrozDLCClient.LOGGER.warn("Atmosphere vignette shader unavailable; pass disabled", error);
            return false;
        } finally {
            if (vertex != 0) GL20.glDeleteShader(vertex);
            if (fragment != 0) GL20.glDeleteShader(fragment);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException(log);
        }
        return shader;
    }

    private static int uniform(String name) {
        int location = GL20.glGetUniformLocation(program, name);
        if (location < 0) throw new IllegalStateException("Missing vignette uniform " + name);
        return location;
    }

    private static String readShader(String name) throws IOException {
        Identifier id = Identifier.of(NecrozDLCClient.MOD_ID, "shaders/" + name);
        try (var stream = MinecraftClient.getInstance().getResourceManager().getResource(id)
                .orElseThrow(() -> new IOException("Missing shader " + id)).getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void releaseObjects() {
        if (vbo != 0) GL15.glDeleteBuffers(vbo);
        if (vao != 0) GL30.glDeleteVertexArrays(vao);
        if (program != 0) GL20.glDeleteProgram(program);
        vbo = vao = program = 0;
        screenUniform = strengthUniform = -1;
        available = false;
    }

    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        releaseObjects();
        attempted = false;
    }
}
