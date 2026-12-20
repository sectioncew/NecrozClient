package com.necrozd.client.util;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.RotationAxis;

public final class LiquidGlass {
    public static final int BG_TOP = 0xFF1A1030;
    public static final int BG_BOTTOM = 0xFF0E081C;
    public static final int BORDER = 0xFFB388FF;
    public static final int ACCENT = 0xFF9B6DFF;
    public static final int ACCENT_2 = 0xFFB388FF;
    public static final int TEXT = 0xFFF0E8FF;
    public static final int TEXT_DIM = 0xFFA090C0;
    public static final int TEXT_FAINT = 0xFF605080;
    public static final int OVERLAY = 0xFF080A10;

    private LiquidGlass() {}

    public static int withAlpha(int color, float alpha) {
        int base = (color >>> 24) & 0xFF;
        int a = Math.round(base * Easing.clamp01(alpha));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int accent(float t) {
        return Easing.mixColor(ACCENT, ACCENT_2, Easing.clamp01(t));
    }

    public static void panel(DrawContext ctx, int x, int y, int w, int h, int radius, float alpha) {
        if (w <= 2 || h <= 2 || alpha <= 0.01f) return;
        RenderUtil.shadow(ctx, x, y, w, h, radius, 5, withAlpha(0x000000, alpha * 0.45f));
        RenderUtil.roundedRectGradient(ctx, x, y, w, h, radius,
                withAlpha(BG_TOP, alpha), withAlpha(BG_BOTTOM, alpha));
        RenderUtil.roundedOutline(ctx, x, y, w, h, radius, 1, withAlpha(BORDER, alpha * 0.65f));
        if (h > 6 && w > 10) {
            RenderUtil.rect(ctx, x + radius + 1, y + 1, w - radius * 2 - 2, 1,
                    withAlpha(0xFFFFFF, alpha * 0.18f));
            RenderUtil.rectGradientH(ctx, x + radius + 1, y + h - 2, w - radius * 2 - 2, 1,
                    withAlpha(ACCENT, alpha * 0.55f), withAlpha(ACCENT_2, alpha * 0.22f));
        }
    }

    public static void drawLogo(DrawContext ctx, float cx, float cy, float size, float alpha) {
        var m = ctx.getMatrices();
        m.push();
        m.translate(cx, cy, 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(45f));
        int s = Math.max(4, Math.round(size));
        int half = s / 2;
        RenderUtil.roundedOutline(ctx, -half - 3, -half - 3, s + 6, s + 6, 10, 1, withAlpha(ACCENT_2, alpha * 0.22f));
        RenderUtil.roundedRectGradient(ctx, -half, -half, s, s, 9,
                withAlpha(ACCENT_2, alpha * 0.96f), withAlpha(ACCENT, alpha * 0.86f));
        int inner = Math.max(2, half - Math.max(3, Math.round(size * 0.17f)));
        RenderUtil.roundedRectGradient(ctx, -inner, -inner, inner * 2, inner * 2, 6,
                withAlpha(0x2A1648, alpha * 0.95f), withAlpha(0x120A22, alpha * 0.98f));
        if (half > 6) {
            RenderUtil.rect(ctx, -half + 6, -half + 1, s - 12, 1, withAlpha(0xFFFFFF, alpha * 0.55f));
            RenderUtil.rect(ctx, -half + 1, -half + 6, 1, s - 12, withAlpha(0xFFFFFF, alpha * 0.30f));
        }
        RenderUtil.roundedOutline(ctx, -inner, -inner, inner * 2, inner * 2, 6, 1, withAlpha(ACCENT_2, alpha * 0.45f));
        m.pop();
    }

    public static void drawSlantedBrand(DrawContext ctx, TextRenderer tr, String brand,
                                        float x, float y, int color, float alpha, float scale) {
        var m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-9f));
        m.scale(scale, scale, 1f);
        ctx.drawText(tr, brand, 0, 0, withAlpha(color, alpha), false);
        m.pop();
    }
}