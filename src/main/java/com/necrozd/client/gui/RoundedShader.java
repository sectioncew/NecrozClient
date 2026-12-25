package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.opengl.GL14;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Small SDF rounded-rectangle renderer. All GL objects are created lazily on the
 * render thread, uniforms are cached once, and CPU drawing remains the fallback.
 */
public final class RoundedShader {
    private static final float[] QUAD = {0F, 0F, 1F, 0F, 0F, 1F, 1F, 1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static int program;
    private static int vao;
    private static int vbo;
    private static int rectUniform, viewportUniform, sizeUniform, radiusUniform;
    private static int borderUniform, softnessUniform, topLeftUniform, topRightUniform;
    private static int bottomLeftUniform, bottomRightUniform, outlineUniform;
    private static int shadowUniform, shadowSoftnessUniform;
    private static boolean attempted;
    private static boolean available;

    private RoundedShader() { }

    public static boolean draw(DrawContext context, int x, int y, int width, int height,
                               int radius, int fill, int outline, int borderWidth) {
        RenderSystem.assertOnRenderThread();
        return draw(context, x, y, width, height, radius, fill, outline, borderWidth, 0, 0.0F);
    }

    public static boolean draw(DrawContext context, int x, int y, int width, int height,
                               int radius, int fill, int outline, int borderWidth,
                               int shadowColor, float shadowSoftness) {
        RenderSystem.assertOnRenderThread();
        float shadow = Math.max(0.0F, Math.min(24.0F, shadowSoftness));
        if (PanicModule.isPanicking() || width <= 0 || height <= 0 || !ensureInitialized()) return false;
        context.draw();
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRgb = GL11.glGetInteger(GL14Compat.BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14Compat.BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14Compat.BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14Compat.BLEND_DST_ALPHA);
        int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL20.glUseProgram(program);
            MinecraftClient client = MinecraftClient.getInstance();
            GL20.glUniform4f(rectUniform, x - shadow, y - shadow,
                    width + shadow * 2.0F, height + shadow * 2.0F);
            GL20.glUniform2f(viewportUniform, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
            GL20.glUniform2f(sizeUniform, width, height);
            GL20.glUniform1f(radiusUniform, Math.min(radius, Math.min(width, height) * 0.5F));
            GL20.glUniform1f(borderUniform, Math.max(0, borderWidth));
            GL20.glUniform1f(softnessUniform, 0.75F);
            setColor(topLeftUniform, fill);
            setColor(topRightUniform, fill);
            setColor(bottomLeftUniform, fill);
            setColor(bottomRightUniform, fill);
            setColor(outlineUniform, outline);
            setColor(shadowUniform, shadowColor);
            GL20.glUniform1f(shadowSoftnessUniform, shadow);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
            return true;
        } catch (RuntimeException | LinkageError error) {
            available = false;
            NecrozDLCClient.LOGGER.warn("SDF UI shader failed; CPU renderer will be used", error);
            return false;
        } finally {
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
            GL20.glUseProgram(previousProgram);
            GL13.glActiveTexture(activeTexture);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            GL11.glDepthMask(depthMask);
            setEnabled(GL11.GL_BLEND, blend);
            setEnabled(GL11.GL_DEPTH_TEST, depth);
            setEnabled(GL11.GL_CULL_FACE, cull);
        }
    }

    public static boolean drawGradient(DrawContext context, int x, int y, int width, int height,
                                       int radius, int top, int bottom) {
        return drawFourCorner(context, x, y, width, height, radius, top, top, bottom, bottom);
    }

    public static boolean drawFourCorner(DrawContext context, int x, int y, int width, int height,
                                         int radius, int topLeft, int topRight,
                                         int bottomLeft, int bottomRight) {
        RenderSystem.assertOnRenderThread();
        if (PanicModule.isPanicking() || width <= 0 || height <= 0 || !ensureInitialized()) return false;
        context.draw();
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int srcRgb = GL11.glGetInteger(GL14Compat.BLEND_SRC_RGB);
        int dstRgb = GL11.glGetInteger(GL14Compat.BLEND_DST_RGB);
        int srcAlpha = GL11.glGetInteger(GL14Compat.BLEND_SRC_ALPHA);
        int dstAlpha = GL11.glGetInteger(GL14Compat.BLEND_DST_ALPHA);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL20.glUseProgram(program);
            MinecraftClient client = MinecraftClient.getInstance();
            GL20.glUniform4f(rectUniform, x, y, width, height);
            GL20.glUniform2f(viewportUniform, client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
            GL20.glUniform2f(sizeUniform, width, height);
            GL20.glUniform1f(radiusUniform, Math.min(radius, Math.min(width, height) * 0.5F));
            GL20.glUniform1f(borderUniform, 0F);
            GL20.glUniform1f(softnessUniform, 0.75F);
            setColor(topLeftUniform, topLeft);
            setColor(topRightUniform, topRight);
            setColor(bottomLeftUniform, bottomLeft);
            setColor(bottomRightUniform, bottomRight);
            setColor(outlineUniform, 0);
            setColor(shadowUniform, 0);
            GL20.glUniform1f(shadowSoftnessUniform, 0F);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL11.glDrawArrays(GL11.GL_TRIANGLE_STRIP, 0, 4);
            return true;
        } catch (RuntimeException | LinkageError error) {
            available = false;
            NecrozDLCClient.LOGGER.warn("SDF gradient shader failed; CPU renderer will be used", error);
            return false;
        } finally {
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
            GL20.glUseProgram(previousProgram);
            GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            GL11.glDepthMask(depthMask);
            setEnabled(GL11.GL_BLEND, blend);
            setEnabled(GL11.GL_DEPTH_TEST, depth);
            setEnabled(GL11.GL_CULL_FACE, cull);
        }
    }

    public static boolean drawShadow(DrawContext context, int x, int y, int width, int height,
                                     int radius, int color, float softness) {
        return draw(context, x, y, width, height, radius, 0, 0, 0, color, softness);
    }

    private static boolean ensureInitialized() {
        if (available) return true;
        if (attempted) return false;
        attempted = true;
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try {
            String vertex = readShader("rounded.vsh");
            String fragment = readShader("rounded.fsh");
            int vs = compile(GL20.GL_VERTEX_SHADER, vertex);
            int fs = compile(GL20.GL_FRAGMENT_SHADER, fragment);
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vs);
            GL20.glAttachShader(program, fs);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            }
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            rectUniform = uniform("Rect");
            viewportUniform = uniform("Viewport");
            sizeUniform = uniform("Size");
            radiusUniform = uniform("Radius");
            borderUniform = uniform("BorderWidth");
            softnessUniform = uniform("Softness");
            topLeftUniform = uniform("TopLeft");
            topRightUniform = uniform("TopRight");
            bottomLeftUniform = uniform("BottomLeft");
            bottomRightUniform = uniform("BottomRight");
            outlineUniform = uniform("Outline");
            shadowUniform = uniform("Shadow");
            shadowSoftnessUniform = uniform("ShadowSoftness");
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
            NecrozDLCClient.LOGGER.warn("Unable to initialize SDF UI shader; using CPU primitives", error);
            return false;
        } finally {
            GL30.glBindVertexArray(previousVao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
        }
    }

