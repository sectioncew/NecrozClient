package com.necrozd.client.gui;

import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

/**
 * The client eye. Fully covers the Mojang reload splash with an opaque black scene.
 * Vector-only: the font is not guaranteed to be loaded during resource reload, so even
 * the percentage is drawn with seven-segment glyphs.
 */
public final class StartupEye {

    public static final StartupEye INSTANCE = new StartupEye();
    // Theme-linked colours: the splash always follows the active client theme.
    private static com.necrozd.client.gui.theme.Theme theme() {
        com.necrozd.client.gui.theme.Theme t = ThemeManager.current();
        return t != null ? t : com.necrozd.client.gui.theme.Theme.MIDNIGHT;
    }

    private static int accentA() {
        return theme().accentFrom;
    }

    private static int accentB() {
        return theme().accentTo;
    }

    private static int accentGradient(float t) {
        return theme().accent(t);
    }

    private static int textDimColor() {
        return theme().textDim;
    }

    private static int bgColorTop() {
        return ThemeManager.current() == null
                ? Palette.BG_TOP
                : Palette.mix(Palette.BG_TOP, theme().panelBg, 0.35F);
    }

    private static int bgColorBottom() {
        return ThemeManager.current() == null
                ? Palette.BG_BOTTOM
                : Palette.mix(Palette.BG_BOTTOM, theme().panelBg, 0.25F);
    }

    /** Segment bits: 1 top, 2 top-left, 4 top-right, 8 middle, 16 bottom-left, 32 bottom-right, 64 bottom. */
    private static final int[] SEGMENTS = {
            0b0111111, // 0
            0b0100100, // 1
            0b1011101, // 2
            0b1101101, // 3
            0b1100110, // 4
            0b1101011, // 5
            0b1111011, // 6
            0b0100101, // 7
            0b1111111, // 8
            0b1101111  // 9
    };

    private float lookX;
    private float lookY;
    private float openness = 0.18F;
    private float targetOpenness = 0.18F;
    private float displayProgress;
    private long lastMs;
    private float spin;
    private float breathe;
    private float scan;
    private float blinkTimer = 2.6F;
    private float blinkPhase;

    private StartupEye() {
        this.lastMs = Util.getMeasuringTimeMs();
    }

    private float tick() {
        long now = Util.getMeasuringTimeMs();
        float delta = Math.clamp((now - lastMs) / 1000.0F, 0.0F, 0.05F);
        lastMs = now;
        openness = RenderUtil.approach(openness, targetOpenness, delta, (float) 5.5);
        spin += delta * 0.22F;
        breathe += delta;
        scan += delta * 0.35F;
        if (scan > 2.0F) {
            scan -= 2.0F;
        }

        // Periodic, smooth blink — independent of load progress so a long
        // reload does not freeze the eye in a wide-open stare.
        blinkTimer -= delta;
        if (blinkTimer <= 0.0F) {
            blinkPhase = 0.20F;
            blinkTimer = 3.1F + (float) (Math.sin(breathe * 0.7F) * 0.5F + 0.5F) * 2.4F;
        } else if (blinkPhase > 0.0F) {
            blinkPhase = Math.max(0.0F, blinkPhase - delta);
        }
        return delta;
    }

