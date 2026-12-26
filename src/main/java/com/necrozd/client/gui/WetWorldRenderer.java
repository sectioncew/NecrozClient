package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.RenderBudget;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.modules.render.AtmosphereModule;
import com.necrozd.client.modules.render.WetWorldModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Half/quarter-resolution SSR with full-resolution depth copy and depth-aware resolve. */
public final class WetWorldRenderer {
    private static final float NEAR_PLANE = 0.05F;
    private static final String[] UNIFORMS = {
            "SceneTexture", "DepthTexture", "TexelSize", "NearPlane", "FarPlane",
            "RainStrength", "WetStrength", "MaxDistance", "Projection", "InvProjection"
    };
    private static final int[] TEXTURES = new int[2];
    private static final int[] SAMPLERS = new int[2];
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f INV_PROJECTION = new Matrix4f();
    private static final PostPass PASS = new PostPass();
    private static boolean attempted, available, lease, logged;
    private static int texelUniform = -1, nearUniform = -1, farUniform = -1, rainUniform = -1;
    private static int strengthUniform = -1, distanceUniform = -1, projectionUniform = -1, inverseProjectionUniform = -1;

    private WetWorldRenderer() { }

    public static void initialize() {
        RenderSystem.assertOnRenderThread();
        ensurePass();
    }

    public static void render(GameRenderer renderer) {
        RenderSystem.assertOnRenderThread();
        if (PanicModule.isPanicking() || !WetWorldModule.isActive()
                || RenderBudget.tier() == RenderBudget.QualityTier.LOW || AtmosphereModule.irisPresent()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null || renderer == null) return;
        Framebuffer main = client.getFramebuffer();
        if (main == null || main.fbo == 0 || main.getColorAttachment() == 0 || main.getDepthAttachment() == 0) return;
        int width = main.textureWidth, height = main.textureHeight;
        if (width <= 0 || height <= 0) return;
        if (!lease) lease = FrameBufferPool.acquire("wet_world");
        int sceneSourceWidth = RenderBudget.tier() == RenderBudget.QualityTier.MEDIUM
                ? Math.max(1, width / 2) : width;
        int sceneSourceHeight = RenderBudget.tier() == RenderBudget.QualityTier.MEDIUM
                ? Math.max(1, height / 2) : height;
        if (!lease || !FrameBufferPool.ensure(FrameBufferPool.SCENE_COPY, sceneSourceWidth, sceneSourceHeight)
                || !FrameBufferPool.ensure(FrameBufferPool.DEPTH_COPY, width, height) || !available) return;

        int sceneFbo = FrameBufferPool.framebuffer(FrameBufferPool.SCENE_COPY);
        int depthFbo = FrameBufferPool.framebuffer(FrameBufferPool.DEPTH_COPY);
        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneFbo);
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0,
                    FrameBufferPool.width(FrameBufferPool.SCENE_COPY),
                    FrameBufferPool.height(FrameBufferPool.SCENE_COPY), GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthFbo);
            GL30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height,
                    GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        } catch (RuntimeException | LinkageError error) {
            disable("WetWorld scene/depth copy failed", error);
            return;
        }

        float rain = client.world.getRainGradient(1.0F);
        if (rain <= 0.001F) return;
        float far = Math.max(64.0F, renderer.getFarPlaneDistance());
        PROJECTION.setPerspective((float) Math.toRadians(70.0D), width / (float) height, NEAR_PLANE, far);
        PROJECTION.invert(INV_PROJECTION);

        try {
            if (!PASS.begin()) return;
            try {
                PASS.set2f(texelUniform, 1.0F / FrameBufferPool.width(FrameBufferPool.SCENE_COPY),
                        1.0F / FrameBufferPool.height(FrameBufferPool.SCENE_COPY));
                PASS.set1f(nearUniform, NEAR_PLANE);
                PASS.set1f(farUniform, far);
                PASS.set1f(rainUniform, rain);
                PASS.set1f(strengthUniform, WetWorldModule.strength());
                PASS.set1f(distanceUniform, WetWorldModule.distance());
                PASS.setMatrix4(projectionUniform, PROJECTION);
                PASS.setMatrix4(inverseProjectionUniform, INV_PROJECTION);
                TEXTURES[0] = FrameBufferPool.texture(FrameBufferPool.SCENE_COPY);
                TEXTURES[1] = FrameBufferPool.texture(FrameBufferPool.DEPTH_COPY);
                if (!PASS.drawBound(main.fbo, width, height, TEXTURES, SAMPLERS, 2))
                    throw new IllegalStateException("WetWorld fullscreen draw rejected");
            } finally { PASS.end(); }
        } catch (RuntimeException | LinkageError error) {
            disable("WetWorld SSR pass failed", error);
        }
    }

    private static boolean ensurePass() {
        if (available) return true;
        if (attempted) return false;
        attempted = true;
        try {
            String vertex = readShader("wet_world.vsh");
            String fragment = readShader("wet_world.fsh");
            if (!PASS.initialize(vertex, fragment, UNIFORMS)) return false;
            SAMPLERS[0] = PASS.uniform("SceneTexture");
            SAMPLERS[1] = PASS.uniform("DepthTexture");
            texelUniform = PASS.uniform("TexelSize");
            nearUniform = PASS.uniform("NearPlane");
            farUniform = PASS.uniform("FarPlane");
            rainUniform = PASS.uniform("RainStrength");
            strengthUniform = PASS.uniform("WetStrength");
            distanceUniform = PASS.uniform("MaxDistance");
            projectionUniform = PASS.uniform("Projection");
            inverseProjectionUniform = PASS.uniform("InvProjection");
            available = true;
            return true;
        } catch (IOException | RuntimeException | LinkageError error) {
            disable("WetWorld shader initialization failed", error);
            return false;
        }
    }
    private static String readShader(String name) throws IOException {
        Identifier id = Identifier.of(NecrozDLCClient.MOD_ID, "shaders/" + name);
        try (var stream = MinecraftClient.getInstance().getResourceManager().getResource(id)
                .orElseThrow(() -> new IOException("Missing shader " + id)).getInputStream()) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
    private static void disable(String message, Throwable error) {
        if (!logged) {
            logged = true;
            NecrozDLCClient.LOGGER.warn(message, error);
        }
        available = false;
        attempted = true;
        PASS.close();
        releaseLease();
    }
    private static void releaseLease() {
        if (lease) FrameBufferPool.release("wet_world");
        lease = false;
    }
    public static void resetHistory() { releaseLease(); }
    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        PASS.close();
        attempted = available = logged = false;
        releaseLease();
    }
}