    private static String readShader(String name) throws IOException {
        var id = Identifier.of(NecrozDLCClient.MOD_ID, "shaders/" + name);
        try (var stream = MinecraftClient.getInstance().getResourceManager().getResource(id)
                .orElseThrow(() -> new IOException("Missing shader " + id)).getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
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
        if (location < 0) throw new IllegalStateException("Missing shader uniform " + name);
        return location;
    }

    private static void setColor(int location, int argb) {
        GL20.glUniform4f(location, ((argb >>> 16) & 255) / 255.0F,
                ((argb >>> 8) & 255) / 255.0F, (argb & 255) / 255.0F,
                ((argb >>> 24) & 255) / 255.0F);
    }

    private static void setEnabled(int capability, boolean enabled) {
        if (enabled) GL11.glEnable(capability); else GL11.glDisable(capability);
    }

    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        if (vbo != 0) GL15.glDeleteBuffers(vbo);
        if (vao != 0) GL30.glDeleteVertexArrays(vao);
        if (program != 0) GL20.glDeleteProgram(program);
        vbo = vao = program = 0;
        available = false;
        attempted = false;
    }

    private static final class GL14Compat {
        static final int BLEND_SRC_RGB = 0x80C9;
        static final int BLEND_DST_RGB = 0x80C8;
        static final int BLEND_SRC_ALPHA = 0x80CB;
        static final int BLEND_DST_ALPHA = 0x80CA;
    }

}
