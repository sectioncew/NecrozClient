package com.necrozd.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.core.RenderBudget;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

/**
 * Render-thread framebuffer pool. The original two-target Kawase pool retains
 * its dimensions and downsample policy; named post-process targets have
 * independent dimensions and failure caches.
 */
public final class FrameBufferPool {
    public static final String SCENE_COPY = "scene_copy";
    public static final String DEPTH_COPY = "depth_copy";
    public static final String MASK_A = "mask_a";
    public static final String MASK_B = "mask_b";
    public static final String HISTORY_A = "history_a";
    public static final String HISTORY_B = "history_b";

    private static final int LEGACY_COUNT = 2;
    private static final int MAX_EDGE = 1024;
    private static final long MAX_PIXELS = 786432L;
    private static final int MAX_OWNERS = 8;
    private static final int[] FRAMEBUFFERS = new int[LEGACY_COUNT];
    private static final int[] TEXTURES = new int[LEGACY_COUNT];
    private static final String[] OWNERS = new String[MAX_OWNERS];
    private static int ownerCount;
    private static int width;
    private static int height;
    private static int failedWidth = -1;
    private static int failedHeight = -1;

    private static final TargetSet SCENE = new TargetSet(SCENE_COPY, false, false);
    private static final TargetSet DEPTH = new TargetSet(DEPTH_COPY, true, true);
    private static final TargetSet MASK0 = new TargetSet(MASK_A, false, false);
    private static final TargetSet MASK1 = new TargetSet(MASK_B, false, false);
    private static final TargetSet HISTORY0 = new TargetSet(HISTORY_A, false, false);
    private static final TargetSet HISTORY1 = new TargetSet(HISTORY_B, false, false);
    private static final TargetSet[] NAMED = {SCENE, DEPTH, MASK0, MASK1, HISTORY0, HISTORY1};

    private FrameBufferPool() { }

    /** Acquires a shared post-process lease. Repeated acquisition by one owner is idempotent. */
    public static boolean acquire(String owner) {
        RenderSystem.assertOnRenderThread();
        if (owner == null || owner.isEmpty()) return false;
        for (int i = 0; i < MAX_OWNERS; i++) {
            if (owner.equals(OWNERS[i])) return true;
        }
        for (int i = 0; i < MAX_OWNERS; i++) {
            if (OWNERS[i] == null) {
                OWNERS[i] = owner;
                ownerCount++;
                return true;
            }
        }
        return false;
    }

    /** Releases only this owner's lease; named targets survive while another owner remains. */
    public static void release(String owner) {
        RenderSystem.assertOnRenderThread();
        if (owner == null) return;
        for (int i = 0; i < MAX_OWNERS; i++) {
            if (owner.equals(OWNERS[i])) {
                OWNERS[i] = null;
                ownerCount--;
                break;
            }
        }
        if (ownerCount == 0) releaseNamedTargets();
        updateBudget();
    }

    /** Legacy API retained for KawaseBlur; it releases the Kawase lease, not every effect's targets. */
    public static void shutdown() {
        release("kawase");
        releaseLegacyTargets();
    }

