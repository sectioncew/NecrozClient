package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

/**
 * Two-target, bounded framebuffer pool for separable/downsampled post effects.
 * Targets are reused across frames and replaced atomically on resize.
 */
public final class FrameBufferPool {
    private static final int TARGET_COUNT = 2;
    private static final int MAX_EDGE = 1024;
    private static final long MAX_PIXELS = 786432L;
    private static final int[] FRAMEBUFFERS = new int[TARGET_COUNT];
    private static final int[] TEXTURES = new int[TARGET_COUNT];
    private static int width;
    private static int height;
    private static int failedWidth = -1;
    private static int failedHeight = -1;

    private FrameBufferPool() { }

    public static boolean ensure(int sourceWidth, int sourceHeight) {
        RenderSystem.assertOnRenderThread();
        if (sourceWidth <= 0 || sourceHeight <= 0) return false;
        int scale = Math.max(4, (int) Math.ceil(Math.max(sourceWidth, sourceHeight) / (double) MAX_EDGE));
        int targetW = Math.max(1, sourceWidth / scale);
        int targetH = Math.max(1, sourceHeight / scale);
        while ((long) targetW * targetH > MAX_PIXELS) {
            scale++;
            targetW = Math.max(1, sourceWidth / scale);
            targetH = Math.max(1, sourceHeight / scale);
        }
        if (targetW == width && targetH == height && FRAMEBUFFERS[0] != 0 && FRAMEBUFFERS[1] != 0) {
            return true;
        }
        if (targetW == failedWidth && targetH == failedHeight) return false;

        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            releaseTargets();
            try {
                for (int i = 0; i < TARGET_COUNT; i++) {
                    TEXTURES[i] = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, TEXTURES[i]);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 0x812F);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 0x812F);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, targetW, targetH, 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
                    FRAMEBUFFERS[i] = GL30.glGenFramebuffers();
                    GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, FRAMEBUFFERS[i]);
                    GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                            GL11.GL_TEXTURE_2D, TEXTURES[i], 0);
                    if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                        throw new IllegalStateException("Incomplete post-process framebuffer " + i);
                    }
                }
                width = targetW;
                height = targetH;
                com.necrozd.client.core.RenderBudget.poolState(TARGET_COUNT, width, height);
                failedWidth = failedHeight = -1;
                return true;
            } catch (RuntimeException | LinkageError failure) {
                releaseTargets();
                failedWidth = targetW;
                failedHeight = targetH;
                return false;
            }
        }
    }

    public static int framebuffer(int index) {
        return index >= 0 && index < TARGET_COUNT ? FRAMEBUFFERS[index] : 0;
    }

    public static int texture(int index) {
        return index >= 0 && index < TARGET_COUNT ? TEXTURES[index] : 0;
    }

    public static int width() { return width; }
    public static int height() { return height; }

    public static void clearFailure() {
        RenderSystem.assertOnRenderThread();
        failedWidth = failedHeight = -1;
    }

    public static void shutdown() {
        RenderSystem.assertOnRenderThread();
        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            releaseTargets();
        }
        failedWidth = failedHeight = -1;
    }

    private static void releaseTargets() {
        for (int i = 0; i < TARGET_COUNT; i++) {
            if (FRAMEBUFFERS[i] != 0) GL30.glDeleteFramebuffers(FRAMEBUFFERS[i]);
            if (TEXTURES[i] != 0) GL11.glDeleteTextures(TEXTURES[i]);
            FRAMEBUFFERS[i] = 0;
            TEXTURES[i] = 0;
        }
        width = height = 0;
        com.necrozd.client.core.RenderBudget.poolState(0, 0, 0);
    }
}