    /**
     * Loading screen used by {@code SplashOverlayMixin}: dark animated scene,
     * an eye whose eyelid opens with the load progress and a slim rounded
     * progress bar with frame-rate independent interpolation.
     */
    public void renderLoading(DrawContext context, int width, int height,
                              int mouseX, int mouseY, float progress, float fade) {
        float clamped = Easing.clamp01(progress);
        float fadeT = Easing.clamp01(fade);

        // Eyelid follows progress: mostly closed at 0%, fully open at 100%.
        targetOpenness = 0.18F + 0.82F * Easing.easeOutCubic(clamped);
        float delta = tick();
        displayProgress = displayProgress + (clamped - displayProgress) * Math.min(1.0F, delta * 7.5F);
        if (Math.abs(displayProgress - clamped) < 0.0005F) displayProgress = clamped;

        // Background: deep dark gradient with a slow accent aurora.
        context.fill(0, 0, width, height, Palette.VOID);
        context.fillGradient(0, 0, width, height, Palette.BG_TOP, Palette.BG_BOTTOM);

        float aurora = (float) Math.sin(breathe * 0.55F) * 0.5F + 0.5F;
        int auroraColor = Palette.alpha(Palette.accent(0.25F + 0.5F * aurora), 14 + Math.round(10 * aurora));
        context.fillGradient(0, 0, width, Math.max(40, height / 2), auroraColor, 0x00000000);
        context.fillGradient(0, height / 2, width, height,
                0x00000000, Palette.alpha(Palette.ACCENT_B, 10));

        int size = Math.max(56, (int) (Math.min(width, height) * 0.44F));
        int centerX = width / 2;
        int centerY = (int) (height * 0.43F);
        track(mouseX, mouseY, centerX, centerY, delta);

        drawVignette(context, width, height, centerX, centerY, size);
        drawRings(context, centerX, centerY, size);
        drawVolumetricEye(context, centerX, centerY, size);

        drawSmoothProgress(context, width, height, displayProgress);

        // Fade-out to the menu: overlay black whose alpha grows as fade -> 0.
        int fadeAlpha = Math.round(255 * (1.0F - fadeT));
        if (fadeAlpha > 0) {
            context.fill(0, 0, width, height, fadeAlpha << 24);
        }
    }

    /** Slim rounded progress bar with an interpolated fill and a soft glow. */
    private void drawSmoothProgress(DrawContext context, int width, int height, float progress) {
        int barWidth = Math.clamp(width - 96, 160, 360);
        int barHeight = 4;
        int x = (width - barWidth) / 2;
        int y = height - Math.max(44, height / 8);

        // Track
        com.necrozd.client.util.RenderUtil.roundedRect(context, x, y, barWidth, barHeight, barHeight / 2,
                Palette.alpha(Palette.BORDER, 200));
        com.necrozd.client.util.RenderUtil.roundedOutline(context, x, y, barWidth, barHeight, barHeight / 2, 1,
                Palette.alpha(Palette.BORDER_HI, 120));

        int filled = Math.round(progress * barWidth);
        if (filled > 0) {
            int fill = Math.max(barHeight, filled);
            com.necrozd.client.util.RenderUtil.roundedRect(context, x, y, fill, barHeight, barHeight / 2,
                    Palette.SILVER);
            // Gradient tint over the silver base.
            int tint = Palette.mix(Palette.ACCENT_A, Palette.ACCENT_B, progress);
            com.necrozd.client.util.RenderUtil.roundedRect(context, x, y, fill, barHeight, barHeight / 2,
                    Palette.alpha(tint, 190));

            // Leading edge glow.
            int edgeX = Math.max(x, x + filled - 2);
            context.fill(edgeX, y - 2, edgeX + 2, y + barHeight + 2,
                    Palette.alpha(Palette.SILVER, 230));
            context.fill(edgeX - 1, y - 1, edgeX + 3, y + barHeight + 1,
                    Palette.alpha(tint, 70));
        }

        // Vector percentage caption. The font atlas is not guaranteed to be
        // ready while resources reload, so no text renderer calls are allowed
        // here (a pending glyph batch would fail when the GUI shader flushes).
        int percent = Math.round(progress * 100.0F);
        drawPercentLabel(context, width / 2, y - 18, percent,
                Palette.alpha(Palette.TEXT_DIM, 205));
    }

    /** Seven-segment "NN%" label centred on {@code centerX}. */
    private static void drawPercentLabel(DrawContext context, int centerX, int y,
                                         int percent, int color) {
        int value = Math.clamp(percent, 0, 100);
        int hundreds = value / 100;
        int tens = (value / 10) % 10;
        int ones = value % 10;
        int digitW = 5;
        int gap = 2;
        int count = hundreds > 0 ? 3 : tens > 0 ? 2 : 1;
        int total = count * digitW + (count - 1) * gap + 4 + 4;
        int x = centerX - total / 2;

        if (hundreds > 0) {
            drawDigit(context, x, y, hundreds, color);
            x += digitW + gap;
        }
        if (hundreds > 0 || tens > 0) {
            drawDigit(context, x, y, tens, color);
            x += digitW + gap;
        }
        drawDigit(context, x, y, ones, color);
        x += digitW + 4;

        // Percent sign: two dots and a thin diagonal.
        context.fill(x + 1, y + 1, x + 2, y + 2, color);
        context.fill(x + 2, y + 7, x + 3, y + 8, color);
        line(context, x, y + 8, x + 4, y + 1, color);
    }