    /** Panic/world teardown: force-releases every lease and every target set. */
    public static void releaseAll() {
        RenderSystem.assertOnRenderThread();
        for (int i = 0; i < MAX_OWNERS; i++) OWNERS[i] = null;
        ownerCount = 0;
        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            releaseLegacyTargets();
            releaseNamedTargets();
        }
        failedWidth = failedHeight = -1;
        updateBudget();
    }

    /** Existing two-target pool. Its scale and dimensions are intentionally unchanged. */
    public static boolean ensure(int sourceWidth, int sourceHeight) {
        RenderSystem.assertOnRenderThread();
        if (sourceWidth <= 0 || sourceHeight <= 0) return false;
        if (!acquire("kawase")) return false;
        int scale = Math.max(4, (int) Math.ceil(Math.max(sourceWidth, sourceHeight) / (double) MAX_EDGE));
        int targetW = Math.max(1, sourceWidth / scale);
        int targetH = Math.max(1, sourceHeight / scale);
        while ((long) targetW * targetH > MAX_PIXELS) {
            scale++;
            targetW = Math.max(1, sourceWidth / scale);
            targetH = Math.max(1, sourceHeight / scale);
        }
        if (targetW == width && targetH == height && FRAMEBUFFERS[0] != 0 && FRAMEBUFFERS[1] != 0) return true;
        if (targetW == failedWidth && targetH == failedHeight) return false;

        try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            releaseLegacyTargets();
            try {
                for (int i = 0; i < LEGACY_COUNT; i++) {
                    TEXTURES[i] = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, TEXTURES[i]);
                    configureTexture();
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, targetW, targetH, 0,
                            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
                    FRAMEBUFFERS[i] = GL30.glGenFramebuffers();
                    GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, FRAMEBUFFERS[i]);
                    GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                            GL11.GL_TEXTURE_2D, TEXTURES[i], 0);
                    if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE)
                        throw new IllegalStateException("Incomplete Kawase framebuffer " + i);
                }
                width = targetW;
                height = targetH;
                failedWidth = failedHeight = -1;
                updateBudget();
                return true;
            } catch (RuntimeException | LinkageError failure) {
                releaseLegacyTargets();
                failedWidth = targetW;
                failedHeight = targetH;
                return false;
            }
        }
    }

    /** Ensures one named set. All named sets are independently resized and failure-cached. */
    public static boolean ensure(String name, int sourceWidth, int sourceHeight) {
        RenderSystem.assertOnRenderThread();
        if (ownerCount == 0 || sourceWidth <= 0 || sourceHeight <= 0) return false;
        TargetSet set = find(name);
        return set != null && set.ensure(sourceWidth, sourceHeight);
    }

    public static int framebuffer(int index) {
        return index >= 0 && index < LEGACY_COUNT ? FRAMEBUFFERS[index] : 0;
    }
    public static int texture(int index) {
        return index >= 0 && index < LEGACY_COUNT ? TEXTURES[index] : 0;
    }
    public static int width() { return width; }
    public static int height() { return height; }

    public static int framebuffer(String name) {
        TargetSet set = find(name);
        return set == null ? 0 : set.framebuffer;
    }
    public static int texture(String name) {
        TargetSet set = find(name);
        return set == null ? 0 : set.texture;
    }
    public static int width(String name) {
        TargetSet set = find(name);
        return set == null ? 0 : set.width;
    }
    public static int height(String name) {
        TargetSet set = find(name);
        return set == null ? 0 : set.height;
    }

    public static void clearFailure() {
        RenderSystem.assertOnRenderThread();
        failedWidth = failedHeight = -1;
        for (int i = 0; i < NAMED.length; i++) NAMED[i].clearFailure();
    }

    /** Frees only the original Kawase pair. */
    public static void releaseLegacyTargets() {
        for (int i = 0; i < LEGACY_COUNT; i++) {
            if (FRAMEBUFFERS[i] != 0) GL30.glDeleteFramebuffers(FRAMEBUFFERS[i]);
            if (TEXTURES[i] != 0) GL11.glDeleteTextures(TEXTURES[i]);
            FRAMEBUFFERS[i] = 0;
            TEXTURES[i] = 0;
        }
        width = height = 0;
        updateBudget();
    }

    private static void releaseNamedTargets() {
        for (int i = 0; i < NAMED.length; i++) NAMED[i].release();
    }

    private static TargetSet find(String name) {
        if (SCENE_COPY.equals(name)) return SCENE;
        if (DEPTH_COPY.equals(name)) return DEPTH;
        if (MASK_A.equals(name)) return MASK0;
        if (MASK_B.equals(name)) return MASK1;
        if (HISTORY_A.equals(name)) return HISTORY0;
        if (HISTORY_B.equals(name)) return HISTORY1;
        return null;
    }

    private static void configureTexture() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12Compat.CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12Compat.CLAMP_TO_EDGE);
    }

    private static void updateBudget() {
        int targets = 0;
        int maxW = 0;
        int maxH = 0;
        long bytes = 0L;
        for (int i = 0; i < LEGACY_COUNT; i++) {
            if (FRAMEBUFFERS[i] != 0) {
                targets++;
                bytes += (long) width * height * 4L;
                if (width > maxW) maxW = width;
                if (height > maxH) maxH = height;
            }
        }
        for (int i = 0; i < NAMED.length; i++) {
            TargetSet set = NAMED[i];
            if (set.framebuffer != 0) {
                targets++;
                bytes += (long) set.width * set.height * (set.depth ? 4L : 4L);
                if (set.width > maxW) maxW = set.width;
                if (set.height > maxH) maxH = set.height;
            }
        }
        RenderBudget.poolState(targets, maxW, maxH, bytes);
    }

    private static final class TargetSet {
        private final String name;
        private final boolean depth;
        private final boolean fullSize;
        private int framebuffer;
        private int texture;
        private int width;
        private int height;
        private int failedWidth = -1;
        private int failedHeight = -1;

        private TargetSet(String name, boolean depth, boolean fullSize) {
            this.name = name;
            this.depth = depth;
            this.fullSize = fullSize;
        }

        private boolean ensure(int sourceWidth, int sourceHeight) {
            int targetW = fullSize ? sourceWidth : Math.max(1, (sourceWidth + 1) / 2);
            int targetH = fullSize ? sourceHeight : Math.max(1, (sourceHeight + 1) / 2);
            if (targetW == width && targetH == height && framebuffer != 0 && texture != 0) return true;
            if (targetW == failedWidth && targetH == failedHeight) return false;
            try (GlStateSnapshot ignored = GlStateSnapshot.capture()) {
                release();
                try {
                    texture = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                    configureTexture();
                    if (depth) {
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT24,
                                targetW, targetH, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, 0L);
                    } else {
                        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
                                targetW, targetH, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
                    }
                    framebuffer = GL30.glGenFramebuffers();
                    GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
                    GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,
                            depth ? GL30.GL_DEPTH_ATTACHMENT : GL30.GL_COLOR_ATTACHMENT0,
                            GL11.GL_TEXTURE_2D, texture, 0);
                    if (depth) {
                        GL11.glDrawBuffer(GL11.GL_NONE);
                        GL11.glReadBuffer(GL11.GL_NONE);
                    }
                    if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE)
                        throw new IllegalStateException("Incomplete framebuffer target " + name);
                    width = targetW;
                    height = targetH;
                    failedWidth = failedHeight = -1;
                    updateBudget();
                    return true;
                } catch (RuntimeException | LinkageError failure) {
                    release();
                    failedWidth = targetW;
                    failedHeight = targetH;
                    updateBudget();
                    return false;
                }
            }
        }

        private void clearFailure() { failedWidth = failedHeight = -1; }
        private void release() {
            if (framebuffer != 0) GL30.glDeleteFramebuffers(framebuffer);
            if (texture != 0) GL11.glDeleteTextures(texture);
            framebuffer = texture = width = height = 0;
        }
    }

    private static final class GL12Compat {
        private static final int CLAMP_TO_EDGE = 0x812F;
    }
}
