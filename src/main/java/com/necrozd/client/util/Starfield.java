package com.necrozd.client.util;

import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * Soft, allocation-free starfield used by the title screen.
 *
 * <p>Motes live in normalized coordinates, so a resize never moves them
 * relative to the window. Each star is drawn as two low-alpha glow layers
 * plus a tiny core, which keeps the background calm instead of the hard
 * white squares of {@link Snowfall}.</p>
 */
public final class Starfield {

    private static final int COUNT = 72;

    private final float[] x = new float[COUNT];
    private final float[] y = new float[COUNT];
    private final float[] speed = new float[COUNT];
    private final float[] drift = new float[COUNT];
    private final float[] phase = new float[COUNT];
    private final float[] size = new float[COUNT];
    private final float[] alpha = new float[COUNT];
    private final int[] tinted = new int[COUNT];

    private float time;

    public Starfield() {
        Random random = new Random(20270101L);
        for (int i = 0; i < COUNT; i++) {
            this.x[i] = random.nextFloat();
            this.y[i] = random.nextFloat();
            this.speed[i] = 0.0015F + random.nextFloat() * 0.006F;
            this.drift[i] = (random.nextFloat() - 0.5F) * 0.0015F;
            this.phase[i] = random.nextFloat() * 6.2831853F;
            this.size[i] = random.nextFloat() < 0.1F ? 1.5F : 0.9F;
            this.alpha[i] = 25.0F + random.nextFloat() * 55.0F;
            this.tinted[i] = random.nextFloat() < 0.22F ? 1 : 0;
        }
    }

    /**
     * Draws the field. {@code accent} is mixed into a minority of stars so the
     * particles inherit the current theme without becoming colourful noise.
     */
    public void render(DrawContext context, int width, int height, float delta, int accent) {
        this.time += delta;
        float twinkleTime = this.time % 1000.0F;

        for (int i = 0; i < COUNT; i++) {
            float nx = this.x[i] + this.drift[i] * delta;
            float ny = this.y[i] + this.speed[i] * delta;
            if (nx < 0.0F) nx += 1.0F;
            if (nx > 1.0F) nx -= 1.0F;
            if (ny > 1.0F) ny -= 1.0F;
            this.x[i] = nx;
            this.y[i] = ny;

            float twinkle = 0.72F + 0.28F * (float) Math.sin(twinkleTime * 1.7F + this.phase[i]);
            int a = Math.round(this.alpha[i] * twinkle);
            if (a < 12) continue;

            int px = Math.round(nx * width);
            int py = Math.round(ny * height);
            if (px < 0 || px >= width || py < 0 || py >= height) continue;

            int color = this.tinted[i] == 1 ? accent : 0xFFFFFF;
            int glow = (int) (a * 0.07F);
            int radius = Math.max(0, Math.round(this.size[i]) - 1);

            RenderUtil.circle(context, px, py, radius + 1, RenderUtil.withAlpha(color, glow));
            context.fill(px, py, px + 1, py + 1, RenderUtil.withAlpha(color, a));
        }
    }
}
