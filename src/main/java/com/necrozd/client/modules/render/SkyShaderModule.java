package com.necrozd.client.modules.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.RenderBudget;
import com.necrozd.client.gui.FullscreenPass;
import com.necrozd.client.gui.GlStateSnapshot;
import com.necrozd.client.modules.misc.PanicModule;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;

/** Five-mode procedural sky pass, isolated from Iris and restricted to HIGH quality. */
public final class SkyShaderModule extends Module {
    private static final String[] MODES = {"Аврора","Космос","Норд","Пасмурно","Плазма"};
    private static final float[] QUAD = {-1F,-1F, -1F,1F, 1F,-1F, 1F,1F};
    private static final FloatBuffer QUAD_BUFFER = BufferUtils.createFloatBuffer(8);
    private static final FloatBuffer MATRIX_BUFFER = BufferUtils.createFloatBuffer(16);
    private static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
    private static int program, vao, vbo;
    private static int invViewProjUniform = -1, cameraUniform = -1;
    private static int firstColorUniform = -1, secondColorUniform = -1;
    private static int timeIntensityUniform = -1, modeUniform = -1;
    private static boolean attempted, available, failed;
    private static volatile SkyShaderModule instance;

    private final ModeSetting mode = add(new ModeSetting("sky_mode","Sky Mode","Режим неба",
            "Procedural sky appearance.","Процедурный стиль неба.",0,MODES));
    private final NumberSetting intensity = add(NumberSetting.ofDouble("sky_intensity","Sky Intensity","Интенсивность неба",
            "Opacity of the procedural sky.","Непрозрачность процедурного неба.",0.82D,0.1D,1.0D,0.02D,"x"));

    public SkyShaderModule() {
        super("sky_shader","Sky Shader","Шейдер неба",
                "Procedural five-mode sky replacement.","Процедурная замена неба с пятью режимами.",
                ModuleCategory.RENDER,false);
        instance = this;
    }

    public static boolean render(Camera camera, float tickDelta) {
        RenderSystem.assertOnRenderThread();
        if (PanicModule.isPanicking() || FabricLoader.getInstance().isModLoaded("iris")
                || RenderBudget.tier() != RenderBudget.QualityTier.HIGH || camera == null) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null
                || client.getFramebuffer() == null || client.getFramebuffer().getColorAttachment() == 0) return false;
        SkyShaderModule sky = instance;
        if (sky == null || !sky.isEnabled() || failed) return false;
        if (!ensureInitialized()) return false;

        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            INV_VIEW_PROJ.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).invert();
            MATRIX_BUFFER.clear();
            INV_VIEW_PROJ.get(MATRIX_BUFFER);
            MATRIX_BUFFER.flip();
            GL20.glUseProgram(program);
            GL20.glUniformMatrix4fv(invViewProjUniform, false, MATRIX_BUFFER);
            GL20.glUniform3f(cameraUniform, (float)camera.getPos().x, (float)camera.getPos().y,
                    (float)camera.getPos().z);
            GL20.glUniform3f(firstColorUniform, AtmosphereModule.sunRed(),
                    AtmosphereModule.sunGreen(), AtmosphereModule.sunBlue());
            GL20.glUniform3f(secondColorUniform, AtmosphereModule.zenithRed(),
                    AtmosphereModule.zenithGreen(), AtmosphereModule.zenithBlue());
            float time = (client.world.getTime() % 24000L + tickDelta) / 20.0F;
            GL20.glUniform4f(timeIntensityUniform, time, (float)sky.intensity.get(),
                    (float)client.getWindow().getFramebufferWidth(),
                    (float)client.getWindow().getFramebufferHeight());
            GL20.glUniform1i(modeUniform, sky.mode.getIndex());

            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            FullscreenPass.draw(program, vao, vbo, client.getFramebuffer().getColorAttachment(),
                    -1, -1, -1, 0F, 0F, 0F);
            return true;
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            releaseObjects();
            NecrozDLCClient.LOGGER.warn("Sky shader disabled after render failure; vanilla sky remains active", error);
            SkyShaderModule current = instance;
            if (current != null && current.isEnabled()) current.setEnabled(false);
            return false;
        }
    }

    private static boolean ensureInitialized() {
        if (available) return true;
        if (attempted || failed) return false;
        attempted = true;
        int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        int vertex = 0, fragment = 0;
        try {
            vertex = compile(GL20.GL_VERTEX_SHADER, readShader("sky_post.vsh"));
            fragment = compile(GL20.GL_FRAGMENT_SHADER, readShader("sky_post.fsh"));
            program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glBindAttribLocation(program, 0, "Position");
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0)
                throw new IllegalStateException(GL20.glGetProgramInfoLog(program));
            invViewProjUniform = uniform("InvViewProj");
            cameraUniform = uniform("CameraPosition");
            firstColorUniform = uniform("FirstColor");
            secondColorUniform = uniform("SecondColor");
            timeIntensityUniform = uniform("TimeIntensity");
            modeUniform = uniform("Mode");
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
            failed = true;
            releaseObjects();
            NecrozDLCClient.LOGGER.warn("Sky shader compilation failed; module will be disabled", error);
            SkyShaderModule current = instance;
            if (current != null && current.isEnabled()) current.setEnabled(false);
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
        if (location < 0) throw new IllegalStateException("Missing sky shader uniform " + name);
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
        invViewProjUniform = cameraUniform = firstColorUniform = secondColorUniform = -1;
        timeIntensityUniform = modeUniform = -1;
        available = false;
    }

    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        releaseObjects();
        attempted = false;
    }

    @Override public void onEnable() { failed = false; attempted = false; }
    @Override public void onDisable() { shutdown(); }
    @Override public void onWorldChange() { shutdown(); failed = false; }
    @Override public void onShutdown() {
        shutdown();
        failed = false;
        if (instance == this) instance = null;
    }
}
