package com.necrozd.client.util;

/**
 * Набор easing-функций и хелперов интерполяции.
 *
 * Все ease-функции принимают t в [0, 1] и возвращают значение в [0, 1],
 * КРОМЕ easeOutBack/easeOutElastic — они намеренно «перелетают» за 1
 * (это нужно для pop-in и пружинных анимаций). Если перелёт не нужен —
 * используй easeOutCubic.
 *
 * Использование:
 *   float v = Easing.easeOutCubic(t);
 *   int c  = Easing.mixColor(Theme.accent(), Theme.textPrimary(), t);
 */
public final class Easing {

    private Easing() {}

    // ---------------- linear ----------------
    public static float linear(float t) { return clamp01(t); }

    // ---------------- sine ----------------
    public static float easeInSine(float t)  { t = clamp01(t); return 1f - (float) Math.cos(t * Math.PI / 2f); }
    public static float easeOutSine(float t) { t = clamp01(t); return (float) Math.sin(t * Math.PI / 2f); }
    public static float easeInOutSine(float t) {
        t = clamp01(t);
        return -((float) Math.cos(Math.PI * t) - 1f) / 2f;
    }

    // ---------------- quad ----------------
    public static float easeInQuad(float t)  { t = clamp01(t); return t * t; }
    public static float easeOutQuad(float t) { t = clamp01(t); return 1f - (1f - t) * (1f - t); }
    public static float easeInOutQuad(float t) {
        t = clamp01(t);
        return t < 0.5f
                ? 2f * t * t
                : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    }

    // ---------------- cubic ----------------
    public static float easeInCubic(float t)  { t = clamp01(t); return t * t * t; }
    public static float easeOutCubic(float t) { t = clamp01(t); return 1f - (float) Math.pow(1f - t, 3); }
    public static float easeInOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f
                ? 4f * t * t * t
                : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    // ---------------- quart ----------------
    public static float easeOutQuart(float t) { t = clamp01(t); return 1f - (float) Math.pow(1f - t, 4); }

    // ---------------- expo ----------------
    public static float easeOutExpo(float t) {
        t = clamp01(t);
        return t >= 1f ? 1f : 1f - (float) Math.pow(2, -10 * t);
    }

    // ---------------- back (перелёт) ----------------
    public static float easeOutBack(float t) {
        t = clamp01(t);
        final float c1 = 1.70158f;
        final float c3 = c1 + 1f;
        return 1f + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }

    // ---------------- elastic (перелёт) ----------------
    public static float easeOutElastic(float t) {
        t = clamp01(t);
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        final float c4 = (float) (2 * Math.PI) / 3f;
        return (float) Math.pow(2, -10 * t) * (float) Math.sin((t * 10 - 0.75f) * c4) + 1f;
    }

    // ---------------- bounce ----------------
    public static float easeOutBounce(float t) {
        t = clamp01(t);
        final float n1 = 7.5625f, d1 = 2.75f;
        if (t < 1f / d1) {
            return n1 * t * t;
        } else if (t < 2f / d1) {
            t -= 1.5f / d1;
            return n1 * t * t + 0.75f;
        } else if (t < 2.5f / d1) {
            t -= 2.25f / d1;
            return n1 * t * t + 0.9375f;
        } else {
            t -= 2.625f / d1;
            return n1 * t * t + 0.984375f;
        }
    }

    // ---------------- smoothstep ----------------
    /** Мягкий вход-выход, t*t*(3-2t). */
    public static float smoothStep(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    // ============================================================
    //                    Утилиты
    // ============================================================

    /** Линейная интерполяция float. */
    public static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp01(t);
    }

    /** Линейная интерполяция double. */
    public static double lerp(double a, double b, double t) {
        return a + (b - a) * clamp01(t);
    }

    /**
     * Плавный подход к цели за один тик (экспоненциальное сглаживание).
     * speed — доля оставшегося расстояния, проходимая за тик:
     *   1.0 = мгновенно, 0.1 = плавно, 0.01 = очень медленно.
     * Не зависит от длительности кадра — идеально для per-tick логики
     * (камера, ротации, плавное движение виджетов).
     */
    public static float smoothApproach(float current, float target, float speed) {
        return current + (target - current) * clamp01(speed);
    }

    /** То же для double. */
    public static double smoothApproach(double current, double target, double speed) {
        return current + (target - current) * clamp01(speed);
    }

    /**
     * Интерполяция двух ARGB-цветов. Возвращает ARGB.
     * Полезно для плавной смены цвета при hover'е или переходах темы.
     */
    public static int mixColor(int a, int b, float t) {
        t = clamp01(t);
        int aa = (a >>> 24) & 0xFF, ar = (a >>> 16) & 0xFF, ag = (a >>> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >>> 16) & 0xFF, bg = (b >>> 8) & 0xFF, bb = b & 0xFF;
        int ra = (int) (aa + (ba - aa) * t);
        int rr = (int) (ar + (br - ar) * t);
        int rg = (int) (ag + (bg - ag) * t);
        int rb = (int) (ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }

    /** Обрезка в [0, 1] для float. */
    public static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    /** Обрезка в [0, 1] для double. */
    public static double clamp01(double v) {
        return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
    }

    /** Обрезка в [min, max]. */
    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}