package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Memory-capped Kawase backdrop blur. Two downsampled RGBA8 targets are reused
 * until framebuffer dimensions change. No texture/FBO allocations occur per frame.
 */
public final class KawaseBlur {
    private static final float[] QUAD = {-1F, -1F, 1F, -1F, -1F, 1F, 1F, 1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static int program, vao, vbo, textureUniform, texelUniform, offsetUniform;
    private static boolean attempted, available;

    private KawaseBlur() { }

    public static void renderBackdrop(float intensity) {
        RenderSystem.assertOnRenderThread();
        intensity = Math.max(0.0F, Math.min(1.0F, intensity));
        if (intensity <= 0.01F) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || PanicModule.isPanicking() || client.getFramebuffer() == null) return;
        Framebuffer main = client.getFramebuffer();
        int width = main.textureWidth;
        int height = main.textureHeight;
        if (width <= 0 || height <= 0 || main.getColorAttachment() == 0) return;
        if (!ensureProgram() || !FrameBufferPool.ensure(width, height)) return;

        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDepthMask(false);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, FrameBufferPool.framebuffer(0));
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, FrameBufferPool.width(), FrameBufferPool.height(),
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

            int source = 0;
            for (int pass = 0; pass < 3; pass++) {
                int target = 1 - source;
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, FrameBufferPool.framebuffer(target));
                GL11.glViewport(0, 0, FrameBufferPool.width(), FrameBufferPool.height());
                FullscreenPass.draw(program, vao, vbo, FrameBufferPool.texture(source),
                        textureUniform, texelUniform, offsetUniform,
                        1.0F / FrameBufferPool.width(), 1.0F / FrameBufferPool.height(),
                        (0.75F + pass * 0.5F) * intensity);
                source = target;
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, FrameBufferPool.framebuffer(source));
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.fbo);
            GL30.glBlitFramebuffer(0, 0, FrameBufferPool.width(), FrameBufferPool.height(), 0, 0, width, height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        } catch (RuntimeException | LinkageError error) {
            available = false;
            NecrozDLCClient.LOGGER.warn("Kawase blur failed; retaining unblurred backdrop", error);
        }
    }

    private static boolean ensureProgram() {
        if (available) return true;
        if (attempted) return false;
        attempted = true;
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try {
            int vs = compile(GL20.GL_VERTEX_SHADER, readShader("kawase.vsh"));
            int fs = compile(GL20.GL_FRAGMENT_SHADER, readShader("kawase.fsh"));
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vs);
            GL20.glAttachShader(program, fs);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            }
            textureUniform = requiredUniform("InputTexture");
            texelUniform = requiredUniform("TexelSize");
            offsetUniform = requiredUniform("Offset");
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
            shutdown();
            attempted = true;
            NecrozDLCClient.LOGGER.warn("Unable to initialize Kawase shader", error);
            return false;
        } finally {
            GL30.glBindVertexArray(previousVao);
            org.lwjgl.opengl.GL15.glBindBuffer(org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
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

    private static int requiredUniform(String name) {
        int location = GL20.glGetUniformLocation(program, name);
        if (location < 0) throw new IllegalStateException("Missing blur uniform " + name);
        return location;
    }

    private static String readShader(String name) throws IOException {
        Identifier id = Identifier.of(NecrozDLCClient.MOD_ID, "shaders/" + name);
        try (var input = MinecraftClient.getInstance().getResourceManager().getResource(id)
                .orElseThrow(() -> new IOException("Missing shader " + id)).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void deleteTargets() {
        FrameBufferPool.shutdown();
    }

    private static void setEnabled(int capability, boolean enabled) {
        if (enabled) GL11.glEnable(capability); else GL11.glDisable(capability);
    }

    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        deleteTargets();
        if (vbo != 0) GL15.glDeleteBuffers(vbo);
        if (vao != 0) GL30.glDeleteVertexArrays(vao);
        if (program != 0) GL20.glDeleteProgram(program);
        vbo = vao = program = 0;
        available = false;
        attempted = false;
    }

    private static final class GL12Compat {
        static final int CLAMP_TO_EDGE = 0x812F;
    }
}
