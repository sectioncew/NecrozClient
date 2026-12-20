package com.necrozd.client.gui;

import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

/** Procedural, grid-quantized red spider lily used by the resource loading screen. */
public final class PixelSpiderLilyRenderer {
    private static final int PIXEL = 4;
    private static final int BG = 0xFF090A0D;
    private static final int STEM = 0xFF183B2A;
    private static final int WINE = 0xFF4A0404;
    private static final int RED = 0xFFDC143C;
    private static final int TIP = 0xFFFF2A55;
    private static final int POLLEN = 0xFFFF7184;
    private long lastMs;
    private float elapsed;

    public void render(DrawContext ctx, int width, int height, float progress, float fade) {
        long now = Util.getMeasuringTimeMs();
        float dt = lastMs == 0L ? 0.016F : Math.clamp((now - lastMs) / 1000.0F, 0.0F, 0.05F);
        lastMs = now;
        elapsed += dt;
        float p = Easing.clamp01(progress);
        float reveal = Easing.easeOutCubic(p);
        ctx.fill(0, 0, width, height, BG);
        drawGrid(ctx, width, height);
        int cx = snap(width / 2);
        int baseY = snap((int) (height * 0.78F));
        int flowerY = snap((int) (height * 0.43F));
        drawStem(ctx, cx, baseY, flowerY, Easing.easeOutCubic(Math.min(1.0F, p * 1.65F)));
        float bloom = Easing.easeInOutSine(Easing.clamp01((p - 0.12F) / 0.58F));
        drawPetals(ctx, cx, flowerY, bloom);
        float stamen = Easing.easeOutCubic(Easing.clamp01((p - 0.62F) / 0.38F));
        drawStamens(ctx, cx, flowerY, stamen);
        drawPollen(ctx, cx, flowerY, stamen);
        drawProgress(ctx, width, height, p);
        int alpha = Math.round(255.0F * (1.0F - Easing.clamp01(fade)));
        if (alpha > 0) ctx.fill(0, 0, width, height, alpha << 24);
    }

    private static void drawGrid(DrawContext ctx, int w, int h) {
        int grid = 16;
        for (int x = 0; x < w; x += grid) ctx.fill(x, 0, x + 1, h, 0x12FFFFFF);
        for (int y = 0; y < h; y += grid) ctx.fill(0, y, w, y + 1, 0x12FFFFFF);
        for (int i = 0; i < 7; i++) {
            int a = 5 + i * 2;
            ctx.fill(0, i * h / 14, w, i * h / 14 + 1, a << 24);
            ctx.fill(0, h - i * h / 14 - 1, w, h - i * h / 14, a << 24);
        }
        ctx.fill(0, h / 2, w, h, 0x08000000);
    }

    private static void drawStem(DrawContext ctx, int cx, int baseY, int flowerY, float amount) {
        int end = baseY - Math.round((baseY - flowerY) * amount);
        for (int y = baseY; y >= end; y -= PIXEL) {
            float t = (baseY - y) / (float) Math.max(1, baseY - flowerY);
            int x = snap(cx + Math.round((float) Math.sin(t * 2.4F) * 9.0F));
            pixel(ctx, x, y, t > 0.55F ? 0xFF28513A : STEM);
            if (t > 0.25F && ((y / PIXEL) & 3) == 0) pixel(ctx, x - PIXEL, y, 0xFF10291F);
        }
        if (amount > 0.72F) {
            int leafY = baseY - (baseY - flowerY) / 3;
            for (int i = 0; i < 5; i++) {
                pixel(ctx, cx + i * PIXEL, leafY - i * PIXEL / 2, 0xFF204632);
                pixel(ctx, cx - i * PIXEL, leafY - i * PIXEL / 2, 0xFF173526);
            }
        }
    }

    private static void drawPetals(DrawContext ctx, int cx, int cy, float bloom) {
        if (bloom <= 0.01F) return;
        for (int i = 0; i < 6; i++) {
            double angle = -Math.PI / 2.0D + i * Math.PI / 3.0D;
            float length = 38.0F + 13.0F * bloom;
            float curl = (i % 2 == 0 ? 1.0F : -1.0F) * 0.78F;
            float x0 = cx, y0 = cy;
            float x1 = cx + (float) Math.cos(angle) * length * 0.35F;
            float y1 = cy + (float) Math.sin(angle) * length * 0.35F;
            float x2 = cx + (float) Math.cos(angle + curl) * length * 0.88F;
            float y2 = cy + (float) Math.sin(angle + curl) * length * 0.88F;
            float x3 = cx + (float) Math.cos(angle + curl * 1.8F) * length;
            float y3 = cy + (float) Math.sin(angle + curl * 1.8F) * length;
            drawCurve(ctx, x0, y0, x1, y1, x2, y2, x3, y3, bloom, i);
        }
        pixel(ctx, cx, cy, WINE);
        pixel(ctx, cx - PIXEL, cy, WINE);
        pixel(ctx, cx + PIXEL, cy, RED);
    }

