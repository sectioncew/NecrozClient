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
        int unit = Math.max(2, Math.round(size / 6.0F));
        int radius = Math.max(1, unit / 2);
        int outer = withAlpha(ACCENT, alpha * 0.96F);
        int highlight = withAlpha(ACCENT_2, alpha);
        for (int i = 0; i < 6; i++) {
            double angle = -Math.PI / 2.0D + i * Math.PI / 3.0D;
            int px = Math.round(cx + (float) Math.cos(angle) * unit * 1.65F);
            int py = Math.round(cy + (float) Math.sin(angle) * unit * 1.65F);
            RenderUtil.roundedRect(ctx, px - unit, py - radius, unit * 2, unit * 2, radius, outer);
            if ((i & 1) == 0) {
                ctx.fill(px, py - radius, px + unit, py, highlight);
            }
        }
        RenderUtil.roundedRect(ctx, Math.round(cx - unit / 2.0F), Math.round(cy - unit / 2.0F),
                unit, unit, 1, withAlpha(0xFF4A0404, alpha));
        ctx.fill(Math.round(cx), Math.round(cy - unit), Math.round(cx + unit),
                Math.round(cy), highlight);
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