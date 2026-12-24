package com.necrozd.client.util;

/** Cubic Bezier timing curve with x-axis inversion and no per-call allocation. */
public final class CubicBezier {
    public static final CubicBezier LINEAR = new CubicBezier(0.0F, 0.0F, 1.0F, 1.0F);
    public static final CubicBezier EASE_OUT = new CubicBezier(0.16F, 1.0F, 0.3F, 1.0F);
    public static final CubicBezier EASE_IN_OUT = new CubicBezier(0.42F, 0.0F, 0.58F, 1.0F);

    private final float x1, y1, x2, y2;

    public CubicBezier(float x1, float y1, float x2, float y2) {
        this.x1 = clamp(x1);
        this.y1 = y1;
        this.x2 = clamp(x2);
        this.y2 = y2;
    }

    public float transform(float progress) {
        float x = clamp(progress);
        if (x <= 0.0F || x >= 1.0F) return x;

        float t = x;
        for (int i = 0; i < 6; i++) {
            float error = sample(t, x1, x2) - x;
            float slope = derivative(t, x1, x2);
            if (Math.abs(error) < 0.00001F || Math.abs(slope) < 0.00001F) break;
            t = clamp(t - error / slope);
        }

        float sampledX = sample(t, x1, x2);
        if (Math.abs(sampledX - x) > 0.0001F) {
            float low = 0.0F;
            float high = 1.0F;
            for (int i = 0; i < 12; i++) {
                t = (low + high) * 0.5F;
                if (sample(t, x1, x2) < x) low = t;
                else high = t;
            }
        }
        return sample(t, y1, y2);
    }

    private static float sample(float t, float a, float b) {
        float inverse = 1.0F - t;
        return 3.0F * inverse * inverse * t * a
                + 3.0F * inverse * t * t * b + t * t * t;
    }

    private static float derivative(float t, float a, float b) {
        float inverse = 1.0F - t;
        return 3.0F * inverse * inverse * a
                + 6.0F * inverse * t * (b - a)
                + 3.0F * t * t * (1.0F - b);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
