package com.necrozd.client.util;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Примитивы рисования GUI.
 * Не зависит от темы и от gui-пакета.
 * Для API старого RenderUtil (TEXT, accent, glass...) — см. com.necrozd.client.gui.RenderUtil.
 */
public final class RenderUtil {

    private RenderUtil() {}

    // ---------- Прямоугольники ----------
    public static void rect(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + h, color);
    }

    public static void rectGradientV(DrawContext ctx, int x, int y, int w, int h, int top, int bottom) {
        ctx.fillGradient(x, y, x + w, y + h, top, bottom);
    }

    public static void rectGradientH(DrawContext ctx, int x, int y, int w, int h, int left, int right) {
        int denom = Math.max(1, w - 1);
        for (int col = 0; col < w; col++) {
            ctx.fill(x + col, y, x + col + 1, y + h, Easing.mixColor(left, right, (float) col / denom));
        }
    }

    // ---------- Скругления ----------
    public static void roundedRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = clampRadius(r, w, h);
        if (r == 0) { rect(ctx, x, y, w, h, color); return; }
        rect(ctx, x + r, y, w - 2 * r, h, color);
        rect(ctx, x, y + r, w, h - 2 * r, color);
        for (int i = 0; i < r; i++) {
            int dy = r - i - 1;
            int dx = (int) Math.ceil(Math.sqrt((double) r * r - (double) dy * dy));
            int rowTop = y + i, rowBot = y + h - i - 1;
            ctx.fill(x + r - dx, rowTop, x + r, rowTop + 1, color);
            ctx.fill(x + w - r, rowTop, x + w - r + dx, rowTop + 1, color);
            ctx.fill(x + r - dx, rowBot, x + r, rowBot + 1, color);
            ctx.fill(x + w - r, rowBot, x + w - r + dx, rowBot + 1, color);
        }
    }

    public static void roundedRectGradient(DrawContext ctx, int x, int y, int w, int h, int r,
                                           int colorTop, int colorBottom) {
        r = clampRadius(r, w, h);
        if (r == 0) { rectGradientV(ctx, x, y, w, h, colorTop, colorBottom); return; }
        int denom = Math.max(1, h - 1);
        for (int row = 0; row < h; row++) {
            int c = Easing.mixColor(colorTop, colorBottom, (float) row / denom);
            int inset = 0;
            if (row < r) {
                int dy = r - row - 1;
                inset = r - (int) Math.ceil(Math.sqrt((double) r * r - (double) dy * dy));
            } else if (row >= h - r) {
                int dy = row - (h - r);
                inset = r - (int) Math.ceil(Math.sqrt((double) r * r - (double) dy * dy));
            }
            ctx.fill(x + inset, y + row, x + w - inset, y + row + 1, c);
        }
    }

    public static void roundedOutline(DrawContext ctx, int x, int y, int w, int h, int r,
                                      int thickness, int color) {
        r = clampRadius(r, w, h);
        if (thickness <= 0) return;
        if (r == 0) {
            rect(ctx, x, y, w, thickness, color);
            rect(ctx, x, y + h - thickness, w, thickness, color);
            rect(ctx, x, y, thickness, h, color);
            rect(ctx, x + w - thickness, y, thickness, h, color);
            return;
        }
        rect(ctx, x + r, y, w - 2 * r, thickness, color);
        rect(ctx, x + r, y + h - thickness, w - 2 * r, thickness, color);
        rect(ctx, x, y + r, thickness, h - 2 * r, color);
        rect(ctx, x + w - thickness, y + r, thickness, h - 2 * r, color);
        int outerR = r, innerR = Math.max(0, r - thickness);
        for (int i = 0; i < r; i++) {
            int dy = r - i - 1;
            int outerDx = (int) Math.ceil(Math.sqrt((double) outerR * outerR - (double) dy * dy));
            int innerDx = dy < innerR
                    ? (int) Math.ceil(Math.sqrt((double) innerR * innerR - (double) dy * dy))
                    : outerDx;
            int rowTop = y + i, rowBot = y + h - i - 1;
            ctx.fill(x + r - outerDx, rowTop, x + r - innerDx, rowTop + 1, color);
            ctx.fill(x + w - r + innerDx, rowTop, x + w - r + outerDx, rowTop + 1, color);
            ctx.fill(x + r - outerDx, rowBot, x + r - innerDx, rowBot + 1, color);
            ctx.fill(x + w - r + innerDx, rowBot, x + w - r + outerDx, rowBot + 1, color);
        }
    }

    private static int clampRadius(int r, int w, int h) {
        if (r < 0) return 0;
        return Math.min(r, Math.min(w, h) / 2);
    }

    // ---------- Круги / эллипсы ----------
    public static void circle(DrawContext ctx, int cx, int cy, int radius, int color) {
        if (radius <= 0) return;
        int r2 = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt(r2 - dy * dy);
            ctx.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    public static void circleOutline(DrawContext ctx, int cx, int cy, int radius, int thickness, int color) {
        if (radius <= 0 || thickness <= 0) return;
        int innerR = Math.max(0, radius - thickness);
        int outerR2 = radius * radius, innerR2 = innerR * innerR;
        for (int dy = -radius; dy <= radius; dy++) {
            int outerDx = (int) Math.sqrt(outerR2 - dy * dy);
            int innerDx = Math.abs(dy) <= innerR ? (int) Math.sqrt(innerR2 - dy * dy) : -1;
            if (innerDx < 0) {
                ctx.fill(cx - outerDx, cy + dy, cx + outerDx + 1, cy + dy + 1, color);
            } else {
                ctx.fill(cx - outerDx, cy + dy, cx - innerDx, cy + dy + 1, color);
                ctx.fill(cx + innerDx + 1, cy + dy, cx + outerDx + 1, cy + dy + 1, color);
            }
        }
    }

    public static void ellipse(DrawContext ctx, int cx, int cy, int rx, int ry, int color) {
        if (rx <= 0 || ry <= 0) return;
        double rx2 = (double) rx * rx, ry2 = (double) ry * ry;
        for (int dy = -ry; dy <= ry; dy++) {
            double t = 1.0 - ((double) dy * dy) / ry2;
            if (t < 0) continue;
            int dx = (int) Math.sqrt(rx2 * t);
            ctx.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    // ---------- Линии / треугольники ----------
    public static void hLine(DrawContext ctx, int x, int y, int w, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
    }
    public static void vLine(DrawContext ctx, int x, int y, int h, int color) {
        ctx.fill(x, y, x + 1, y + h, color);
    }

    public static void line(DrawContext ctx, float x1, float y1, float x2, float y2,
                            float thickness, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        int steps = Math.max(1, (int) Math.ceil(len));
        float stepX = dx / steps, stepY = dy / steps;
        int rad = Math.max(0, (int) (thickness / 2f));
        for (int i = 0; i <= steps; i++) {
            int px = (int) (x1 + stepX * i), py = (int) (y1 + stepY * i);
            if (rad == 0) ctx.fill(px, py, px + 1, py + 1, color);
            else ctx.fill(px - rad, py - rad, px + rad + 1, py + rad + 1, color);
        }
    }

    public static void triangle(DrawContext ctx, int x1, int y1, int x2, int y2, int x3, int y3, int color) {
        int minY = Math.min(y1, Math.min(y2, y3));
        int maxY = Math.max(y1, Math.max(y2, y3));
        float[] xs = new float[2];
        for (int y = minY; y <= maxY; y++) {
            int n = 0;
            n = edgeIntersect(xs, n, x1, y1, x2, y2, y);
            n = edgeIntersect(xs, n, x2, y2, x3, y3, y);
            n = edgeIntersect(xs, n, x3, y3, x1, y1, y);
            if (n < 2) continue;
            int left = (int) Math.floor(Math.min(xs[0], xs[1]));
            int right = (int) Math.ceil(Math.max(xs[0], xs[1]));
            ctx.fill(left, y, right, y + 1, color);
        }
    }

    private static int edgeIntersect(float[] out, int idx, int ax, int ay, int bx, int by, int y) {
        if (idx >= out.length) return idx;
        float yc = y + 0.5f;
        float minY = Math.min(ay, by), maxY = Math.max(ay, by);
        if (yc < minY || yc >= maxY) return idx;
        float t = (yc - ay) / (float) (by - ay);
        out[idx] = ax + t * (bx - ax);
        return idx + 1;
    }

    // ---------- Тени ----------
    public static void shadow(DrawContext ctx, int x, int y, int w, int h, int radius,
                              int softness, int color) {
        if (softness <= 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        for (int i = softness; i > 0; i--) {
            int alpha = (int) (baseAlpha * (1f - (float) i / softness) * 0.2f);
            if (alpha <= 0) continue;
            int c = (alpha << 24) | (color & 0x00FFFFFF);
            roundedRect(ctx, x - i, y - i, w + 2 * i, h + 2 * i, radius + i, c);
        }
    }

    // ---------- Утилиты ----------
    public static int withAlpha(int argb, int alpha) {
        return ((alpha & 0xFF) << 24) | (argb & 0x00FFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        return Easing.mixColor(a, b, t);
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static int textWidth(TextRenderer tr, String s) {
        return tr.getWidth(s);
    }

    // ---------- Текст ----------
    public static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        ctx.drawText(tr, s, x, y, color, false);
    }

    public static void textShadow(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        ctx.drawText(tr, s, x, y, color, true);
    }

    public static void textCenter(DrawContext ctx, TextRenderer tr, String s, int cx, int y, int color) {
        ctx.drawText(tr, s, cx - tr.getWidth(s) / 2, y, color, false);
    }

    public static void textCenterShadow(DrawContext ctx, TextRenderer tr, String s, int cx, int y, int color) {
        ctx.drawText(tr, s, cx - tr.getWidth(s) / 2, y, color, true);
    }

    public static void textRight(DrawContext ctx, TextRenderer tr, String s, int rightX, int y, int color) {
        ctx.drawText(tr, s, rightX - tr.getWidth(s), y, color, false);
    }

    public static void textVCenter(DrawContext ctx, TextRenderer tr, String s, int x, int cy, int color) {
        ctx.drawText(tr, s, x, cy - tr.fontHeight / 2, color, false);
    }

    public static void textCenterVCenter(DrawContext ctx, TextRenderer tr, String s, int cx, int cy, int color) {
        int w = tr.getWidth(s), h = tr.fontHeight;
        ctx.drawText(tr, s, cx - w / 2, cy - h / 2, color, false);
    }

    public static void textWithOutline(DrawContext ctx, TextRenderer tr, String s, int x, int y,
                                       int fill, int outline) {
        ctx.drawText(tr, s, x - 1, y, outline, false);
        ctx.drawText(tr, s, x + 1, y, outline, false);
        ctx.drawText(tr, s, x, y - 1, outline, false);
        ctx.drawText(tr, s, x, y + 1, outline, false);
        ctx.drawText(tr, s, x, y, fill, false);
    }
}