package com.necrozd.client.util;

import net.minecraft.util.Util;

import java.util.Arrays;

/**
 * Frame pacing sampler. Strings are rebuilt at most 4x per second, so HUD widgets
 * never format numbers on the render path. Also avoids the "0 FPS on first frames" bug.
 */
public final class PerfSampler {

    public static final PerfSampler INSTANCE = new PerfSampler();

    private static final int WINDOW = 120;
    private static final long STALL_NANOS = 250_000_000L;
    private static final long TEXT_INTERVAL_MS = 250L;

    private static final int GOOD = 0xFF4ADE80;
    private static final int WARN = 0xFFFACC15;
    private static final int BAD  = 0xFFF87171;

    private final long[] frames = new long[WINDOW];
    private final long[] scratch = new long[WINDOW];

    private int cursor;
    private int count;
    private long lastNano;
    private double emaFrameMs = 16.7D;
    private long lastTextUpdate;

    private int fps;
    private int lowFps;
    private int heapPercent;
    private String fpsText = "--";
    private String lowText = "--";
    private String msText = "--";
    private String heapText = "--";

    private PerfSampler() {}

    /** Call exactly once per frame, before HUD dispatch. */
    public void onFrame() {
        long now = Util.getMeasuringTimeNano();
        if (lastNano != 0L) {
            long delta = now - lastNano;
            if (delta > 0L && delta < STALL_NANOS) {
                com.necrozd.client.core.RenderBudget.recordFrame(delta);
                double ms = delta / 1_000_000.0D;
                emaFrameMs += (ms - emaFrameMs) * 0.08D;
                frames[cursor] = delta;
                cursor = (cursor + 1) % WINDOW;
                if (count < WINDOW) count++;
            } else {
                // Alt-tab / loading screen: drop the window instead of reporting a fake dip.
                count = 0;
                cursor = 0;
            }
        }
        lastNano = now;

        long nowMs = now / 1_000_000L;
        if (nowMs - lastTextUpdate >= TEXT_INTERVAL_MS) {
            lastTextUpdate = nowMs;
            recompute();
        }
    }

    private void recompute() {
        fps = (int) Math.round(1000.0D / Math.max(0.05D, emaFrameMs));
        if (fps < 0) fps = 0;
        fpsText = Integer.toString(fps);
        msText = String.format(java.util.Locale.ROOT, "%.1f ms", emaFrameMs);

        if (count > 0) {
            System.arraycopy(frames, 0, scratch, 0, count);
            Arrays.sort(scratch, 0, count);
            int index = count - 1 - Math.max(0, (int) Math.floor(count * 0.01D));
            double worstMs = scratch[Math.max(0, index)] / 1_000_000.0D;
            lowFps = (int) Math.round(1000.0D / Math.max(0.05D, worstMs));
            lowText = Integer.toString(lowFps);
        } else {
            lowFps = fps;
            lowText = fpsText;
        }

        Runtime runtime = Runtime.getRuntime();
        long used = runtime.totalMemory() - runtime.freeMemory();
        long max = runtime.maxMemory();
        heapPercent = max > 0L ? (int) ((used * 100L) / max) : 0;
        heapText = (used / 1048576L) + "/" + (max / 1048576L) + " MB";
    }

    public int fps() { return fps; }
    public int lowFps() { return lowFps; }
    public double frameMs() { return emaFrameMs; }
    public int heapPercent() { return heapPercent; }
    public String fpsText() { return fpsText; }
    public String lowText() { return lowText; }
    public String msText() { return msText; }
    public String heapText() { return heapText; }

    public int fpsColor() {
        if (fps >= 100) return GOOD;
        return fps >= 50 ? WARN : BAD;
    }

    public int heapColor() {
        if (heapPercent < 70) return GOOD;
        return heapPercent < 88 ? WARN : BAD;
    }
}