    private void track(float mouseX, float mouseY, float centerX, float centerY, float delta) {
        double dx = mouseX - centerX;
        double dy = mouseY - centerY;
        double distance = Math.max(1.0D, Math.sqrt(dx * dx + dy * dy));
        double reach = Math.min(1.0D, distance / 200.0D);
        lookX = RenderUtil.approach(lookX, (float) (dx / distance * reach), delta, 7.0F);
        lookY = RenderUtil.approach(lookY, (float) (dy / distance * reach), delta, 7.0F);
    }

    private void drawVignette(DrawContext context, int width, int height,
                              int centerX, int centerY, int size) {
        float pulse = (float) Math.sin(breathe * 1.1F) * 0.5F + 0.5F;
        for (int ring = 8; ring >= 1; ring--) {
            int alpha = Math.round((4 + 5 * pulse) * (9 - ring) / 8.0F);
            ellipse(context, centerX, centerY,
                    size / 2 + ring * 10, Math.round(size * 0.30F) + ring * 7,
                    Palette.alpha(Palette.gray(120), alpha));
        }
        context.fillGradient(0, 0, width, 26, Palette.alpha(Palette.VOID, 200), Palette.alpha(Palette.VOID, 0));
        context.fillGradient(0, height - 30, width, height,
                Palette.alpha(Palette.VOID, 0), Palette.alpha(Palette.VOID, 210));
    }

    private void drawRings(DrawContext context, int centerX, int centerY, int size) {
        int radiusX = size / 2 + 26;
        int radiusY = Math.round(size * 0.30F) + 18;

        ringOutline(context, centerX, centerY, radiusX, radiusY, Palette.alpha(Palette.BORDER_HI, 110));
        ringOutline(context, centerX, centerY, radiusX + 9, radiusY + 6, Palette.alpha(Palette.BORDER, 90));

        for (int i = 0; i < 48; i++) {
            double angle = spin + i * (Math.PI * 2.0D / 48.0D);
            int x = centerX + (int) Math.round(Math.cos(angle) * (radiusX + 9));
            int y = centerY + (int) Math.round(Math.sin(angle) * (radiusY + 6));
            boolean major = i % 8 == 0;
            int length = major ? 4 : 1;
            int alpha = major ? 170 : 55;
            context.fill(x, y, x + length, y + 1, Palette.alpha(Palette.SILVER, alpha));
        }

        // Two counter-rotating markers.
        for (int marker = 0; marker < 2; marker++) {
            double angle = -spin * (marker == 0 ? 2.4F : 1.6F) + marker * Math.PI;
            int x = centerX + (int) Math.round(Math.cos(angle) * radiusX);
            int y = centerY + (int) Math.round(Math.sin(angle) * radiusY);
            context.fill(x - 1, y - 1, x + 2, y + 2, Palette.alpha(Palette.accent(marker * 0.9F), 190));
        }
    }

    private static void drawDigit(DrawContext context, int x, int y, int digit, int color) {
        int mask = SEGMENTS[Math.clamp(digit, 0, 9)];
        int w = 5;
        int h = 9;
        if ((mask & 1) != 0) {
            context.fill(x + 1, y, x + w - 1, y + 1, color);
        }
        if ((mask & 2) != 0) {
            context.fill(x, y + 1, x + 1, y + h / 2, color);
        }
        if ((mask & 4) != 0) {
            context.fill(x + w - 1, y + 1, x + w, y + h / 2, color);
        }
        if ((mask & 8) != 0) {
            context.fill(x + 1, y + h / 2, x + w - 1, y + h / 2 + 1, color);
        }
        if ((mask & 16) != 0) {
            context.fill(x, y + h / 2 + 1, x + 1, y + h - 1, color);
        }
        if ((mask & 32) != 0) {
            context.fill(x + w - 1, y + h / 2 + 1, x + w, y + h - 1, color);
        }
        if ((mask & 64) != 0) {
            context.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        }
    }

