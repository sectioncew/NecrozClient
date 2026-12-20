package com.necrozd.client.util;

/**
 * Stateful-интерполятор.
 *
 * ФИКС: раньше был конфликт — метод start() (запуск) и геттер start() (значение).
 * Геттеры переименованы: startValue() / endValue().
 */
public final class Animation {

    public interface Ease {
        float apply(float t);
    }

    private final float startValue;
    private final float endValue;
    private final long durationMs;
    private final Ease ease;

    private long startedAt = -1L;
    private long pausedAt = 0L;
    private boolean paused = false;
    private float lastValue;

    public Animation(float start, float end, long durationMs, Ease ease) {
        this.startValue = start;
        this.endValue = end;
        this.durationMs = Math.max(1L, durationMs);
        this.ease = ease != null ? ease : Easing::linear;
        this.lastValue = start;
    }

    public Animation(float start, float end, long durationMs) {
        this(start, end, durationMs, Easing::smoothStep);
    }

    public void start() {
        this.startedAt = now();
        this.lastValue = startValue;
        this.paused = false;
        this.pausedAt = 0L;
    }

    public void startFromProgress(float rawProgress) {
        float p = Easing.clamp01(rawProgress);
        this.startedAt = now() - Math.round(durationMs * p);
        this.paused = false;
        this.pausedAt = 0L;
    }

    public void stop() {
        this.startedAt = -1L;
        this.lastValue = startValue;
        this.paused = false;
        this.pausedAt = 0L;
    }

    public void resetTo(float value) {
        this.startedAt = -1L;
        this.lastValue = value;
        this.paused = false;
        this.pausedAt = 0L;
    }

    public void pause() {
        if (!paused && startedAt >= 0) { paused = true; pausedAt = now(); }
    }

    public void resume() {
        if (paused && startedAt >= 0) {
            startedAt += now() - pausedAt;
            paused = false;
            pausedAt = 0L;
        }
    }

    public boolean isDone()      { return startedAt >= 0 && progress() >= 1f; }
    public boolean isRunning()   { return startedAt >= 0 && !paused && progress() < 1f; }
    public boolean hasStarted()  { return startedAt >= 0; }

    public float progress() {
        if (startedAt < 0) return 0f;
        long t = paused ? pausedAt : now();
        return Easing.clamp01((float) (t - startedAt) / durationMs);
    }

    public float tick() {
        float p = ease.apply(progress());
        lastValue = startValue + (endValue - startValue) * p;
        return lastValue;
    }

    public float value()      { return lastValue; }
    public float startValue() { return startValue; }
    public float endValue()   { return endValue; }
    public long  durationMs() { return durationMs; }

    private static long now() { return System.nanoTime() / 1_000_000L; }
}