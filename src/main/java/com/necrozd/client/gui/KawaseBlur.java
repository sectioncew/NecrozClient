package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderSystem;
import net.minecraft.client.gl.Framebuffer;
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

/**
 * Memory-capped Kawase backdrop blur. Two downsampled RGBA8 targets are reused
 * until framebuffer dimensions change. No texture/FBO allocations occur per frame.
 */
public final class KawaseBlur {
    private static final float[] QUAD = {-1F, -1F, 1F, -1F, -1F, 1F, 1F, 1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static final int MAX_TARGET_EDGE = 1024;
    private static final int MAX_TARGET_PIXELS = 786432;
    private static final int[] VIEWPORT = new int[4];
    private static int[] framebuffers = new int[2];
    private static int[] textures = new int[2];
    private static int targetWidth, targetHeight, sourceWidth, sourceHeight;
    private static int failedTargetWidth, failedTargetHeight;
    private static int program, vao, vbo, textureUniform, texelUniform, offsetUniform;
    private static boolean attempted, available, targetsFailed;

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
        if (!ensureProgram() || !ensureTargets(width, height)) return;

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArray = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int previousActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRgb = GL11.glGetInteger(0x80C9), dstRgb = GL11.glGetInteger(0x80C8);
        int srcAlpha = GL11.glGetInteger(0x80CB), dstAlpha = GL11.glGetInteger(0x80CA);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT);
        try {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDepthMask(false);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffers[0]);
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, targetWidth, targetHeight,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

            GL20.glUseProgram(program);
            GL20.glUniform1i(textureUniform, 0);
            GL20.glUniform2f(texelUniform, 1.0F / targetWidth, 1.0F / targetHeight);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            int source = 0;
            for (int pass = 0; pass < 3; pass++) {
                int target = 1 - source;
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffers[target]);
                GL11.glViewport(0, 0, targetWidth, targetHeight);
                GL20.glUniform1f(offsetUniform, (0.75F + pass * 0.5F) * intensity);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[source]);
                GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
                source = target;
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffers[source]);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.fbo);
            GL30.glBlitFramebuffer(0, 0, targetWidth, targetHeight, 0, 0, width, height,
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        } catch (RuntimeException | LinkageError error) {
            available = false;
            NecrozDLCClient.LOGGER.warn("Kawase blur failed; retaining unblurred backdrop", error);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
            GL11.glViewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]);
            GL20.glUseProgram(previousProgram);
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArray);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            GL13.glActiveTexture(previousActive);
            GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            GL11.glDepthMask(depthMask);
            setEnabled(GL11.GL_BLEND, blend);
            setEnabled(GL11.GL_DEPTH_TEST, depth);
            setEnabled(GL11.GL_CULL_FACE, cull);
            setEnabled(GL11.GL_SCISSOR_TEST, scissor);
        }
    }

    private static boolean ensureTargets(int width, int height) {
        int scale = Math.max(4, (int) Math.ceil(Math.max(width, height) / (double) MAX_TARGET_EDGE));
        int w = Math.max(1, width / scale);
        int h = Math.max(1, height / scale);
        while ((long) w * h > MAX_TARGET_PIXELS) {
            scale++;
            w = Math.max(1, width / scale);
            h = Math.max(1, height / scale);
        }
        if (w == targetWidth && h == targetHeight && framebuffers[0] != 0) return true;
        if (targetsFailed && w == failedTargetWidth && h == failedTargetHeight) return false;
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        deleteTargets();
        targetsFailed = false;
        failedTargetWidth = failedTargetHeight = 0;
        targetWidth = w;
        targetHeight = h;
        try {
            for (int i = 0; i < 2; i++) {
                textures[i] = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[i]);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12Compat.CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12Compat.CLAMP_TO_EDGE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0,
                        GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
                framebuffers[i] = GL30.glGenFramebuffers();
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffers[i]);
                GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                        GL11.GL_TEXTURE_2D, textures[i], 0);
                if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                    throw new IllegalStateException("Incomplete Kawase FBO " + i);
                }
            }
            sourceWidth = width;
            sourceHeight = height;
            return true;
        } catch (RuntimeException | LinkageError error) {
            deleteTargets();
            targetsFailed = true;
            failedTargetWidth = w;
            failedTargetHeight = h;
            NecrozDLCClient.LOGGER.warn("Unable to allocate low-resolution blur targets", error);
            return false;
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            GL13.glActiveTexture(previousActive);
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
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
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
        for (int i = 0; i < 2; i++) {
            if (framebuffers[i] != 0) GL30.glDeleteFramebuffers(framebuffers[i]);
            if (textures[i] != 0) GL11.glDeleteTextures(textures[i]);
            framebuffers[i] = 0;
            textures[i] = 0;
        }
        targetWidth = targetHeight = sourceWidth = sourceHeight = 0;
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
        targetsFailed = false;
        failedTargetWidth = failedTargetHeight = 0;
    }

    private static final class GL12Compat {
        static final int CLAMP_TO_EDGE = 0x812F;
    }
}