    private static void ringOutline(DrawContext context, int centerX, int centerY,
                                    int radiusX, int radiusY, int color) {
        int steps = 120;
        for (int i = 0; i < steps; i++) {
            double angle = i * (Math.PI * 2.0D / steps);
            int x = centerX + (int) Math.round(Math.cos(angle) * radiusX);
            int y = centerY + (int) Math.round(Math.sin(angle) * radiusY);
            context.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void line(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) {
            context.fill(x1, y1, x1 + 1, y1 + 1, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int x = x1 + (x2 - x1) * i / steps;
            int y = y1 + (y2 - y1) * i / steps;
            context.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void ellipse(DrawContext context, int centerX, int centerY,
                                int radiusX, int radiusY, int color) {
        if (radiusX <= 0 || radiusY <= 0 || (color >>> 24) == 0) {
            return;
        }
        int baseAlpha = (color >>> 24) & 0xFF;
        for (int row = -radiusY; row <= radiusY; row++) {
            double normalized = row / (radiusY + 0.5D);
            double span = radiusX * Math.sqrt(Math.max(0.0D, 1.0D - normalized * normalized));
            int solid = (int) Math.floor(span);
            int edgeAlpha = Math.round(baseAlpha * (float) (span - solid));
            int y = centerY + row;
            if (solid > 0) {
                context.fill(centerX - solid, y, centerX + solid, y + 1, color);
            }
            if (edgeAlpha > 0) {
                int edgeColor = (edgeAlpha << 24) | (color & 0xFFFFFF);
                context.fill(centerX - solid - 1, y, centerX - solid, y + 1, edgeColor);
                context.fill(centerX + solid, y, centerX + solid + 1, y + 1, edgeColor);
            }
        }
    }

    /** Smooth 0..1 eyelid factor for the periodic blink. */
    private float blinkFactor() {
        if (blinkPhase <= 0.0F) return 1.0F;
        float t = Easing.clamp01(1.0F - blinkPhase / 0.20F);
        return 1.0F - 0.97F * (float) Math.sin(t * Math.PI);
    }

    /** Horizontal half-span of an ellipse at the given row. */
    private static int ellipseSpan(int radiusX, int row) {
        return (int) Math.floor(ellipseSpan(radiusX, row, true));
    }

    private static double ellipseSpan(int radiusX, int row, boolean ignoredPrecise) {
        if (radiusX <= 0) return 0.0D;
        double normalized = row / (radiusX + 0.5D);
        double value = 1.0D - normalized * normalized;
        if (value <= 0.0D) return 0.0D;
        return Math.sqrt(value) * radiusX;
    }

    /**
     * Ellipse clipped to the eyelid ellipse. Both ellipses may have different
     * centres (the iris tracks the cursor), so clipping is done per row using
     * the smaller of the two spans. This is what keeps the iris behind the lid
     * instead of floating as a flat disc in the slit.
     */
    private static void ellipseClipped(DrawContext context, int cx, int cy,
                                       int radiusX, int radiusY,
                                       int clipY, int clipRadiusX, int clipRadiusY,
                                       int color) {
        if (radiusX <= 0 || radiusY <= 0 || (color >>> 24) == 0) return;
        int baseAlpha = (color >>> 24) & 0xFF;
        for (int row = -radiusY; row <= radiusY; row++) {
            double spanA = ellipseSpan(radiusX, row, true);
            double spanB = ellipseSpan(clipRadiusX, row + cy - clipY, true);
            double span = Math.min(spanA, spanB);
            if (span <= 0.0D) continue;
            int y = cy + row;
            if (y < clipY - clipRadiusY || y > clipY + clipRadiusY) continue;
            int solid = (int) Math.floor(span);
            int edgeAlpha = Math.round(baseAlpha * (float) (span - solid));
            if (solid > 0) {
                context.fill(cx - solid, y, cx + solid + 1, y + 1, color);
            }
            if (edgeAlpha > 0) {
                int edgeColor = (edgeAlpha << 24) | (color & 0xFFFFFF);
                context.fill(cx - solid - 1, y, cx - solid, y + 1, edgeColor);
                context.fill(cx + solid, y, cx + solid + 1, y + 1, edgeColor);
            }
        }
    }

    private static void softDisc(DrawContext context, int cx, int cy, int radius, int color) {
        int alpha = (color >>> 24) & 0xFF;
        if (alpha == 0 || radius <= 0) return;
        com.necrozd.client.util.RenderUtil.circle(context, cx, cy, radius + 2,
                Palette.alpha(color, alpha / 6));
        com.necrozd.client.util.RenderUtil.circle(context, cx, cy, radius + 1,
                Palette.alpha(color, alpha / 3));
        com.necrozd.client.util.RenderUtil.circle(context, cx, cy, radius, color);
    }

    /**
     * Volumetric eye: layered sclera, a clipped multi-tone iris with curved
     * tapered fibers, a deep pupil, soft specular highlights and an eyelid
     * that closes along the ellipse arc. No hard cartoon seams or lashes.
     */
    private void drawVolumetricEye(DrawContext context, int centerX, int centerY,
                                   int size) {
        float blink = blinkFactor();
        float open = Easing.clamp01(openness * blink);
        int radiusX = Math.max(10, size / 2);
        int radiusY = Math.max(1, Math.round(size * 0.30F * open));
        int clipRx = Math.max(1, radiusX - 3);
        int clipRy = Math.max(1, radiusY - 1);

        // Socket: several very soft shadow layers instead of a hard outline.
        for (int layer = 3; layer >= 1; layer--) {
            ellipse(context, centerX, centerY + 1, radiusX + layer * 3, radiusY + layer * 3,
                    Palette.alpha(Palette.VOID, 12 + 10 * (3 - layer)));
        }

        // Sclera: graphite layers, brighter toward the upper inner curve.
        ellipse(context, centerX, centerY, radiusX, radiusY, Palette.alpha(Palette.gray(9), 245));
        ellipse(context, centerX, centerY - 1, Math.max(1, radiusX - 3), Math.max(1, radiusY - 2),
                Palette.alpha(Palette.gray(17), 150));
        ellipse(context, centerX, centerY + 2, Math.max(1, radiusX - 6), Math.max(1, radiusY - 3),
                Palette.alpha(Palette.gray(27), 90));
        ellipse(context, centerX, centerY + Math.max(1, radiusY / 3),
                Math.max(1, radiusX - 10), Math.max(1, radiusY / 2),
                Palette.alpha(Palette.VOID, 55));

        // Iris position follows the cursor but is always limited by the lid.
        int irisRx = Math.max(4, Math.round(size * 0.19F));
        int offsetX = Math.max(0, radiusX - irisRx - 5);
        int offsetY = Math.max(0, radiusY - Math.min(irisRx, radiusY));
        int ix = centerX + Math.round(lookX * offsetX);
        int iy = centerY + Math.round(lookY * offsetY);

        // Limbal ring, body, collarette and inner glow.
        ellipseClipped(context, ix, iy, irisRx + 2, irisRx + 2,
                centerY, clipRx, clipRy, Palette.alpha(Palette.gray(6), 210));
        ellipseClipped(context, ix, iy, irisRx, irisRx,
                centerY, clipRx, clipRy,
                Palette.alpha(Palette.mix(Palette.gray(30), Palette.ACCENT_B, 0.22F), 215));
        ellipseClipped(context, ix, iy, Math.max(1, irisRx - 2), Math.max(1, irisRx - 2),
                centerY, clipRx, clipRy,
                Palette.alpha(Palette.mix(Palette.gray(44), Palette.ACCENT_A, 0.28F), 150));
        ellipseClipped(context, ix, iy, Math.max(1, irisRx - 5), Math.max(1, irisRx - 5),
                centerY, clipRx, clipRy,
                Palette.alpha(Palette.mix(Palette.gray(58), Palette.ACCENT_B, 0.40F), 110));

        // Curved, tapered radial fibers with subtle depth variation.
        int fibres = 48;
        int inner = Math.max(1, irisRx / 3);
        for (int i = 0; i < fibres; i++) {
            double baseAngle = i * (Math.PI * 2.0D / fibres) + spin * 0.12D;
            float variation = ((i * 37) % 11) / 10.0F;
            int outer = Math.max(inner + 1, Math.round(irisRx * (0.76F + 0.16F * variation)));
            int colour = Palette.alpha(i % 6 == 0 ? Palette.ACCENT_B : Palette.SILVER,
                    Math.round((26 + 34 * variation) * Math.max(0.25F, open) * (float) 1.0));
            float prevX = -1.0F;
            float prevY = -1.0F;
            for (int step = 0; step <= 10; step++) {
                float t = step / 10.0F;
                float radius = inner + (outer - inner) * t;
                double angle = baseAngle + 0.09D * Math.sin(t * Math.PI) * (variation - 0.5D);
                int px = ix + (int) Math.round(Math.cos(angle) * radius);
                int py = iy + (int) Math.round(Math.sin(angle) * radius);
                boolean valid = Math.abs(px - centerX) <= clipRx && Math.abs(py - centerY) <= clipRy
                        && ellipseSpan(irisRx, py - iy) >= Math.abs(px - ix)
                        && ellipseSpan(clipRx, py - centerY) >= Math.abs(px - centerX);
                if (valid) {
                    if (prevX >= 0.0F) {
                        com.necrozd.client.util.RenderUtil.line(context, prevX, prevY, px, py,
                                0.8F, colour);
                    }
                    prevX = px;
                    prevY = py;
                } else {
                    prevX = -1.0F;
                }
            }
        }

        // Pupil: a soft halo, a dark rim, then a deep matte core.
        int pupilR = Math.max(2, Math.round(irisRx * (0.32F + 0.03F * (float) Math.sin(breathe * 0.8F))));
        ellipseClipped(context, ix, iy, pupilR + 4, pupilR + 4,
                centerY, clipRx, clipRy, Palette.alpha(Palette.ACCENT_B, 26));
        ellipseClipped(context, ix, iy, pupilR + 2, pupilR + 2,
                centerY, clipRx, clipRy, Palette.alpha(Palette.VOID, 175));
        ellipseClipped(context, ix, iy, pupilR, pupilR,
                centerY, clipRx, clipRy, Palette.VOID);

        // Specular highlights, softened instead of hard white discs.
        softDisc(context, ix - Math.round(irisRx * 0.38F), iy - Math.round(irisRx * 0.42F),
                Math.max(2, irisRx / 3), Palette.alpha(Palette.SILVER, Math.round(150 * (float) 1.0)));
        softDisc(context, ix + Math.round(irisRx * 0.40F), iy + Math.round(irisRx * 0.30F),
                Math.max(1, irisRx / 6), Palette.alpha(Palette.SILVER, Math.round(85 * (float) 1.0)));
        for (int a = -8; a <= 0; a++) {
            double angle = -2.1D + a * 0.12D;
            int hx = ix + (int) Math.round(Math.cos(angle) * (irisRx - 2));
            int hy = iy + (int) Math.round(Math.sin(angle) * (irisRx - 2));
            if (ellipseSpan(clipRx, hy - centerY) >= Math.abs(hx - centerX)) {
                context.fill(hx, hy, hx + 1, hy + 1,
                        Palette.alpha(Palette.SILVER, Math.round(45 * (float) 1.0)));
            }
        }

        // Eyelid follows the ellipse arc; only a faint seam remains when closing.
        int rows = Math.max(1, radiusY / 2);
        for (int row = 0; row < rows; row++) {
            int py = centerY - radiusY + row;
            int span = ellipseSpan(radiusX, py - centerY);
            if (span <= 0) continue;
            context.fill(centerX - span, py, centerX + span + 1, py + 1,
                    Palette.alpha(Palette.VOID, Math.round(70 * (1F - row / (float) rows))));
        }
        int lowerRows = Math.max(1, rows / 2);
        for (int row = 0; row < lowerRows; row++) {
            int py = centerY + radiusY - 1 - row;
            int span = ellipseSpan(radiusX, py - centerY);
            if (span <= 0) continue;
            context.fill(centerX - span, py, centerX + span + 1, py + 1,
                    Palette.alpha(Palette.STEEL, Math.round(26 * (1F - row / (float) lowerRows))));
        }
        if (open < 0.35F) {
            int seam = Math.round(150 * (0.35F - open) / 0.35F);
            context.fill(centerX - radiusX, centerY, centerX + radiusX, centerY + 1,
                    Palette.alpha(Palette.SILVER, seam / 3));
        }
    }
}