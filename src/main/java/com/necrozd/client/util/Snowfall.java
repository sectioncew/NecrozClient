package com.necrozd.client.util;

import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * Пул снежинок для фонового рендера.
 *
 * Фикс относительно старой версии:
 *   Старый код хранил x/y в пикселях после первого рендера и при ресайзе
 *   умножал на НОВЫЙ размер → снежинки улетали за экран на любом ресайзе,
 *   кроме первого. Теперь при ресайзе координаты МАСШТАБИРУЮТСЯ относительно
 *   старого размера окна — снежинки остаются на своих относительных местах.
 *
 * Дополнительно:
 *   - time по модулю 1000f — sin не теряет точность через час;
 *   - ни одной аллокации в рендере.
 */
public final class Snowfall {

    private static final int COUNT = 110;

    private final float[] x     = new float[COUNT];
    private final float[] y     = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final float[] drift = new float[COUNT];
    private final float[] phase = new float[COUNT];
    private final int[]   size  = new int[COUNT];
    private final int[]   alpha = new int[COUNT];

    private int lastWidth;
    private int lastHeight;
    private float time;
    private boolean initialized;

    public Snowfall() {
        Random random = new Random(20270101L);
        for (int i = 0; i < COUNT; i++) {
            // Нормализованные [0,1) — до первого рендера.
            x[i] = random.nextFloat();
            y[i] = random.nextFloat();
            speed[i] = 8.0F + random.nextFloat() * 26.0F;
            drift[i] = 5.0F + random.nextFloat() * 14.0F;
            phase[i] = random.nextFloat() * 6.2831853F;
            size[i]  = random.nextInt(3) == 0 ? 2 : 1;
            alpha[i] = 70 + random.nextInt(140);
        }
    }

    public void render(DrawContext context, int width, int height, float delta) {
        if (width <= 0 || height <= 0) return;

        // ---- ресайз: масштабируем от старого размера, не от нормализованного ----
        if (width != lastWidth || height != lastHeight) {
            if (!initialized) {
                // Первый рендер: из нормализованных [0,1) → в пиксели.
                for (int i = 0; i < COUNT; i++) {
                    x[i] *= width;
                    y[i] *= height;
                }
                initialized = true;
            } else if (lastWidth > 0 && lastHeight > 0) {
                // Последующие ресайзы: масштаб от предыдущего размера.
                float sx = (float) width / lastWidth;
                float sy = (float) height / lastHeight;
                for (int i = 0; i < COUNT; i++) {
                    x[i] *= sx;
                    y[i] *= sy;
                }
            }
            lastWidth = width;
            lastHeight = height;
        }

        // ---- время: не даём sin уйти в потерю точности ----
        time = (time + delta) % 1000.0F;

        // ---- update + draw ----
        for (int i = 0; i < COUNT; i++) {
            y[i] += speed[i] * delta;
            float sway = (float) Math.sin(time * 0.8F + phase[i]) * drift[i] * delta;
            x[i] += sway;

            if (y[i] > height + 2f) y[i] = -2f;
            if (x[i] < -2f)         x[i] = width + 1f;
            else if (x[i] > width + 2f) x[i] = -1f;

            int px = Math.round(x[i]);
            int py = Math.round(y[i]);
            int color = (alpha[i] << 24) | 0xFFFFFF;
            context.fill(px, py, px + size[i], py + size[i], color);
        }
    }
}