    private static void drawCurve(DrawContext ctx, float x0, float y0, float x1, float y1,
                                  float x2, float y2, float x3, float y3, float bloom, int index) {
        int samples = 44;
        for (int i = 0; i <= samples; i++) {
            float t = i / (float) samples;
            if (t > bloom) continue;
            float u = 1.0F - t;
            float x = u*u*u*x0 + 3*u*u*t*x1 + 3*u*t*t*x2 + t*t*t*x3;
            float y = u*u*u*y0 + 3*u*u*t*y1 + 3*u*t*t*y2 + t*t*t*y3;
            int px = snap(Math.round(x));
            int py = snap(Math.round(y));
            int color = t < 0.22F ? WINE : t > 0.83F ? TIP : RED;
            pixel(ctx, px, py, color);
            if (t > 0.28F && t < 0.78F && (i % 3 == 0)) pixel(ctx, px, py + PIXEL, WINE);
            if (t > 0.72F && (i % 2 == 0)) pixel(ctx, px + PIXEL, py, TIP);
        }
    }

    private void drawStamens(DrawContext ctx, int cx, int cy, float amount) {
        if (amount <= 0.01F) return;
        for (int i = 0; i < 9; i++) {
            double angle = -Math.PI / 2.0D + i * Math.PI * 2.0D / 9.0D;
            float sway = (float) Math.sin(elapsed * 1.7F + i * 0.9F) * 0.12F;
            float a = (float) angle + sway;
            float length = (62.0F + (i % 3) * 8.0F) * amount;
            float x0 = cx, y0 = cy;
            float x1 = cx + (float) Math.cos(a - 0.25F) * length * 0.45F;
            float y1 = cy + (float) Math.sin(a - 0.25F) * length * 0.45F;
            float x2 = cx + (float) Math.cos(a + 0.32F) * length * 0.8F;
            float y2 = cy + (float) Math.sin(a + 0.32F) * length * 0.8F;
            float x3 = cx + (float) Math.cos(a + 0.16F) * length;
            float y3 = cy + (float) Math.sin(a + 0.16F) * length;
            for (int s = 0; s <= 28; s++) {
                float t = s / 28.0F;
                float u = 1.0F - t;
                int x = snap(Math.round(u*u*u*x0 + 3*u*u*t*x1 + 3*u*t*t*x2 + t*t*t*x3));
                int y = snap(Math.round(u*u*u*y0 + 3*u*u*t*y1 + 3*u*t*t*y2 + t*t*t*y3));
                pixel(ctx, x, y, t > 0.9F ? TIP : RED);
            }
            int tx = snap(Math.round(x3)), ty = snap(Math.round(y3));
            pixel(ctx, tx, ty, POLLEN);
            pixel(ctx, tx + PIXEL, ty, TIP);
        }
    }

    private void drawPollen(DrawContext ctx, int cx, int cy, float amount) {
        for (int i = 0; i < 18; i++) {
            float phase = elapsed * (0.65F + (i % 4) * 0.12F) + i * 1.73F;
            float drift = (elapsed * (i % 2 == 0 ? 9.0F : -7.0F) + i * 13.0F) % 48.0F;
            int x = snap(cx + Math.round((float) Math.sin(phase) * (22 + i * 3)));
            int y = snap(cy + Math.round((float) Math.cos(phase * 0.8F) * (12 + i * 2) + drift - 24.0F));
            if (amount > 0.15F + (i % 5) * 0.12F) pixel(ctx, x, y, i % 3 == 0 ? POLLEN : TIP);
        }
    }

    private static void drawProgress(DrawContext ctx, int width, int height, float progress) {
        int barW = Math.min(280, Math.max(100, width - 48));
        int x = (width - barW) / 2, y = height - 34;
        ctx.fill(x, y, x + barW, y + PIXEL, 0xFF24242B);
        int filled = Math.round(barW * progress);
        if (filled > 0) ctx.fill(x, y, x + filled, y + PIXEL, RED);
        ctx.fill(x, y + PIXEL + 5, x + barW, y + PIXEL + 6, 0xFF19191F);
    }

    private static int snap(int value) { return Math.floorDiv(value, PIXEL) * PIXEL; }
    private static void pixel(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y, x + PIXEL, y + PIXEL, color);
    }
}
