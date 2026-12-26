package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.render.GameRenderer;

/** Single ordered entry point for world post-processing, after hands and before HUD. */
public final class PostProcessCoordinator {
    private PostProcessCoordinator() { }
    public static void afterWorld(GameRenderer renderer) {
        RenderSystem.assertOnRenderThread();
        if (PanicModule.isPanicking()) return;
        WetWorldRenderer.render(renderer);
        MotionBlurRenderer.render(renderer);
        com.necrozd.client.modules.render.EspRenderer.renderWorldBloom();
        // Glow composite is inserted before the existing bloom in S7.
    }
    public static void resetWorld() {
        RenderSystem.assertOnRenderThread();
        WetWorldRenderer.resetHistory();
        MotionBlurRenderer.resetHistory();
        FrameBufferPool.releaseAll();
    }
    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        WetWorldRenderer.shutdown();
        MotionBlurRenderer.shutdown();
        FrameBufferPool.releaseAll();
    }
}
