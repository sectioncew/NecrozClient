package com.necrozd.client.gui;

import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

/** Vector eye that tracks the cursor, blinks and dilates. No textures, no shaders. */
public final class EyeRenderer {

    private float lookX;
    private float lookY;
    private float openness = 1.0F;
    private long nextBlink;
    private long blinkStart;
    private boolean blinking;
    private float pulse;

    public EyeRenderer() {
        this.nextBlink = Util.getMeasuringTimeMs() + 2600L;
    }

    public void render(DrawContext context, int centerX, int centerY, int size,
                       double mouseX, double mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        if (!blinking && now >= nextBlink) {
            blinking = true;
            blinkStart = now;
        }
        if (blinking) {
            long age = now - blinkStart;
            if (age < 80L) {
                openness = 1.0F - age / 80.0F;
            } else if (age < 180L) {
                openness = (age - 80L) / 100.0F;
            } else {
                openness = 1.0F;
                blinking = false;
                nextBlink = now + 2800L + (long) (Math.random() * 3400L);
            }
        }
        openness = Math.max(0.05F, Math.min(1.0F, openness));
        pulse = RenderUtil.approach(pulse, blinking ? 0.0F : 1.0F, delta, 6.0F);

        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        double distance = Math.max(1.0D, Math.sqrt(dx * dx + dy * dy));
        double reach = Math.min(1.0D, distance / 180.0D);
        float targetX = (float) (dx / distance * reach);
        float targetY = (float) (dy / distance * reach);
        lookX = RenderUtil.approach(lookX, targetX, delta, 9.0F);
        lookY = RenderUtil.approach(lookY, targetY, delta, 9.0F);

        var theme = ThemeManager.current();
        int accent = theme != null ? theme.accentFrom : RenderUtil.ACCENT_FROM;
        int accent2 = theme != null ? theme.accentTo : RenderUtil.ACCENT_TO;

        int radiusX = Math.max(8, size / 2);
        int radiusY = Math.max(2, Math.round(size * 0.30F * openness));

        for (int ring = 5; ring >= 1; ring--) {
            int alpha = Math.round((7 + 10 * pulse) * (6 - ring) / 5.0F);
            ellipse(context, centerX, centerY, radiusX + ring * 5, radiusY + ring * 3,
                    RenderUtil.withAlpha(Easing.mixColor(accent, accent2, 0.35f), alpha));
        }

        ellipse(context, centerX, centerY, radiusX, radiusY, 0xFF15151D);
        ellipse(context, centerX, centerY, radiusX - 1, Math.max(1, radiusY - 1), 0xFFEDEEF6);
        ellipse(context, centerX, centerY + 1, radiusX - 2, Math.max(1, radiusY - 2), 0xFFD7D9E8);

        int irisRadius = Math.max(3, Math.round(size * 0.20F));
        int maxOffsetX = Math.max(0, radiusX - irisRadius - 4);
        int maxOffsetY = Math.max(0, radiusY - irisRadius - 2);
        int irisX = centerX + Math.round(lookX * maxOffsetX);
        int irisY = centerY + Math.round(lookY * maxOffsetY);
        int visibleIris = Math.min(irisRadius, Math.max(1, radiusY - 1));

        ellipse(context, irisX, irisY, visibleIris, visibleIris, Easing.mixColor(accent, 0xFF111118, 0.15f));
        ellipse(context, irisX, irisY, Math.max(1, visibleIris - 2), Math.max(1, visibleIris - 2), accent);
        ellipse(context, irisX, irisY, Math.max(1, visibleIris - 4), Math.max(1, visibleIris - 4), accent2);

        int pupil = Math.max(1, Math.round(visibleIris * (0.44F + 0.08F * (1.0F - pulse))));
        ellipse(context, irisX, irisY, pupil, pupil, 0xFF07070C);

        int highlight = Math.max(1, visibleIris / 3);
        ellipse(context, irisX - visibleIris / 3, irisY - visibleIris / 3, highlight, highlight,
                RenderUtil.withAlpha(0xFFFFFFFF, 205));
        ellipse(context, irisX + visibleIris / 4, irisY + visibleIris / 4, Math.max(1, highlight / 2), Math.max(1, highlight / 2),
                RenderUtil.withAlpha(0xFFFFFFFF, 120));

        context.fill(centerX - radiusX, centerY, centerX + radiusX, centerY + 1,
                RenderUtil.withAlpha(Easing.mixColor(accent, 0xFF000000, 0.2f), Math.round(140 * (1.0F - openness))));
    }

    private static void ellipse(DrawContext context, int centerX, int centerY,
                                int radiusX, int radiusY, int color) {
        if (radiusX <= 0 || radiusY <= 0 || (color >>> 24) == 0) {
            return;
        }
        int baseAlpha = (color >>> 24) & 0xFF;
        for (int row = -radiusY; row <= radiusY; row++) {
            double normalized = row / (double) (radiusY + 0.5D);
            double span = radiusX * Math.sqrt(Math.max(0.0D, 1.0D - normalized * normalized));
            int solid = (int) Math.floor(span);
            float coverage = (float) (span - solid);
            int y = centerY + row;
            if (solid > 0) {
                context.fill(centerX - solid, y, centerX + solid, y + 1, color);
            }
            int edgeAlpha = Math.round(baseAlpha * coverage);
            if (edgeAlpha > 0) {
                int edgeColor = (edgeAlpha << 24) | (color & 0xFFFFFF);
                context.fill(centerX - solid - 1, y, centerX - solid, y + 1, edgeColor);
                context.fill(centerX + solid, y, centerX + solid + 1, y + 1, edgeColor);
            }
        }
    }
}
