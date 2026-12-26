package com.necrozd.client.core;

/**
 * Allocation-free render/tick budget telemetry. All mutators are primitive-only
 * and safe to call from the client and render threads.
 */
public final class RenderBudget {
    public enum QualityTier { HIGH, MEDIUM, LOW }

    private static final int WINDOW = 120;
    private static final double FRAME_ALPHA = 0.08D;
    private static final double TICK_ALPHA = 0.12D;
    private static final double HIGH_ENTER_MS = 15.0D;
    private static final double MEDIUM_ENTER_MS = 20.0D;
    private static final double LOW_ENTER_MS = 28.0D;
    private static final double HIGH_EXIT_MS = 18.0D;
    private static final double MEDIUM_EXIT_MS = 24.0D;
    private static final double LOW_EXIT_MS = 24.0D;

    private static final double[] frameSamples = new double[WINDOW];
    private static int frameCursor;
    private static int frameCount;
    private static double frameEmaMs = 16.67D;
    private static double tickEmaMs;
    private static int framePasses;
    private static int completedFramePasses;
    private static int activeFramebuffers;
    private static int poolTargets;
    private static int poolWidth;
    private static int poolHeight;
    private static QualityTier tier = QualityTier.HIGH;

    private RenderBudget() { }

    public static void recordFrame(long elapsedNanos) {
        if (elapsedNanos <= 0L) return;
        double ms = elapsedNanos * 1.0E-6D;
        frameEmaMs += (ms - frameEmaMs) * FRAME_ALPHA;
        completedFramePasses = framePasses;
        framePasses = 0;
        frameSamples[frameCursor] = ms;
        frameCursor = (frameCursor + 1) % WINDOW;
        if (frameCount < WINDOW) frameCount++;
        updateTier();
        framePasses = 0;
    }

    public static void recordTick(long elapsedNanos) {
        if (elapsedNanos <= 0L) return;
        double ms = elapsedNanos * 1.0E-6D;
        if (tickEmaMs == 0.0D) tickEmaMs = ms;
        else tickEmaMs += (ms - tickEmaMs) * TICK_ALPHA;
    }

    public static void passExecuted() {
        if (framePasses < Integer.MAX_VALUE) framePasses++;
    }

    public static void poolState(int targets, int width, int height) {
        poolTargets = Math.max(0, targets);
        activeFramebuffers = poolTargets;
        poolWidth = Math.max(0, width);
        poolHeight = Math.max(0, height);
    }

    public static void reset() {
        for (int i = 0; i < WINDOW; i++) frameSamples[i] = 0.0D;
        frameCursor = frameCount = framePasses = completedFramePasses = activeFramebuffers = poolTargets = 0;
        frameEmaMs = 16.67D;
        tickEmaMs = 0.0D;
        poolWidth = poolHeight = 0;
        tier = QualityTier.HIGH;
    }

    private static void updateTier() {
        switch (tier) {
            case HIGH -> {
                if (frameEmaMs >= LOW_ENTER_MS) tier = QualityTier.LOW;
                else if (frameEmaMs >= MEDIUM_ENTER_MS) tier = QualityTier.MEDIUM;
            }
            case MEDIUM -> {
                if (frameEmaMs >= LOW_ENTER_MS) tier = QualityTier.LOW;
                else if (frameEmaMs <= HIGH_EXIT_MS) tier = QualityTier.HIGH;
            }
            case LOW -> {
                if (frameEmaMs <= HIGH_EXIT_MS) tier = QualityTier.HIGH;
                else if (frameEmaMs <= LOW_EXIT_MS) tier = QualityTier.MEDIUM;
            }
        }
    }

    public static double frameEmaMs() { return frameEmaMs; }
    public static double tickEmaMs() { return tickEmaMs; }
    public static int frameSamples() { return frameCount; }
    public static int passesLastFrame() { return completedFramePasses; }
    public static int activeFramebuffers() { return activeFramebuffers; }
    public static int poolTargets() { return poolTargets; }
    public static int poolWidth() { return poolWidth; }
    public static int poolHeight() { return poolHeight; }
    public static long estimatedFramebufferBytes() {
        return (long) poolWidth * poolHeight * 4L * poolTargets;
    }
    public static QualityTier tier() { return tier; }
}
