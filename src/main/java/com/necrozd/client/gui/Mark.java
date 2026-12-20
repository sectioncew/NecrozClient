package com.necrozd.client.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

/**
 * The client sign. Analytic per-pixel coverage with 2x2 supersampling (smooth diagonals),
 * plus a time-driven breathing glow and a slow specular sweep. No textures, no shaders.
 */
public final class Mark {

    private static final long SWEEP_PERIOD_MS = 3600L;

    private Mark() {
    }

    public static void draw(DrawContext context, int x, int y, int size,
                            int colorTop, int colorBottom, int alpha) {
        if (size < 4 || alpha <= 0) {
            return;
        }
        long now = Util.getMeasuringTimeMs();
        float breathe = 0.90F + 0.10F * (float) Math.sin(now / 700.0D);
        float sweep = ((now % SWEEP_PERIOD_MS) / (float) SWEEP_PERIOD_MS) * (size * 2.0F + 10.0F) - 5.0F;

        float s = size;
        float lax = 0.20F * s, lay = 0.16F * s, lbx = 0.20F * s, lby = 0.84F * s;
        float rax = 0.80F * s, ray = 0.16F * s, rbx = 0.80F * s, rby = 0.84F * s;
        float dax = 0.20F * s, day = 0.78F * s, dbx = 0.80F * s, dby = 0.22F * s;
        float barRadius = 0.13F * s;
        float diagRadius = 0.115F * s;

        for (int j = 0; j < size; j++) {
            float t = size <= 1 ? 0.0F : j / (float) (size - 1);
            int rowColor = Palette.mix(colorTop, colorBottom, t);
            for (int i = 0; i < size; i++) {
                float coverage = 0.0F;
                for (int sy = 0; sy < 2; sy++) {
                    for (int sx = 0; sx < 2; sx++) {
                        float px = i + 0.25F + sx * 0.5F;
                        float py = j + 0.25F + sy * 0.5F;
                        float c = capsule(px, py, lax, lay, lbx, lby, barRadius);
                        c = Math.max(c, capsule(px, py, rax, ray, rbx, rby, barRadius));
                        c = Math.max(c, capsule(px, py, dax, day, dbx, dby, diagRadius));
                        coverage += c * 0.25F;
                    }
                }
                if (coverage <= 0.01F) {
                    continue;
                }
                float shine = 0.0F;
                float distance = Math.abs((i + j) - sweep);
                if (distance < 2.5F) {
                    shine = (1.0F - distance / 2.5F) * 0.55F;
                }
                int color = shine > 0.01F ? Palette.mix(rowColor, 0xFFFFFFFF, shine) : rowColor;
                int pixelAlpha = Math.round(alpha * breathe * Math.min(1.0F, coverage));
                context.fill(x + i, y + j, x + i + 1, y + j + 1, Palette.alpha(color, pixelAlpha));
            }
        }
    }

    public static void drawGlow(DrawContext context, int x, int y, int size, int color) {
        long now = Util.getMeasuringTimeMs();
        float pulse = 0.5F + 0.5F * (float) Math.sin(now / 900.0D);
        for (int ring = 3; ring >= 1; ring--) {
            int pad = ring * 2;
            int alpha = Math.round((18 + 16 * pulse) / ring);
            context.fill(x - pad, y + size / 2 - 1, x - pad + 1, y + size / 2, Palette.alpha(color, alpha));
            context.fill(x + size + pad - 1, y + size / 2 - 1, x + size + pad, y + size / 2,
                    Palette.alpha(color, alpha));
            context.fill(x + size / 2 - 1, y - pad, x + size / 2, y - pad + 1, Palette.alpha(color, alpha));
            context.fill(x + size / 2 - 1, y + size + pad - 1, x + size / 2, y + size + pad,
                    Palette.alpha(color, alpha));
        }
    }

    private static float capsule(float px, float py, float ax, float ay, float bx, float by, float radius) {
        float abx = bx - ax;
        float aby = by - ay;
        float apx = px - ax;
        float apy = py - ay;
        float length2 = abx * abx + aby * aby;
        float t = length2 <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, (apx * abx + apy * aby) / length2));
        float dx = apx - abx * t;
        float dy = apy - aby * t;
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        return Math.max(0.0F, Math.min(1.0F, radius + 0.5F - distance));
    }
}